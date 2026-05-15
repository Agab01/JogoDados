# Jogo de Dados Multiplayer - Java RMI + JavaFX

**Universidade Catolica de Salvador**  
**Disciplina:** Sistemas Distribuidos  
**Discentes:**
- Arthur Gabriel Palmeira Teixeira (200032374)
- Isabel de Oliveira Passos Alves (200031136)

---

## Sobre o projeto

Este projeto e um jogo de dados multiplayer feito em **Java RMI**. A interface grafica do cliente foi feita com **JavaFX**.

A comunicacao segue a regra da disciplina: o jogo usa RMI para:

- cliente chamar metodos remotos no servidor;
- servidor notificar os clientes por callbacks remotos;
- atualizar salas, jogadores, rodadas, resultados e placar.

Nao ha uso de HTTP, socket manual, REST ou banco de dados.

---

## Estrutura

```text
JogoDados/
├── src/jogodados/
│   ├── Servidor.java                 # Inicializa o servidor RMI
│   ├── JogoDadosInterface.java       # Interface remota principal
│   ├── JogoDadosImpl.java            # Implementacao do servidor
│   ├── Sala.java                     # Estado e regras de uma sala
│   ├── InfoSala.java                 # DTO serializado de sala
│   ├── ClienteCallbackInterface.java # Interface de callback
│   ├── Cliente.java                  # Cliente de terminal
│   ├── JogoDadosFX.java              # Cliente com interface JavaFX
│   └── servico/
│       ├── RMIService.java           # Camada de acesso RMI para a UI
│       └── CallbackHandler.java      # Callback RMI para JavaFX
├── compilar.sh
├── iniciar_servidor.sh
├── iniciar_cliente.sh
└── README.md
```

---

## Requisitos

Em todos os computadores que forem executar a aplicacao:

- JDK 21 ou compativel instalado;
- JavaFX SDK instalado;
- Radmin VPN instalado, caso os computadores estejam em redes diferentes.

Nos exemplos deste README, o caminho do JavaFX SDK esta representado como:

```text
C:\CAMINHO\PARA\javafx-sdk-21.0.11
```

Se outro computador instalar o JavaFX em outro local, troque o caminho nos comandos.

---

## Cenario recomendado: 3 PCs pela Radmin VPN

O formato recomendado para teste remoto e:

```text
PC 1: somente servidor
PC 2: cliente jogador A
PC 3: cliente jogador B
```

Os tres computadores entram na mesma rede do **Radmin VPN**. A aplicacao continua usando apenas **RMI**; o Radmin apenas cria uma rede virtual para que os computadores consigam se enxergar.

Exemplo de IPs Radmin:

```text
PC servidor:  26.10.20.30
PC jogador A: 26.40.50.60
PC jogador B: 26.70.80.90
```

Use sempre os IPs exibidos pelo Radmin VPN, nao os IPs da internet comum.

---

## Como configurar o Radmin VPN

1. Instale o Radmin VPN nos 3 computadores.
2. No PC servidor, abra o Radmin VPN e escolha:

```text
Rede / Network
Criar rede / Create network
```

3. Defina um nome e uma senha para a rede.

Exemplo:

```text
Nome da rede: JogoDadosRMI
Senha: uma senha forte
```

4. Nos PCs dos jogadores, abra o Radmin VPN e escolha:

```text
Rede / Network
Entrar em rede / Join network
```

5. Digite o mesmo nome da rede e a mesma senha.
6. Confirme se os 3 computadores aparecem online na janela do Radmin VPN.

Para testar, no PC jogador A ou B, rode:

```powershell
ping 26.10.20.30
```

Troque `26.10.20.30` pelo IP Radmin do PC servidor.

---

## Compilar

Execute este comando na pasta do projeto.

No PowerShell:

```powershell
javac --module-path "C:\CAMINHO\PARA\javafx-sdk-21.0.11\lib" --add-modules javafx.controls -d out src\jogodados\*.java src\jogodados\servico\*.java
```

Se estiver em outro PC, ajuste o caminho do JavaFX SDK.

Exemplo:

```powershell
javac --module-path "C:\CAMINHO\PARA\javafx-sdk-21.0.11\lib" --add-modules javafx.controls -d out src\jogodados\*.java src\jogodados\servico\*.java
```

---

## Executar o PC servidor

No PC que sera somente servidor, rode:

```powershell
java -cp out jogodados.Servidor 1099 1100 26.10.20.30
```

Troque `26.10.20.30` pelo IP Radmin do PC servidor.

Parametros:

```text
1099        porta do RMI Registry
1100        porta fixa do objeto remoto do servidor
26.10.20.30 IP Radmin anunciado pelo servidor
```

Deixe esse terminal aberto enquanto os jogadores estiverem usando o jogo.

---

## Executar o cliente JavaFX no jogador A

No PC jogador A:

```powershell
java --module-path "C:\CAMINHO\PARA\javafx-sdk-21.0.11\lib" --add-modules javafx.controls -cp out jogodados.JogoDadosFX
```

Na tela de conexao, preencha:

```text
Servidor: 26.10.20.30
Porta do servidor: 1099
Seu IP para callback: 26.40.50.60
Sua porta de callback: 1201
Nome: JogadorA
```

Onde:

- `Servidor` e o IP Radmin do PC servidor;
- `Seu IP para callback` e o IP Radmin do proprio PC jogador A;
- `1201` e a porta em que o cliente recebera callbacks RMI do servidor.

---

## Executar o cliente JavaFX no jogador B

No PC jogador B:

```powershell
java --module-path "C:\CAMINHO\PARA\javafx-sdk-21.0.11\lib" --add-modules javafx.controls -cp out jogodados.JogoDadosFX
```

Na tela de conexao, preencha:

```text
Servidor: 26.10.20.30
Porta do servidor: 1099
Seu IP para callback: 26.70.80.90
Sua porta de callback: 1201
Nome: JogadorB
```

A porta `1201` pode ser igual nos dois clientes porque eles estao em computadores diferentes.

Se abrir dois clientes no mesmo computador, use portas diferentes, por exemplo:

```text
Cliente 1: 1201
Cliente 2: 1202
```

---

## Testes de conexão

Antes de abrir o jogo, os clientes podem testar se conseguem acessar o servidor:

```powershell
Test-NetConnection 26.10.20.30 -Port 1099
Test-NetConnection 26.10.20.30 -Port 1100
```

O resultado esperado e:

```text
TcpTestSucceeded : True
```

O servidor tambem precisa conseguir acessar a porta de callback dos clientes.

No PC servidor, teste o jogador A:

```powershell
Test-NetConnection 26.40.50.60 -Port 1201
```

E teste o jogador B:

```powershell
Test-NetConnection 26.70.80.90 -Port 1201
```

---

## Firewall do Windows

Se a conexao falhar, verifique o Firewall do Windows.

Libere o Java nos 3 computadores, principalmente para rede privada:

- `java.exe`
- `javaw.exe`

Portas usadas no exemplo:

```text
Servidor:
1099 - RMI Registry
1100 - objeto remoto do servidor

Clientes:
1201 - callback RMI do cliente
```

---

## Fluxo do jogo

```text
LOGIN
  -> jogador informa servidor, porta, IP de callback, porta de callback e nome

LOBBY
  -> criar sala
  -> listar salas disponiveis
  -> entrar em sala

SALA
  -> host pode iniciar a partida
  -> jogadores recebem notificacoes de entrada e saida

PARTIDA
  -> cada jogador rola o dado uma vez
  -> servidor notifica todos por callback

RESULTADO
  -> placar da rodada e placar acumulado
  -> host pode iniciar nova rodada
```

---

## Arquitetura RMI

```text
Cliente JavaFX A                         Servidor RMI
┌────────────────────┐                  ┌────────────────────────┐
│ RMIService         │ -- chamadas -->  │ JogoDadosImpl          │
│ CallbackHandler    │ <-- callbacks -- │ Salas / jogadores      │
└────────────────────┘                  └────────────────────────┘

Cliente JavaFX B                         Servidor RMI
┌────────────────────┐                  ┌────────────────────────┐
│ RMIService         │ -- chamadas -->  │ JogoDadosImpl          │
│ CallbackHandler    │ <-- callbacks -- │ Salas / jogadores      │
└────────────────────┘                  └────────────────────────┘
```

O servidor chama os callbacks dos clientes para avisar:

- jogador entrou;
- jogador saiu;
- partida iniciou;
- dado foi rolado;
- resultado da rodada saiu;
- nova rodada iniciou;
- lista de salas mudou.

Assim, os clientes nao precisam ficar consultando o servidor repetidamente.
