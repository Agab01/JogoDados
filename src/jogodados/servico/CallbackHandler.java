package jogodados.servico;

import jogodados.ClienteCallbackInterface;
import jogodados.InfoSala;
import javafx.application.Platform;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Implementação do callback RMI que despacha eventos para a thread JavaFX.
 *
 * O RMI chama os métodos desta classe em suas próprias threads.
 * Platform.runLater() garante que a UI seja atualizada na thread correta.
 *
 * O padrão Observer (handlers registrados via setter) desacopla o
 * callback das telas concretas. A tela ativa registra seus handlers
 * ao entrar em cena e os remove ao sair.
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class CallbackHandler extends UnicastRemoteObject implements ClienteCallbackInterface {

    // Handlers registráveis — cada tela conecta os seus
    private Consumer<List<InfoSala>>        onSalasAtualizadas;
    private Consumer<JogadorEntrou>         onJogadorEntrou;
    private Consumer<JogadorSaiu>           onJogadorSaiu;
    private Consumer<Integer>               onPartidaIniciada;
    private Consumer<DadoRolado>            onDadoRolado;
    private Consumer<Resultado>             onResultado;
    private Consumer<Integer>               onNovaRodada;

    public CallbackHandler() throws RemoteException { super(0); }

    public CallbackHandler(int portaCallback) throws RemoteException {
        super(portaCallback);
    }

    // ── Recebimento dos callbacks (thread RMI → thread JavaFX) ───────────────

    @Override
    public void salasAtualizadas(List<InfoSala> salas) throws RemoteException {
        dispatch(() -> { if (onSalasAtualizadas != null) onSalasAtualizadas.accept(salas); });
    }

    @Override
    public void jogadorEntrou(String nome, List<String> lista, boolean isHost) throws RemoteException {
        dispatch(() -> { if (onJogadorEntrou != null) onJogadorEntrou.accept(new JogadorEntrou(nome, lista, isHost)); });
    }

    @Override
    public void jogadorSaiu(String nome, List<String> lista, String novoHost) throws RemoteException {
        dispatch(() -> { if (onJogadorSaiu != null) onJogadorSaiu.accept(new JogadorSaiu(nome, lista, novoHost)); });
    }

    @Override
    public void partidaIniciada(int rodada) throws RemoteException {
        dispatch(() -> { if (onPartidaIniciada != null) onPartidaIniciada.accept(rodada); });
    }

    @Override
    public void dadoRolado(String nome, int valor, int totalRolaram, int total) throws RemoteException {
        dispatch(() -> { if (onDadoRolado != null) onDadoRolado.accept(new DadoRolado(nome, valor, totalRolaram, total)); });
    }

    @Override
    public void resultadoRodada(Map<String, Integer> resultados, String vencedor,
                                Map<String, Integer> placar) throws RemoteException {
        dispatch(() -> { if (onResultado != null) onResultado.accept(new Resultado(resultados, vencedor, placar)); });
    }

    @Override
    public void novaRodada(int rodada) throws RemoteException {
        dispatch(() -> { if (onNovaRodada != null) onNovaRodada.accept(rodada); });
    }

    // ── Registro de handlers ──────────────────────────────────────────────────

    public void onSalasAtualizadas(Consumer<List<InfoSala>> h)   { this.onSalasAtualizadas = h; }
    public void onJogadorEntrou(Consumer<JogadorEntrou> h)       { this.onJogadorEntrou = h; }
    public void onJogadorSaiu(Consumer<JogadorSaiu> h)           { this.onJogadorSaiu = h; }
    public void onPartidaIniciada(Consumer<Integer> h)           { this.onPartidaIniciada = h; }
    public void onDadoRolado(Consumer<DadoRolado> h)             { this.onDadoRolado = h; }
    public void onResultado(Consumer<Resultado> h)               { this.onResultado = h; }
    public void onNovaRodada(Consumer<Integer> h)                { this.onNovaRodada = h; }

    /** Remove todos os handlers (usado ao trocar de tela). */
    public void limparHandlers() {
        onSalasAtualizadas = null;
        onJogadorEntrou    = null;
        onJogadorSaiu      = null;
        onPartidaIniciada  = null;
        onDadoRolado       = null;
        onResultado        = null;
        onNovaRodada       = null;
    }

    // ── Utilitário ────────────────────────────────────────────────────────────

    private void dispatch(Runnable r) { Platform.runLater(r); }

    // ── Records de dados ──────────────────────────────────────────────────────

    public record JogadorEntrou(String nome, List<String> lista, boolean isHost) {}
    public record JogadorSaiu(String nome, List<String> lista, String novoHost)  {}
    public record DadoRolado(String nome, int valor, int totalRolaram, int total){}
    public record Resultado(Map<String, Integer> resultados, String vencedor,
                            Map<String, Integer> placar)                         {}
}
