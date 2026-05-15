package jogodados;

import java.io.Serializable;
import java.util.List;

/**
 * Objeto de transferência que representa o resumo de uma sala.
 * É serializado automaticamente pelo RMI ao ser enviado ao cliente.
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class InfoSala implements Serializable {

    private static final long serialVersionUID = 1L;

    public final String       id;
    public final String       nome;
    public final String       host;
    public final List<String> jogadores;
    public final int          maxJogadores;
    public final String       status;   // AGUARDANDO | EM_ANDAMENTO | RESULTADO

    public InfoSala(String id, String nome, String host,
                    List<String> jogadores, int maxJogadores, String status) {
        this.id           = id;
        this.nome         = nome;
        this.host         = host;
        this.jogadores    = jogadores;
        this.maxJogadores = maxJogadores;
        this.status       = status;
    }

    /** Retorna true se ainda há vagas e a partida não começou. */
    public boolean podeEntrar() {
        return "AGUARDANDO".equals(status) && jogadores.size() < maxJogadores;
    }

    @Override
    public String toString() {
        return String.format("[%s] %-20s | Host: %-15s | %d/%d jogadores | %s",
                id, nome, host, jogadores.size(), maxJogadores, statusLabel());
    }

    private String statusLabel() {
        return switch (status) {
            case "AGUARDANDO"    -> "🟡 Aguardando";
            case "EM_ANDAMENTO"  -> "🟢 Em andamento";
            case "RESULTADO"     -> "🔵 Resultado";
            default              -> status;
        };
    }
}
