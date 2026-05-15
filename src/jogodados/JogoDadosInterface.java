package jogodados;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Map;

/**
 * Interface remota principal do sistema.
 *
 * Dividida em dois contextos:
 *
 *   LOBBY GLOBAL  — métodos chamados antes de entrar em uma sala
 *                   (registrar, criar sala, listar salas, entrar na sala)
 *
 *   DENTRO DA SALA — métodos chamados após entrar em uma sala
 *                   (iniciar partida, rolar dado, nova rodada, etc.)
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public interface JogoDadosInterface extends Remote {

    // ═══════════════════════════════════════════════════════════════
    //  LOBBY GLOBAL
    // ═══════════════════════════════════════════════════════════════

    /**
     * Registra o jogador no servidor e seu callback para notificações.
     * Deve ser chamado antes de qualquer outra operação.
     *
     * @return "OK:nomeJogador" ou "ERRO:motivo"
     */
    String registrar(String nomeJogador, ClienteCallbackInterface callback)
            throws RemoteException;

    /**
     * Remove o jogador do servidor (e da sala, se estiver em uma).
     */
    void desregistrar(String nomeJogador) throws RemoteException;

    /**
     * Cria uma nova sala e já coloca o criador como host dela.
     *
     * @param nomeSala     Nome visível da sala.
     * @param maxJogadores Limite de jogadores (2–8).
     * @return "OK:idSala" ou "ERRO:motivo"
     */
    String criarSala(String nomeJogador, String nomeSala, int maxJogadores)
            throws RemoteException;

    /**
     * Retorna a lista de todas as salas disponíveis no servidor.
     */
    List<InfoSala> listarSalas() throws RemoteException;

    /**
     * Entra em uma sala existente.
     *
     * @param idSala ID da sala (ex: "SALA-1")
     * @return "OK:nomeSala" ou "ERRO:motivo"
     */
    String entrarNaSala(String nomeJogador, String idSala) throws RemoteException;

    /**
     * Sai da sala atual (volta ao lobby).
     */
    void sairDaSala(String nomeJogador) throws RemoteException;

    // ═══════════════════════════════════════════════════════════════
    //  DENTRO DA SALA
    // ═══════════════════════════════════════════════════════════════

    /**
     * Inicia a partida na sala do jogador (apenas o host pode).
     */
    String iniciarPartida(String nomeJogador) throws RemoteException;

    /**
     * Rola o dado para o jogador na rodada atual.
     *
     * @return Valor (1–6), ou -1 se não permitido.
     */
    int rolarDado(String nomeJogador) throws RemoteException;

    /**
     * Inicia nova rodada na sala (apenas o host pode).
     */
    String novaRodada(String nomeJogador) throws RemoteException;

    // ── Consultas de estado da sala ───────────────────────────────────────────

    InfoSala        obterInfoSala(String nomeJogador)    throws RemoteException;
    List<String>    listarJogadoresSala(String nomeSala) throws RemoteException;
    Map<String, Integer> obterResultados(String nomeJogador) throws RemoteException;
    Map<String, Integer> obterPlacar(String nomeJogador)     throws RemoteException;
    String          obterVencedor(String nomeJogador)    throws RemoteException;
    int             obterRodadaAtual(String nomeJogador) throws RemoteException;
}
