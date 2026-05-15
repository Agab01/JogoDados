package jogodados;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Implementação do servidor com gerenciamento de múltiplas salas.
 *
 * Responsabilidades:
 *   - Registro global de jogadores conectados
 *   - Criação e listagem de salas
 *   - Roteamento de ações para a sala correta de cada jogador
 *   - Broadcast da lista de salas para todos no lobby
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class JogoDadosImpl extends UnicastRemoteObject implements JogoDadosInterface {

    // Contador para gerar IDs únicos de salas
    private final AtomicInteger contadorSala = new AtomicInteger(1);

    // Registro global: nome → callback (todos os conectados, dentro ou fora de sala)
    private final Map<String, ClienteCallbackInterface> todosCbs = new ConcurrentHashMap<>();

    // Salas ativas
    private final Map<String, Sala> salas = new ConcurrentHashMap<>();

    // Qual sala cada jogador está
    private final Map<String, String> salaDoJogador = new ConcurrentHashMap<>();

    // ─────────────────────────────────────────────────────────────────────────
    public JogoDadosImpl() throws RemoteException { super(); }

    public JogoDadosImpl(int portaObjetoRemoto) throws RemoteException {
        super(portaObjetoRemoto);
    }

    // ═══════════════════════════════════════════════════════════════
    //  LOBBY GLOBAL
    // ═══════════════════════════════════════════════════════════════

    @Override
    public synchronized String registrar(String nome, ClienteCallbackInterface cb)
            throws RemoteException {
        if (nome == null || nome.trim().isEmpty())
            return "ERRO:Nome inválido.";
        nome = nome.trim();
        if (todosCbs.containsKey(nome))
            return "ERRO:Nome \"" + nome + "\" já está em uso.";

        todosCbs.put(nome, cb);
        log("✔ " + nome + " registrado.");
        return "OK:" + nome;
    }

    @Override
    public synchronized void desregistrar(String nome) throws RemoteException {
        if (!todosCbs.containsKey(nome)) return;

        // Sai da sala se estiver em alguma
        String idSala = salaDoJogador.get(nome);
        if (idSala != null) sairDaSalaInterno(nome, idSala);

        todosCbs.remove(nome);
        log("✖ " + nome + " desregistrado.");
    }

    @Override
    public synchronized String criarSala(String nomeJogador, String nomeSala, int max)
            throws RemoteException {
        if (!todosCbs.containsKey(nomeJogador))
            return "ERRO:Você não está registrado no servidor.";
        if (salaDoJogador.containsKey(nomeJogador))
            return "ERRO:Você já está em uma sala. Saia primeiro.";
        if (nomeSala == null || nomeSala.trim().isEmpty())
            return "ERRO:Nome da sala não pode ser vazio.";
        if (max < 2 || max > 8)
            return "ERRO:Máximo de jogadores deve ser entre 2 e 8.";

        String id   = "SALA-" + contadorSala.getAndIncrement();
        Sala   sala = new Sala(id, nomeSala.trim(), max);
        salas.put(id, sala);

        // Entra automaticamente como host
        ClienteCallbackInterface cb = todosCbs.get(nomeJogador);
        sala.entrar(nomeJogador, cb);
        salaDoJogador.put(nomeJogador, id);

        log("🆕 Sala criada: " + id + " \"" + nomeSala + "\" por " + nomeJogador);

        // Notifica todos no lobby sobre nova lista de salas
        broadcastSalasAtualizadas();

        return "OK:" + id;
    }

    @Override
    public List<InfoSala> listarSalas() throws RemoteException {
        List<InfoSala> lista = new ArrayList<>();
        for (Sala s : salas.values()) lista.add(s.toInfo());
        lista.sort(Comparator.comparing(i -> i.id));
        return lista;
    }

    @Override
    public synchronized String entrarNaSala(String nomeJogador, String idSala)
            throws RemoteException {
        if (!todosCbs.containsKey(nomeJogador))
            return "ERRO:Você não está registrado.";
        if (salaDoJogador.containsKey(nomeJogador))
            return "ERRO:Você já está em uma sala. Saia primeiro.";

        Sala sala = salas.get(idSala);
        if (sala == null)
            return "ERRO:Sala \"" + idSala + "\" não encontrada.";

        ClienteCallbackInterface cb = todosCbs.get(nomeJogador);
        String erro = sala.entrar(nomeJogador, cb);
        if (erro != null)
            return "ERRO:" + erro;

        salaDoJogador.put(nomeJogador, idSala);
        log("→ " + nomeJogador + " entrou em " + idSala);

        broadcastSalasAtualizadas();
        return "OK:" + sala.nome;
    }

    @Override
    public synchronized void sairDaSala(String nomeJogador) throws RemoteException {
        String idSala = salaDoJogador.get(nomeJogador);
        if (idSala == null) return;
        sairDaSalaInterno(nomeJogador, idSala);
        broadcastSalasAtualizadas();
    }

    // ═══════════════════════════════════════════════════════════════
    //  DENTRO DA SALA (delega para a sala correta)
    // ═══════════════════════════════════════════════════════════════

    @Override
    public String iniciarPartida(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        if (sala == null) return "ERRO:Você não está em nenhuma sala.";
        String resp = sala.iniciarPartida(nomeJogador);
        if (resp.startsWith("OK:")) broadcastSalasAtualizadas();
        return resp;
    }

    @Override
    public int rolarDado(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        if (sala == null) return -1;
        return sala.rolarDado(nomeJogador);
    }

    @Override
    public String novaRodada(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        if (sala == null) return "ERRO:Você não está em nenhuma sala.";
        return sala.novaRodada(nomeJogador);
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    @Override
    public InfoSala obterInfoSala(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        return sala == null ? null : sala.toInfo();
    }

    @Override
    public List<String> listarJogadoresSala(String idSala) throws RemoteException {
        Sala sala = salas.get(idSala);
        return sala == null ? Collections.emptyList() : sala.getJogadores();
    }

    @Override
    public Map<String, Integer> obterResultados(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        return sala == null ? Collections.emptyMap() : sala.getResultados();
    }

    @Override
    public Map<String, Integer> obterPlacar(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        return sala == null ? Collections.emptyMap() : sala.getPlacar();
    }

    @Override
    public String obterVencedor(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        return sala == null ? "—" : sala.getVencedor();
    }

    @Override
    public int obterRodadaAtual(String nomeJogador) throws RemoteException {
        Sala sala = salaDeJogador(nomeJogador);
        return sala == null ? 0 : sala.getRodada();
    }

    // ── Internos ──────────────────────────────────────────────────────────────

    private Sala salaDeJogador(String nome) {
        String id = salaDoJogador.get(nome);
        return id == null ? null : salas.get(id);
    }

    private void sairDaSalaInterno(String nome, String idSala) {
        Sala sala = salas.get(idSala);
        if (sala == null) return;
        sala.sair(nome);
        salaDoJogador.remove(nome);

        // Remove sala se ficou vazia
        if (sala.estaVazia()) {
            salas.remove(idSala);
            log("🗑 Sala " + idSala + " removida (vazia).");
        }
    }

    /** Notifica TODOS os jogadores registrados com a lista atualizada de salas. */
    private void broadcastSalasAtualizadas() {
        try {
            List<InfoSala> lista = listarSalas();
            for (Map.Entry<String, ClienteCallbackInterface> e : new ArrayList<>(todosCbs.entrySet())) {
                String nome = e.getKey();
                ClienteCallbackInterface cb = e.getValue();
                new Thread(() -> {
                    try { cb.salasAtualizadas(lista); }
                    catch (RemoteException ex) {
                        log("! Falha ao notificar " + nome);
                        todosCbs.remove(nome);
                    }
                }, "cb-salas-" + nome).start();
            }
        } catch (RemoteException ignored) {}
    }

    private static void log(String msg) { System.out.println("[SERVIDOR] " + msg); }
}
