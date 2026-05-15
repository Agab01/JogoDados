#!/bin/bash
# iniciar_servidor.sh
PORTA=${1:-1099}
[ ! -d "out" ] && echo "❌ Execute ./compilar.sh primeiro." && exit 1
java -cp out jogodados.Servidor "$PORTA"
