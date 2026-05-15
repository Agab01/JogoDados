package jogodados;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Inicializa o servidor do Jogo de Dados Multiplayer.
 *
 * Uso: java jogodados.Servidor [portaRegistry] [portaObjeto] [hostAnunciado]
 * Ex:  java jogodados.Servidor 1099 1100 100.64.1.10
 *
 * Universidade Católica de Salvador — Sistemas Distribuídos
 */
public class Servidor {

    private static final String NOME_SERVICO = "JogoDados";
    private static final int    PORTA_PADRAO = 1099;
    private static final int    PORTA_OBJETO_PADRAO = 1100;

    public static void main(String[] args) {
        int porta = PORTA_PADRAO;
        int portaObjeto = PORTA_OBJETO_PADRAO;
        if (args.length > 0) {
            try { porta = Integer.parseInt(args[0]); }
            catch (NumberFormatException e) { System.err.println("[AVISO] Porta inválida, usando " + PORTA_PADRAO); }
        }
        if (args.length > 1) {
            try { portaObjeto = Integer.parseInt(args[1]); }
            catch (NumberFormatException e) { System.err.println("[AVISO] Porta do objeto inválida, usando " + PORTA_OBJETO_PADRAO); }
        }
        if (args.length > 2 && !args[2].isBlank()) {
            System.setProperty("java.rmi.server.hostname", args[2].trim());
        }

        try {
            banner();
            Registry registry = LocateRegistry.createRegistry(porta);
            JogoDadosImpl jogo = new JogoDadosImpl(portaObjeto);
            registry.rebind(NOME_SERVICO, jogo);

            System.out.println("[SERVIDOR] Registro RMI na porta " + porta);
            System.out.println("[SERVIDOR] Objeto remoto na porta " + portaObjeto);
            if (System.getProperty("java.rmi.server.hostname") != null)
                System.out.println("[SERVIDOR] Host anunciado: " + System.getProperty("java.rmi.server.hostname"));
            System.out.println("[SERVIDOR] Serviço \"" + NOME_SERVICO + "\" registrado.");
            System.out.println("[SERVIDOR] Aguardando conexões... (Ctrl+C para encerrar)");
            System.out.println("─".repeat(52));
        } catch (Exception e) {
            System.err.println("[ERRO] Falha ao iniciar: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void banner() {
        System.out.println("═".repeat(52));
        System.out.println("  🎲  JOGO DE DADOS MULTIPLAYER — SERVIDOR  🎲");
        System.out.println("  Universidade Católica de Salvador");
        System.out.println("  Disciplina: Sistemas Distribuídos | Java RMI");
        System.out.println("═".repeat(52));
    }
}
