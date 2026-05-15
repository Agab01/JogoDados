#!/bin/bash
# compilar.sh — Compila o Jogo de Dados Multiplayer
# Universidade Católica de Salvador — Sistemas Distribuídos

set -e
echo "═══════════════════════════════════════════════"
echo "  🎲  Compilando Jogo de Dados Multiplayer"
echo "═══════════════════════════════════════════════"
mkdir -p out
javac -d out src/jogodados/*.java
echo ""
echo "✅ Compilação concluída! Arquivos em: out/"
echo ""
echo "  Iniciar servidor:  ./iniciar_servidor.sh"
echo "  Iniciar cliente:   ./iniciar_cliente.sh"
