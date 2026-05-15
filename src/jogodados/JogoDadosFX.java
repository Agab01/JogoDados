package jogodados;

import jogodados.servico.CallbackHandler;
import jogodados.servico.RMIService;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.rmi.server.UnicastRemoteObject;
import java.util.List;
import java.util.Map;

public class JogoDadosFX extends Application {

    private RMIService rmiService;
    private CallbackHandler callbackHandler;

    private Stage janelaPrincipal;
    private Scene cenaConexao, cenaLobby, cenaSala;

    // Componentes do Lobby
    private ListView<InfoSala> listaSalasUI;

    // Componentes da Sala
    private TextArea areaLogs;
    private Label lblStatusSala;
    private ListView<String> listaJogadoresUI;
    private Button btnIniciarPartida, btnRolarDado, btnNovaRodada, btnSairSala;

    // Estado da Sala
    private boolean souHost = false;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        rmiService = new RMIService();

        janelaPrincipal = primaryStage;
        janelaPrincipal.setTitle("Jogo de Dados - RMI Multiplayer");

        // Inicializa as cenas
        criarCenaConexao();
        criarCenaLobby();
        criarCenaSala();

        janelaPrincipal.setScene(cenaConexao);
        janelaPrincipal.show();

        // Garante que o jogador seja deslogado ao fechar a janela
        janelaPrincipal.setOnCloseRequest(e -> desconectar());
    }

    // =========================================================================
    // TELA 1: CONEXÃO
    // =========================================================================
    private void criarCenaConexao() {
        VBox layout = new VBox(15);
        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(30));

        Label lblTitulo = new Label("🎲 Bem-vindo ao Jogo de Dados");
        lblTitulo.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        TextField txtHost = new TextField("localhost");
        txtHost.setPromptText("Host (ex: localhost)");
        TextField txtPorta = new TextField("1099");
        txtPorta.setPromptText("Porta (ex: 1099)");
        TextField txtMeuHost = new TextField();
        txtMeuHost.setPromptText("Seu IP para callback (VPN/IP público)");
        TextField txtPortaCallback = new TextField("1201");
        txtPortaCallback.setPromptText("Porta callback (ex: 1201)");
        TextField txtNome = new TextField();
        txtNome.setPromptText("Seu Nome de Jogador");

        Button btnConectar = new Button("Conectar e Entrar");
        btnConectar.setStyle("-fx-base: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold;");

        btnConectar.setOnAction(e -> {
            try {
                String host = txtHost.getText().trim();
                int porta = Integer.parseInt(txtPorta.getText().trim());
                String meuHost = txtMeuHost.getText().trim();
                int portaCallback = txtPortaCallback.getText().trim().isEmpty()
                        ? 0
                        : Integer.parseInt(txtPortaCallback.getText().trim());
                String nome = txtNome.getText().trim();

                if (nome.isEmpty()) throw new IllegalArgumentException("O nome não pode ser vazio.");
                if (meuHost.isEmpty())
                    System.clearProperty("java.rmi.server.hostname");
                else
                    System.setProperty("java.rmi.server.hostname", meuHost);

                callbackHandler = new CallbackHandler(portaCallback);
                rmiService.conectar(host, porta);
                String resp = rmiService.registrar(nome, callbackHandler);

                if (resp.startsWith("OK:")) {
                    configurarHandlersLobby(); // Ativa escuta do lobby
                    atualizarListaSalas(rmiService.listarSalas());
                    janelaPrincipal.setScene(cenaLobby);
                } else {
                    mostrarErro("Erro ao registrar", resp.substring(5));
                }
            } catch (Exception ex) {
                mostrarErro("Falha na Conexão", ex.getMessage());
            }
        });

        layout.getChildren().addAll(lblTitulo,
                new Label("Servidor:"), txtHost,
                new Label("Porta do servidor:"), txtPorta,
                new Label("Seu IP para callback:"), txtMeuHost,
                new Label("Sua porta de callback:"), txtPortaCallback,
                new Label("Nome:"), txtNome,
                btnConectar);
        cenaConexao = new Scene(layout, 420, 560);
    }

    // =========================================================================
    // TELA 2: LOBBY
    // =========================================================================
    private void criarCenaLobby() {
        VBox layout = new VBox(10);
        layout.setPadding(new Insets(20));

        Label lblTitulo = new Label("Salas Disponíveis");
        lblTitulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        listaSalasUI = new ListView<>();
        
        Button btnCriarSala = new Button("Criar Nova Sala");
        Button btnEntrarSala = new Button("Entrar na Sala");
        Button btnSairJogo = new Button("Desconectar");

        btnCriarSala.setOnAction(e -> {
            TextInputDialog dialog = new TextInputDialog("Minha Sala");
            dialog.setTitle("Criar Sala");
            dialog.setHeaderText("Digite o nome da nova sala:");
            dialog.showAndWait().ifPresent(nomeSala -> {
                try {
                    String resp = rmiService.criarSala(nomeSala, 4); // max 4 jogadores por padrão
                    if (resp.startsWith("OK:")) {
                        entrarNaSalaUI(resp.substring(3), true);
                    } else {
                        mostrarErro("Erro", resp.substring(5));
                    }
                } catch (Exception ex) {
                    mostrarErro("Erro", ex.getMessage());
                }
            });
        });

        btnEntrarSala.setOnAction(e -> {
            InfoSala selecionada = listaSalasUI.getSelectionModel().getSelectedItem();
            if (selecionada != null) {
                try {
                    String resp = rmiService.entrarNaSala(selecionada.id);
                    if (resp.startsWith("OK:")) {
                        entrarNaSalaUI(selecionada.id, false);
                    } else {
                        mostrarErro("Erro", resp.substring(5));
                    }
                } catch (Exception ex) {
                    mostrarErro("Erro", ex.getMessage());
                }
            }
        });

        btnSairJogo.setOnAction(e -> {
            desconectar();
            janelaPrincipal.setScene(cenaConexao);
        });

        HBox botoes = new HBox(10, btnCriarSala, btnEntrarSala);
        layout.getChildren().addAll(lblTitulo, listaSalasUI, botoes, btnSairJogo);
        cenaLobby = new Scene(layout, 500, 400);
    }

    private void configurarHandlersLobby() {
        callbackHandler.limparHandlers();
        callbackHandler.onSalasAtualizadas(this::atualizarListaSalas);
    }

    private void atualizarListaSalas(List<InfoSala> salas) {
        listaSalasUI.getItems().clear();
        listaSalasUI.getItems().addAll(salas);
    }

    // =========================================================================
    // TELA 3: SALA DE JOGO
    // =========================================================================
    private void criarCenaSala() {
        BorderPane layout = new BorderPane();
        layout.setPadding(new Insets(10));

        // TOPO: Status
        lblStatusSala = new Label("Status: AGUARDANDO");
        lblStatusSala.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        layout.setTop(lblStatusSala);

        // CENTRO: Logs do Jogo
        areaLogs = new TextArea();
        areaLogs.setEditable(false);
        areaLogs.setStyle("-fx-font-family: monospace;");
        layout.setCenter(areaLogs);

        // DIREITA: Jogadores
        VBox painelDir = new VBox(5);
        painelDir.setPadding(new Insets(0, 0, 0, 10));
        painelDir.getChildren().add(new Label("Jogadores:"));
        listaJogadoresUI = new ListView<>();
        listaJogadoresUI.setPrefWidth(150);
        painelDir.getChildren().add(listaJogadoresUI);
        layout.setRight(painelDir);

        // BAIXO: Controles
        HBox painelBaixo = new HBox(10);
        painelBaixo.setPadding(new Insets(10, 0, 0, 0));
        painelBaixo.setAlignment(Pos.CENTER);

        btnIniciarPartida = new Button("▶ Iniciar Partida");
        btnNovaRodada = new Button("🔄 Nova Rodada");
        btnRolarDado = new Button("🎲 Rolar Dado");
        btnSairSala = new Button("Sair da Sala");

        btnRolarDado.setStyle("-fx-base: #2196F3; -fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");

        // Ações dos Botões da Sala
        btnIniciarPartida.setOnAction(e -> {
            try {
                String resp = rmiService.iniciarPartida();
                if (!resp.startsWith("OK:")) mostrarErro("Aviso", resp.substring(5));
            } catch (Exception ex) { mostrarErro("Erro", ex.getMessage()); }
        });

        btnNovaRodada.setOnAction(e -> {
            try {
                String resp = rmiService.novaRodada();
                if (!resp.startsWith("OK:")) mostrarErro("Aviso", resp.substring(5));
            } catch (Exception ex) { mostrarErro("Erro", ex.getMessage()); }
        });

        btnRolarDado.setOnAction(e -> {
            try {
                int valor = rmiService.rolarDado();
                if (valor != -1) {
                    btnRolarDado.setDisable(true);
                } else {
                    mostrarErro("Aviso", "Você não pode rolar o dado agora.");
                }
            } catch (Exception ex) { mostrarErro("Erro", ex.getMessage()); }
        });

        btnSairSala.setOnAction(e -> {
            rmiService.sairDaSala();
            configurarHandlersLobby();
            atualizarListaSalas(rmiService.listarSalas());
            janelaPrincipal.setScene(cenaLobby);
        });

        painelBaixo.getChildren().addAll(btnIniciarPartida, btnRolarDado, btnNovaRodada, btnSairSala);
        layout.setBottom(painelBaixo);

        cenaSala = new Scene(layout, 650, 450);
    }

    private void entrarNaSalaUI(String idSala, boolean isHost) {
        this.souHost = isHost;
        areaLogs.clear();
        areaLogs.appendText("Entrou na sala: " + idSala + "\n");
        
        InfoSala info = rmiService.obterInfoSala();
        if (info != null) {
            sincronizarEstadoSala(info);
        }

        configurarHandlersSala();
        janelaPrincipal.setScene(cenaSala);
    }

    private void configurarHandlersSala() {
        callbackHandler.limparHandlers();

        callbackHandler.onJogadorEntrou(ev -> {
            areaLogs.appendText("➕ " + ev.nome() + " entrou.\n");
            atualizarListaJogadores(ev.lista());
        });

        callbackHandler.onJogadorSaiu(ev -> {
            String statusAnterior = lblStatusSala.getText().replace("Status: ", "");
            areaLogs.appendText("➖ " + ev.nome() + " saiu.\n");
            InfoSala info = rmiService.obterInfoSala();
            if (info != null) {
                sincronizarEstadoSala(info);
                if (ev.novoHost() != null && ev.novoHost().equals(rmiService.getNomeJogador())) {
                    areaLogs.appendText("👑 Você agora é o HOST da sala!\n");
                }
                if ("EM_ANDAMENTO".equals(statusAnterior) && "AGUARDANDO".equals(info.status)) {
                    areaLogs.appendText("Partida encerrada: jogadores insuficientes.\n");
                }
            } else {
                atualizarListaJogadores(ev.lista());
            }
        });

        callbackHandler.onPartidaIniciada(rodada -> {
            areaLogs.appendText("\n▶▶▶ PARTIDA INICIADA - Rodada " + rodada + " ◀◀◀\n");
            atualizarBotoesSala("EM_ANDAMENTO");
        });

        callbackHandler.onDadoRolado(ev -> {
            String eu = ev.nome().equals(rmiService.getNomeJogador()) ? " (Você)" : "";
            areaLogs.appendText("🎲 " + ev.nome() + eu + " rolou: " + ev.valor() + " [" + ev.totalRolaram() + "/" + ev.total() + "]\n");
        });

        callbackHandler.onResultado(ev -> {
            areaLogs.appendText("\n=== RESULTADO ===\n");
            ev.resultados().forEach((jogador, valor) -> areaLogs.appendText("  " + jogador + ": " + valor + "\n"));
            areaLogs.appendText("🏆 " + ev.vencedor() + "\n");
            
            areaLogs.appendText("\n📊 PLACAR GERAL:\n");
            ev.placar().forEach((jogador, vitorias) -> areaLogs.appendText("  " + jogador + ": " + vitorias + " vitória(s)\n"));
            areaLogs.appendText("=================\n");
            
            atualizarBotoesSala("RESULTADO");
        });

        callbackHandler.onNovaRodada(rodada -> {
            areaLogs.appendText("\n▶▶▶ NOVA RODADA: " + rodada + " ◀◀◀\n");
            atualizarBotoesSala("EM_ANDAMENTO");
        });
    }

    private void atualizarListaJogadores(List<String> jogadores) {
        listaJogadoresUI.getItems().clear();
        listaJogadoresUI.getItems().addAll(jogadores);
    }

    private void sincronizarEstadoSala(InfoSala info) {
        souHost = rmiService.getNomeJogador().equals(info.host);
        atualizarListaJogadores(info.jogadores);
        atualizarBotoesSala(info.status);
    }

    private void atualizarBotoesSala(String status) {
        lblStatusSala.setText("Status: " + status);
        
        // Regras de visibilidade e ativação
        btnIniciarPartida.setVisible(souHost && "AGUARDANDO".equals(status));
        btnIniciarPartida.setManaged(souHost && "AGUARDANDO".equals(status));

        btnNovaRodada.setVisible(souHost && "RESULTADO".equals(status));
        btnNovaRodada.setManaged(souHost && "RESULTADO".equals(status));

        btnRolarDado.setDisable(!"EM_ANDAMENTO".equals(status));
    }

    private void mostrarErro(String titulo, String mensagem) {
        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.setContentText(mensagem);
        alerta.showAndWait();
    }

    private void desconectar() {
        rmiService.desregistrar();
        if (callbackHandler != null) {
            try { UnicastRemoteObject.unexportObject(callbackHandler, true); }
            catch (Exception ignored) {}
            callbackHandler = null;
        }
    }
}
