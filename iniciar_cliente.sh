#!/bin/bash
# iniciar_cliente.sh
HOST=${1:-localhost}
PORTA=${2:-1099}
[ ! -d "out" ] && echo "❌ Execute ./compilar.sh primeiro." && exit 1
java -cp out jogodados.Cliente "$HOST" "$PORTA"
