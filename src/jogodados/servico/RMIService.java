package jogodados.servico;

import jogodados.ClienteCallbackInterface;
import jogodados.InfoSala;
import jogodados.JogoDadosInterface;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.List;
import java.util.Map;

/**
 * Camada de serviço RMI — isola toda comunicação remota da UI.
 *
 * A UI nunca chama o servidor diretamente; passa por aqui.
 * Todos os métodos lançam RuntimeException em caso de falha RMI,
 * para que a UI possa tratar o erro de forma adequada.
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class RMIService {

    private static final String NOME_SERVICO = "JogoDados";

    private JogoDadosInterface servidor;
    private String             nomeJogador;

    // ── Conexão ───────────────────────────────────────────────────────────────

    public void conectar(String host, int porta) {
        try {
            Registry registry = LocateRegistry.getRegistry(host, porta);
            servidor = (JogoDadosInterface) registry.lookup(NOME_SERVICO);
        } catch (Exception e) {
            throw new RuntimeException("Não foi possível conectar a " + host + ":" + porta +
                                       "\n" + e.getMessage(), e);
        }
    }

    public String registrar(String nome, ClienteCallbackInterface callback) {
        try {
            String resp = servidor.registrar(nome, callback);
            if (resp.startsWith("OK:")) {
                this.nomeJogador = nome;
            }
            return resp;
        } catch (Exception e) {
            throw new RuntimeException("Erro ao registrar: " + e.getMessage(), e);
        }
    }

    public void desregistrar() {
        if (servidor == null || nomeJogador == null) return;
        try { servidor.desregistrar(nomeJogador); } catch (Exception ignored) {}
    }

    // ── Lobby ─────────────────────────────────────────────────────────────────

    public List<InfoSala> listarSalas() {
        try { return servidor.listarSalas(); }
        catch (Exception e) { throw new RuntimeException("Erro ao listar salas: " + e.getMessage(), e); }
    }

    public String criarSala(String nomeSala, int maxJogadores) {
        try { return servidor.criarSala(nomeJogador, nomeSala, maxJogadores); }
        catch (Exception e) { throw new RuntimeException("Erro ao criar sala: " + e.getMessage(), e); }
    }

    public String entrarNaSala(String idSala) {
        try { return servidor.entrarNaSala(nomeJogador, idSala); }
        catch (Exception e) { throw new RuntimeException("Erro ao entrar na sala: " + e.getMessage(), e); }
    }

    public void sairDaSala() {
        try { servidor.sairDaSala(nomeJogador); } catch (Exception ignored) {}
    }

    // ── Jogo ──────────────────────────────────────────────────────────────────

    public String iniciarPartida() {
        try { return servidor.iniciarPartida(nomeJogador); }
        catch (Exception e) { throw new RuntimeException("Erro ao iniciar partida: " + e.getMessage(), e); }
    }

    public int rolarDado() {
        try { return servidor.rolarDado(nomeJogador); }
        catch (Exception e) { throw new RuntimeException("Erro ao rolar dado: " + e.getMessage(), e); }
    }

    public String novaRodada() {
        try { return servidor.novaRodada(nomeJogador); }
        catch (Exception e) { throw new RuntimeException("Erro ao iniciar nova rodada: " + e.getMessage(), e); }
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    public InfoSala obterInfoSala() {
        try { return servidor.obterInfoSala(nomeJogador); }
        catch (Exception e) { return null; }
    }

    public Map<String, Integer> obterResultados() {
        try { return servidor.obterResultados(nomeJogador); }
        catch (Exception e) { return Map.of(); }
    }

    public Map<String, Integer> obterPlacar() {
        try { return servidor.obterPlacar(nomeJogador); }
        catch (Exception e) { return Map.of(); }
    }

    public String getNomeJogador() { return nomeJogador; }
    public boolean estaConectado()  { return servidor != null; }
}
