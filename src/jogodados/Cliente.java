package jogodados;

import jogodados.ClienteCallbackImpl.Evento;
import jogodados.ClienteCallbackImpl.Tipo;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cliente do Jogo de Dados Multiplayer com sistema de salas e callbacks.
 *
 * Fluxo de telas:
 *
 *   REGISTRO  → jogador informa nome e se conecta ao servidor
 *       ↓
 *   LOBBY     → [1] Criar partida  [2] Partidas disponíveis  [l] Listar jogadores  [?] Ajuda  [0] Sair
 *       ↓ (criou ou entrou em sala)
 *   SALA      → aguarda início da partida (host vê [1] Iniciar)
 *       ↓
 *   PARTIDA   → [1] Rolar dado
 *       ↓
 *   RESULTADO → host vê [2] Nova rodada   qualquer um pode [3] Sair da sala
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class Cliente {

    private static final String NOME_SERVICO = "JogoDados";
    private static final int    PORTA_PADRAO = 1099;

    // ── Conexão RMI ───────────────────────────────────────────────────────────
    private final JogoDadosInterface  servidor;
    private final ClienteCallbackImpl meuCallback;
    private final Scanner             input    = new Scanner(System.in);
    private final AtomicBoolean       rodando  = new AtomicBoolean(true);

    // ── Estado local ──────────────────────────────────────────────────────────
    private String           nomeJogador  = null;
    private String           idSalaAtual  = null;
    private boolean          souHost      = false;
    private boolean          jáRolei     = false;
    private String           statusSala   = "AGUARDANDO";
    private List<String>     jogadoresSala = new ArrayList<>();

    // Última lista recebida via callback (para exibição)
    private List<InfoSala>   ultimasSalas  = new ArrayList<>();

    // ── Construtor ────────────────────────────────────────────────────────────
    public Cliente(String host, int porta) throws Exception {
        Registry registry = LocateRegistry.getRegistry(host, porta);
        servidor    = (JogoDadosInterface) registry.lookup(NOME_SERVICO);
        meuCallback = new ClienteCallbackImpl();
        System.out.println("[CLIENTE] Conectado a " + host + ":" + porta);
    }

    // ── Ponto de entrada ──────────────────────────────────────────────────────
    public static void main(String[] args) {
        String host  = "localhost";
        int    porta = PORTA_PADRAO;
        if (args.length > 0) host  = args[0];
        if (args.length > 1) { try { porta = Integer.parseInt(args[1]); } catch (Exception e) { /* padrão */ } }

        try {
            banner();
            new Cliente(host, porta).executar();
        } catch (Exception e) {
            System.err.println("\n❌ Não foi possível conectar: " + e.getMessage());
            System.err.println("   Verifique se o servidor está rodando em " + host + ":" + porta);
        }
    }

    // ── Loop principal ────────────────────────────────────────────────────────
    private void executar() {
        try {
            // 1. Registro
            if (!registrar()) return;

            // 2. Thread de eventos (callbacks do servidor)
            Thread threadEventos = new Thread(this::loopEventos, "thread-eventos");
            threadEventos.setDaemon(true);
            threadEventos.start();

            // 3. Carrega lista de salas inicial
            ultimasSalas = servidor.listarSalas();

            // 4. Loop de comandos
            exibirMenuLobby();
            while (rodando.get()) {
                System.out.print("\n> Comando: ");
                String cmd = input.nextLine().trim();
                if (!rodando.get()) break;
                processarComando(cmd);
            }

        } catch (Exception e) {
            if (rodando.get())
                System.err.println("\n[ERRO] " + e.getMessage());
        } finally {
            tentarDesconectar();
        }
    }

    // ── Thread de eventos ─────────────────────────────────────────────────────
    private void loopEventos() {
        while (rodando.get()) {
            try {
                Evento ev = meuCallback.take();
                processarEvento(ev);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void processarEvento(Evento ev) {
        // Pequena pausa para não colidir com linha de entrada do usuário
        try { Thread.sleep(50); } catch (InterruptedException ignored) {}

        System.out.println();
        switch (ev.tipo) {

            case SALAS_ATUALIZADAS -> {
                ultimasSalas = ev.salas;
                // Só exibe a notificação se o jogador está no lobby
                if (idSalaAtual == null) {
                    System.out.println("  🔔 Lista de salas atualizada. Use [2] para ver.");
                }
            }

            case JOGADOR_ENTROU -> {
                jogadoresSala = ev.listaJogadores;
                String papel  = ev.isHost ? " (HOST)" : "";
                System.out.println("  ┌─ SALA " + (idSalaAtual != null ? idSalaAtual : "") + " ───────────────────────────────┐");
                System.out.println("  │  ➕ " + ev.nomeJogador + papel + " entrou na sala.");
                System.out.println("  │  Jogadores (" + ev.listaJogadores.size() + "): " +
                                   String.join(", ", ev.listaJogadores));
                if (souHost && ev.listaJogadores.size() >= 2)
                    System.out.println("  │  👑 Você é o host. Digite [1] para iniciar quando quiser!");
                else if (!souHost)
                    System.out.println("  │  Aguardando o host iniciar...");
                System.out.println("  └──────────────────────────────────────────┘");
            }

            case JOGADOR_SAIU -> {
                String statusAnterior = statusSala;
                jogadoresSala = ev.listaJogadores;
                sincronizarEstadoSala();
                System.out.println("  ┌─ SALA ─────────────────────────────────────┐");
                System.out.println("  │  ➖ " + ev.nomeJogador + " saiu da sala.");
                if (ev.mensagem != null) {
                    System.out.println("  │  👑 Novo host: " + ev.mensagem);
                    if (souHost && ev.mensagem.equals(nomeJogador)) {
                        System.out.println("  │  Você agora é o HOST!");
                    }
                }
                if (!jogadoresSala.isEmpty())
                    System.out.println("  │  Na sala: " + String.join(", ", jogadoresSala));
                if ("EM_ANDAMENTO".equals(statusAnterior) && "AGUARDANDO".equals(statusSala))
                    System.out.println("  │  Partida encerrada: jogadores insuficientes.");
                System.out.println("  └──────────────────────────────────────────┘");
            }

            case PARTIDA_INICIADA -> {
                statusSala = "EM_ANDAMENTO";
                jáRolei    = false;
                System.out.println("  ╔══ PARTIDA INICIADA ═════════════════════════╗");
                System.out.println("  ║  🎮 Rodada " + ev.valor + " | Jogadores: " +
                                   String.join(", ", jogadoresSala));
                System.out.println("  ║  Digite [1] para rolar o dado!");
                System.out.println("  ╚════════════════════════════════════════════╝");
            }

            case DADO_ROLADO -> {
                String ehVoce = ev.nomeJogador.equals(nomeJogador) ? " (você)" : "";
                System.out.println("  🎲 " + ev.nomeJogador + ehVoce + " rolou: " +
                                   dado(ev.valor) + " " + ev.valor +
                                   "  [" + ev.totalRolaram + "/" + ev.totalJogadores + " rolaram]");
                if (!ev.nomeJogador.equals(nomeJogador) && !jáRolei)
                    System.out.println("     ↳ Sua vez! Digite [1] para rolar.");
            }

            case RESULTADO -> {
                statusSala = "RESULTADO";
                System.out.println("  ╔══ RESULTADO ════════════════════════════════╗");
                ev.resultados.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .forEach(e -> {
                        String voce = e.getKey().equals(nomeJogador) ? " ← você" : "";
                        System.out.printf("  ║  %-20s %s %d%s%n",
                            e.getKey(), dado(e.getValue()), e.getValue(), voce);
                    });
                System.out.println("  ╠════════════════════════════════════════════╣");
                System.out.println("  ║  " + ev.mensagem);
                System.out.println("  ╠════════════════════════════════════════════╣");
                System.out.println("  ║  📊 Placar:");
                ev.placar.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .forEach(e -> System.out.printf("  ║     %-20s %d vitória(s)%n",
                        e.getKey(), e.getValue()));
                System.out.println("  ╠════════════════════════════════════════════╣");
                if (souHost)
                    System.out.println("  ║  [2] Nova rodada   [3] Sair da sala");
                else
                    System.out.println("  ║  Aguardando host...  [3] Sair da sala");
                System.out.println("  ╚════════════════════════════════════════════╝");
            }

            case NOVA_RODADA -> {
                statusSala = "EM_ANDAMENTO";
                jáRolei    = false;
                System.out.println("  ╔══ NOVA RODADA ══════════════════════════════╗");
                System.out.println("  ║  🔄 Rodada " + ev.valor + " iniciada! Digite [1] para rolar.");
                System.out.println("  ╚════════════════════════════════════════════╝");
            }
        }

        System.out.print("\n> Comando: ");
    }

    // ── Registro ──────────────────────────────────────────────────────────────
    private boolean registrar() throws Exception {
        while (true) {
            System.out.print("Digite seu nome de jogador: ");
            String nome = input.nextLine().trim();
            if (nome.isEmpty()) { System.out.println("Nome não pode ser vazio."); continue; }

            String resp = servidor.registrar(nome, meuCallback);
            if (resp.startsWith("OK:")) {
                nomeJogador = nome;
                System.out.println("✅ Bem-vindo, " + nomeJogador + "!");
                return true;
            } else {
                System.out.println("❌ " + resp.substring(5));
                System.out.print("Tentar novamente? (s/n): ");
                if (!"s".equalsIgnoreCase(input.nextLine().trim())) return false;
            }
        }
    }

    // ── Processamento de comandos ─────────────────────────────────────────────
    private void processarComando(String cmd) throws Exception {

        // ── Dentro de uma sala ────────────────────────────────────────────────
        if (idSalaAtual != null) {
            switch (cmd) {
                case "1" -> {
                    if ("AGUARDANDO".equals(statusSala)) {
                        if (!souHost) { System.out.println("  Apenas o host pode iniciar."); return; }
                        String resp = servidor.iniciarPartida(nomeJogador);
                        if (!resp.startsWith("OK:")) System.out.println("❌ " + resp.substring(5));
                    } else if ("EM_ANDAMENTO".equals(statusSala)) {
                        if (jáRolei) { System.out.println("  Você já rolou! Aguarde os outros."); return; }
                        int v = servidor.rolarDado(nomeJogador);
                        if (v > 0) { jáRolei = true; System.out.println("  Você rolou: " + dado(v) + " " + v); }
                        else System.out.println("❌ Não foi possível rolar agora.");
                    } else { exibirMenuSala(); }
                }
                case "2" -> {
                    if ("RESULTADO".equals(statusSala)) {
                        if (!souHost) { System.out.println("  Apenas o host pode iniciar nova rodada."); return; }
                        String resp = servidor.novaRodada(nomeJogador);
                        if (!resp.startsWith("OK:")) System.out.println("❌ " + resp.substring(5));
                    } else { exibirMenuSala(); }
                }
                case "3" -> sairDaSala();
                case "l", "L" -> System.out.println("  Jogadores: " + String.join(", ", jogadoresSala));
                case "?" -> exibirMenuSala();
                case "0" -> { sairDaSala(); rodando.set(false); }
                default  -> { if (!cmd.isEmpty()) System.out.println("  Comando inválido. [?] para ajuda."); }
            }
            return;
        }

        // ── Lobby ─────────────────────────────────────────────────────────────
        switch (cmd) {
            case "1" -> fluxoCriarSala();
            case "2" -> exibirSalas();
            case "e" -> fluxoEntrarSala();
            case "l", "L" -> System.out.println("  (Sem sala — use [2] para ver as salas disponíveis)");
            case "?" -> exibirMenuLobby();
            case "0" -> rodando.set(false);
            default  -> { if (!cmd.isEmpty()) System.out.println("  Comando inválido. [?] para ajuda."); }
        }
    }

    // ── Criar sala ────────────────────────────────────────────────────────────
    private void fluxoCriarSala() throws Exception {
        System.out.print("  Nome da sala: ");
        String nomeSala = input.nextLine().trim();
        if (nomeSala.isEmpty()) { System.out.println("  Nome não pode ser vazio."); return; }

        System.out.print("  Máximo de jogadores (2-8) [padrão: 4]: ");
        String maxStr = input.nextLine().trim();
        int max = 4;
        if (!maxStr.isEmpty()) {
            try { max = Integer.parseInt(maxStr); }
            catch (NumberFormatException e) { System.out.println("  Valor inválido, usando 4."); }
        }

        String resp = servidor.criarSala(nomeJogador, nomeSala, max);
        if (resp.startsWith("OK:")) {
            idSalaAtual = resp.substring(3);
            souHost     = true;
            jáRolei    = false;
            statusSala  = "AGUARDANDO";
            jogadoresSala = new ArrayList<>(List.of(nomeJogador));
            System.out.println("  ✅ Sala criada! ID: " + idSalaAtual);
            System.out.println("  Aguarde jogadores entrarem e use [1] para iniciar.");
            exibirMenuSala();
        } else {
            System.out.println("  ❌ " + resp.substring(5));
        }
    }

    // ── Entrar em sala ────────────────────────────────────────────────────────
    private void fluxoEntrarSala() throws Exception {
        exibirSalas();
        if (ultimasSalas.isEmpty()) return;

        System.out.print("  Digite o ID da sala (ex: SALA-1): ");
        String idSala = input.nextLine().trim().toUpperCase();

        String resp = servidor.entrarNaSala(nomeJogador, idSala);
        if (resp.startsWith("OK:")) {
            idSalaAtual   = idSala;
            souHost       = false;
            jáRolei      = false;
            statusSala    = "AGUARDANDO";
            InfoSala info = servidor.obterInfoSala(nomeJogador);
            if (info != null) {
                jogadoresSala = new ArrayList<>(info.jogadores);
                statusSala    = info.status;
            }
            System.out.println("  ✅ Você entrou na sala \"" + resp.substring(3) + "\".");
            exibirMenuSala();
        } else {
            System.out.println("  ❌ " + resp.substring(5));
        }
    }

    private void sairDaSala() throws Exception {
        servidor.sairDaSala(nomeJogador);
        idSalaAtual   = null;
        souHost       = false;
        jáRolei      = false;
        statusSala    = "AGUARDANDO";
        jogadoresSala = new ArrayList<>();
        System.out.println("  Você saiu da sala. De volta ao lobby.");
        exibirMenuLobby();
    }

    private void sincronizarEstadoSala() {
        if (idSalaAtual == null) return;
        try {
            InfoSala info = servidor.obterInfoSala(nomeJogador);
            if (info == null) {
                idSalaAtual   = null;
                souHost       = false;
                jáRolei      = false;
                statusSala    = "AGUARDANDO";
                jogadoresSala = new ArrayList<>();
                return;
            }

            jogadoresSala = new ArrayList<>(info.jogadores);
            statusSala    = info.status;
            souHost       = nomeJogador.equals(info.host);
            if ("AGUARDANDO".equals(statusSala)) jáRolei = false;
        } catch (Exception ignored) {
            // Em caso de falha momentânea no RMI, mantém o estado recebido pelo callback.
        }
    }

    // ── Exibição de salas ─────────────────────────────────────────────────────
    private void exibirSalas() throws Exception {
        ultimasSalas = servidor.listarSalas();
        System.out.println();
        System.out.println("  ╔══ PARTIDAS DISPONÍVEIS ═════════════════════════════╗");
        if (ultimasSalas.isEmpty()) {
            System.out.println("  ║  Nenhuma sala disponível. Crie uma com [1]!        ║");
        } else {
            for (InfoSala s : ultimasSalas) {
                String vagas = s.podeEntrar() ? " ✅ pode entrar" : " 🔒 indisponível";
                System.out.printf("  ║  %-8s %-18s %d/%d  %-13s%s%n",
                    s.id, s.nome, s.jogadores.size(), s.maxJogadores,
                    statusLabel(s.status), vagas);
            }
        }
        System.out.println("  ╚═════════════════════════════════════════════════════╝");
        if (!ultimasSalas.isEmpty())
            System.out.println("  Digite [e] para entrar em uma sala.");
    }

    // ── Menus ─────────────────────────────────────────────────────────────────
    private void exibirMenuLobby() {
        System.out.println();
        System.out.println("  ╔══ LOBBY ════════════════════════════════════╗");
        System.out.println("  ║  Jogador: " + nomeJogador);
        System.out.println("  ╠════════════════════════════════════════════╣");
        System.out.println("  ║  Comandos disponíveis:                     ║");
        System.out.println("  ║    [1] Criar partida                       ║");
        System.out.println("  ║    [2] Partidas disponíveis                ║");
        System.out.println("  ║    [e] Entrar em uma sala                  ║");
        System.out.println("  ║    [?] Ajuda                               ║");
        System.out.println("  ║    [0] Sair                                ║");
        System.out.println("  ╚════════════════════════════════════════════╝");
    }

    private void exibirMenuSala() {
        System.out.println();
        System.out.println("  ╔══ SALA " + idSalaAtual + " ══════════════════════════════════╗");
        System.out.println("  ║  Você: " + nomeJogador + (souHost ? " (HOST)" : "") +
                           "  |  Status: " + statusLabel(statusSala));
        System.out.println("  ║  Jogadores: " + String.join(", ", jogadoresSala));
        System.out.println("  ╠════════════════════════════════════════════╣");
        System.out.println("  ║  Comandos disponíveis:                     ║");

        if ("AGUARDANDO".equals(statusSala) && souHost)
            System.out.println("  ║    [1] Iniciar partida                     ║");
        if ("EM_ANDAMENTO".equals(statusSala) && !jáRolei)
            System.out.println("  ║    [1] Rolar o dado                        ║");
        if ("RESULTADO".equals(statusSala) && souHost)
            System.out.println("  ║    [2] Nova rodada                         ║");

        System.out.println("  ║    [3] Sair da sala                        ║");
        System.out.println("  ║    [l] Listar jogadores                    ║");
        System.out.println("  ║    [?] Ajuda                               ║");
        System.out.println("  ║    [0] Sair do jogo                        ║");
        System.out.println("  ╚════════════════════════════════════════════╝");
    }

    // ── Utilitários ───────────────────────────────────────────────────────────
    private String dado(int v) {
        return switch (v) {
            case 1 -> "⚀"; case 2 -> "⚁"; case 3 -> "⚂";
            case 4 -> "⚃"; case 5 -> "⚄"; case 6 -> "⚅";
            default -> "🎲";
        };
    }

    private String statusLabel(String s) {
        return switch (s) {
            case "AGUARDANDO"   -> "🟡 Aguardando";
            case "EM_ANDAMENTO" -> "🟢 Em andamento";
            case "RESULTADO"    -> "🔵 Resultado";
            default -> s;
        };
    }

    private void tentarDesconectar() {
        if (nomeJogador != null) {
            try { servidor.desregistrar(nomeJogador); System.out.println("[CLIENTE] Desconectado. Até logo!"); }
            catch (Exception ignored) {}
        }
    }

    private static void banner() {
        System.out.println("═".repeat(52));
        System.out.println("  🎲  JOGO DE DADOS MULTIPLAYER — CLIENTE  🎲");
        System.out.println("  Universidade Católica de Salvador");
        System.out.println("  Disciplina: Sistemas Distribuídos | Java RMI");
        System.out.println("═".repeat(52));
    }
}
