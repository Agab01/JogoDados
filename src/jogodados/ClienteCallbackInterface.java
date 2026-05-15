package jogodados;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Map;

/**
 * Interface de callback: o SERVIDOR chama métodos no CLIENTE.
 * Elimina polling — cada evento chega em tempo real.
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public interface ClienteCallbackInterface extends Remote {

    // ── Lobby global ──────────────────────────────────────────────────────────

    /** Lista de salas foi atualizada (sala criada, removida ou alterada). */
    void salasAtualizadas(List<InfoSala> salas) throws RemoteException;

    // ── Dentro da sala ────────────────────────────────────────────────────────

    /** Um jogador entrou na sala. */
    void jogadorEntrou(String nome, List<String> listaAtual, boolean isHost)
            throws RemoteException;

    /** Um jogador saiu da sala. */
    void jogadorSaiu(String nome, List<String> listaAtual, String novoHost)
            throws RemoteException;

    /** Host iniciou a partida. */
    void partidaIniciada(int rodada) throws RemoteException;

    /** Um jogador rolou o dado. */
    void dadoRolado(String nome, int valor, int totalRolaram, int totalJogadores)
            throws RemoteException;

    /** Resultado final da rodada. */
    void resultadoRodada(Map<String, Integer> resultados, String vencedor,
                         Map<String, Integer> placar) throws RemoteException;

    /** Host iniciou nova rodada. */
    void novaRodada(int rodada) throws RemoteException;
}
