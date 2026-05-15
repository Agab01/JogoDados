package jogodados;

import java.rmi.RemoteException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Representa uma sala de jogo isolada.
 *
 * Cada sala tem seus próprios jogadores, estado, resultados e placar.
 * O servidor cria e gerencia instâncias desta classe.
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class Sala {

    private static final int FACES_DADO    = 6;
    private static final int MIN_JOGADORES = 2;

    // ── Identidade ────────────────────────────────────────────────────────────
    public final  String id;
    public final  String nome;
    private final int    maxJogadores;

    // ── Estado ───────────────────────────────────────────────────────────────
    private final List<String>                          jogadores  = new ArrayList<>();
    private final Map<String, ClienteCallbackInterface> callbacks  = new ConcurrentHashMap<>();
    private final Map<String, Integer>                  resultados = new LinkedHashMap<>();
    private final Map<String, Integer>                  placar     = new LinkedHashMap<>();
    private final Random                                random     = new Random();

    private String hostJogador = null;
    private String status      = "AGUARDANDO"; // AGUARDANDO | EM_ANDAMENTO | RESULTADO
    private int    rodadaAtual = 1;

    // ── Construtor ────────────────────────────────────────────────────────────
    public Sala(String id, String nome, int maxJogadores) {
        this.id          = id;
        this.nome        = nome;
        this.maxJogadores = Math.min(Math.max(maxJogadores, 2), 8);
    }

    // ── Entrar / Sair ─────────────────────────────────────────────────────────

    /** Adiciona um jogador. Retorna null se OK, ou mensagem de erro. */
    public synchronized String entrar(String nome, ClienteCallbackInterface callback) {
        if (jogadores.contains(nome))
            return "Você já está nesta sala.";
        if (jogadores.size() >= maxJogadores)
            return "Sala cheia (" + maxJogadores + "/" + maxJogadores + ").";
        if (!"AGUARDANDO".equals(status))
            return "Sala indisponível no momento. Aguarde a próxima rodada.";

        jogadores.add(nome);
        callbacks.put(nome, callback);
        placar.put(nome, 0);

        boolean ehHost = hostJogador == null;
        if (ehHost) hostJogador = nome;

        log("✔ " + nome + (ehHost ? " (host)" : "") + " entrou.");
        List<String> lista = new ArrayList<>(jogadores);
        broadcast(cb -> cb.jogadorEntrou(nome, lista, ehHost));

        return null; // sucesso
    }

    /** Remove um jogador. */
    public synchronized void sair(String nome) {
        if (!jogadores.remove(nome)) return;
        callbacks.remove(nome);
        placar.remove(nome);
        resultados.remove(nome);
        log("✖ " + nome + " saiu.");

        String novoHost = null;
        if (nome.equals(hostJogador)) {
            hostJogador = jogadores.isEmpty() ? null : jogadores.get(0);
            novoHost    = hostJogador;
            if (novoHost != null) log("→ Novo host: " + novoHost);
        }

        if ("EM_ANDAMENTO".equals(status) && jogadores.size() < MIN_JOGADORES) {
            status = "AGUARDANDO";
            resultados.clear();
            log("! Partida encerrada — jogadores insuficientes.");
        }

        List<String> lista     = new ArrayList<>(jogadores);
        String       hostFinal = novoHost;
        broadcast(cb -> cb.jogadorSaiu(nome, lista, hostFinal));
    }

    // ── Controle da partida ───────────────────────────────────────────────────

    public synchronized String iniciarPartida(String solicitante) {
        if (!solicitante.equals(hostJogador))
            return "ERRO:Apenas o host (" + hostJogador + ") pode iniciar.";
        if (jogadores.size() < MIN_JOGADORES)
            return "ERRO:Mínimo " + MIN_JOGADORES + " jogadores. Atual: " + jogadores.size() + ".";
        if ("EM_ANDAMENTO".equals(status))
            return "ERRO:Partida já em andamento.";

        resultados.clear();
        status = "EM_ANDAMENTO";
        log("▶ Rodada " + rodadaAtual + " iniciada por " + solicitante + ".");
        int r = rodadaAtual;
        broadcast(cb -> cb.partidaIniciada(r));
        return "OK:Partida iniciada!";
    }

    public synchronized String novaRodada(String solicitante) {
        if (!solicitante.equals(hostJogador))
            return "ERRO:Apenas o host (" + hostJogador + ") pode iniciar nova rodada.";
        if (!"RESULTADO".equals(status))
            return "ERRO:Aguarde o resultado da rodada atual.";
        if (jogadores.size() < MIN_JOGADORES)
            return "ERRO:Mínimo " + MIN_JOGADORES + " jogadores. Atual: " + jogadores.size() + ".";

        resultados.clear();
        rodadaAtual++;
        status = "EM_ANDAMENTO";
        log("▶ Nova rodada: " + rodadaAtual);
        int r = rodadaAtual;
        broadcast(cb -> cb.novaRodada(r));
        return "OK:Rodada " + rodadaAtual + " iniciada!";
    }

    // ── Rolar dado ────────────────────────────────────────────────────────────

    public synchronized int rolarDado(String nome) {
        if (!jogadores.contains(nome))          return -1;
        if (!"EM_ANDAMENTO".equals(status))      return -1;
        if (resultados.containsKey(nome))        return -1;

        int valor = random.nextInt(FACES_DADO) + 1;
        resultados.put(nome, valor);

        int tr = resultados.size();
        int tj = jogadores.size();
        log("🎲 " + nome + " rolou " + valor + " [" + tr + "/" + tj + "]");

        broadcast(cb -> cb.dadoRolado(nome, valor, tr, tj));

        if (tr == tj) anunciarResultado();
        return valor;
    }

    // ── Resultado ─────────────────────────────────────────────────────────────

    private void anunciarResultado() {
        int maxVal = Collections.max(resultados.values());
        List<String> vencedores = new ArrayList<>();
        for (Map.Entry<String, Integer> e : resultados.entrySet())
            if (e.getValue() == maxVal) vencedores.add(e.getKey());

        if (vencedores.size() == 1)
            placar.merge(vencedores.get(0), 1, Integer::sum);

        status = "RESULTADO";
        String venc = mensagemVencedor(maxVal, vencedores);
        log("🏆 " + venc);

        Map<String, Integer> snapR = new LinkedHashMap<>(resultados);
        Map<String, Integer> snapP = new LinkedHashMap<>(placar);
        broadcast(cb -> cb.resultadoRodada(snapR, venc, snapP));
    }

    private String mensagemVencedor(int maxVal, List<String> vencedores) {
        if (vencedores.size() == 1)
            return "🏆 Vencedor: " + vencedores.get(0) + " com " + maxVal + "!";
        return "🤝 Empate: " + String.join(", ", vencedores) + " — todos com " + maxVal + "!";
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    public synchronized boolean        estaVazia()     { return jogadores.isEmpty(); }
    public synchronized String         getStatus()     { return status; }
    public synchronized String         getHost()       { return hostJogador; }
    public synchronized int            getRodada()     { return rodadaAtual; }
    public synchronized List<String>   getJogadores()  { return new ArrayList<>(jogadores); }
    public synchronized Map<String, Integer> getResultados() { return new LinkedHashMap<>(resultados); }
    public synchronized Map<String, Integer> getPlacar()     { return new LinkedHashMap<>(placar); }
    public synchronized boolean        contem(String n) { return jogadores.contains(n); }

    public synchronized String getVencedor() {
        if (!"RESULTADO".equals(status)) return "Aguardando...";
        int maxVal = Collections.max(resultados.values());
        List<String> venc = new ArrayList<>();
        for (Map.Entry<String, Integer> e : resultados.entrySet())
            if (e.getValue() == maxVal) venc.add(e.getKey());
        return mensagemVencedor(maxVal, venc);
    }

    public synchronized InfoSala toInfo() {
        return new InfoSala(id, nome, hostJogador,
                            new ArrayList<>(jogadores), maxJogadores, status);
    }

    // ── Broadcast ────────────────────────────────────────────────────────────

    @FunctionalInterface
    interface Acao { void executar(ClienteCallbackInterface cb) throws RemoteException; }

    void broadcast(Acao acao) {
        for (Map.Entry<String, ClienteCallbackInterface> e : new ArrayList<>(callbacks.entrySet())) {
            String nome = e.getKey();
            ClienteCallbackInterface cb = e.getValue();
            new Thread(() -> {
                try { acao.executar(cb); }
                catch (RemoteException ex) {
                    log("! Falha callback " + nome);
                    callbacks.remove(nome);
                }
            }, "cb-" + nome).start();
        }
    }

    private void log(String msg) { System.out.println("[SALA " + id + "] " + msg); }
}
