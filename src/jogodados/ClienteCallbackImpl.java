package jogodados;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Implementação do callback exportada como objeto remoto.
 * Eventos recebidos são enfileirados e consumidos pela thread de UI.
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class ClienteCallbackImpl extends UnicastRemoteObject
        implements ClienteCallbackInterface {

    private final BlockingQueue<Evento> fila = new LinkedBlockingQueue<>();

    public ClienteCallbackImpl() throws RemoteException { super(0); }

    // ── Recebimento de eventos ────────────────────────────────────────────────

    @Override
    public void salasAtualizadas(List<InfoSala> salas) throws RemoteException {
        fila.add(Evento.salas(salas));
    }

    @Override
    public void jogadorEntrou(String nome, List<String> lista, boolean isHost) throws RemoteException {
        fila.add(Evento.jogadorEntrou(nome, lista, isHost));
    }

    @Override
    public void jogadorSaiu(String nome, List<String> lista, String novoHost) throws RemoteException {
        fila.add(Evento.jogadorSaiu(nome, lista, novoHost));
    }

    @Override
    public void partidaIniciada(int rodada) throws RemoteException {
        fila.add(Evento.partidaIniciada(rodada));
    }

    @Override
    public void dadoRolado(String nome, int valor, int totalRolaram, int total) throws RemoteException {
        fila.add(Evento.dadoRolado(nome, valor, totalRolaram, total));
    }

    @Override
    public void resultadoRodada(Map<String, Integer> resultados, String vencedor,
                                Map<String, Integer> placar) throws RemoteException {
        fila.add(Evento.resultado(resultados, vencedor, placar));
    }

    @Override
    public void novaRodada(int rodada) throws RemoteException {
        fila.add(Evento.novaRodada(rodada));
    }

    // ── Acesso à fila ─────────────────────────────────────────────────────────

    public Evento poll()  { return fila.poll(); }

    public Evento take() throws InterruptedException { return fila.take(); }

    // ── Classe de evento ──────────────────────────────────────────────────────

    public enum Tipo {
        SALAS_ATUALIZADAS,
        JOGADOR_ENTROU, JOGADOR_SAIU,
        PARTIDA_INICIADA, DADO_ROLADO, RESULTADO, NOVA_RODADA
    }

    public static class Evento {
        public final Tipo                 tipo;
        public final List<InfoSala>       salas;
        public final String               nomeJogador;
        public final List<String>         listaJogadores;
        public final boolean              isHost;
        public final int                  valor;
        public final String               mensagem;
        public final Map<String, Integer> resultados;
        public final Map<String, Integer> placar;
        public final int                  totalRolaram;
        public final int                  totalJogadores;

        private Evento(Tipo tipo, List<InfoSala> salas, String nomeJogador,
                       List<String> listaJogadores, boolean isHost, int valor,
                       String mensagem, Map<String, Integer> resultados,
                       Map<String, Integer> placar, int totalRolaram, int totalJogadores) {
            this.tipo           = tipo;
            this.salas          = salas;
            this.nomeJogador    = nomeJogador;
            this.listaJogadores = listaJogadores;
            this.isHost         = isHost;
            this.valor          = valor;
            this.mensagem       = mensagem;
            this.resultados     = resultados;
            this.placar         = placar;
            this.totalRolaram   = totalRolaram;
            this.totalJogadores = totalJogadores;
        }

        static Evento salas(List<InfoSala> s) {
            return new Evento(Tipo.SALAS_ATUALIZADAS, s, null, null, false, 0, null, null, null, 0, 0);
        }
        static Evento jogadorEntrou(String n, List<String> l, boolean h) {
            return new Evento(Tipo.JOGADOR_ENTROU, null, n, l, h, 0, null, null, null, 0, 0);
        }
        static Evento jogadorSaiu(String n, List<String> l, String novoHost) {
            return new Evento(Tipo.JOGADOR_SAIU, null, n, l, false, 0, novoHost, null, null, 0, 0);
        }
        static Evento partidaIniciada(int r) {
            return new Evento(Tipo.PARTIDA_INICIADA, null, null, null, false, r, null, null, null, 0, 0);
        }
        static Evento dadoRolado(String n, int v, int tr, int tj) {
            return new Evento(Tipo.DADO_ROLADO, null, n, null, false, v, null, null, null, tr, tj);
        }
        static Evento resultado(Map<String, Integer> res, String venc, Map<String, Integer> pl) {
            return new Evento(Tipo.RESULTADO, null, null, null, false, 0, venc, res, pl, 0, 0);
        }
        static Evento novaRodada(int r) {
            return new Evento(Tipo.NOVA_RODADA, null, null, null, false, r, null, null, null, 0, 0);
        }
    }
}
