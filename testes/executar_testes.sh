#!/usr/bin/env bash
# Compila e executa as duas suítes. Requer apenas JDK 17+ (testado com OpenJDK 24).
# Uso (a partir da raiz do repositório):  bash testes/executar_testes.sh
set -euo pipefail
RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
cd "$RAIZ"
rm -rf build && mkdir -p build/legado build/revisado evidencias

echo "== Compilando LEGADO (original/ intacto + testes) =="
javac -encoding UTF-8 -d build/legado original/*.java testes/comum/*.java testes/legado/*.java
echo "== Compilando REVISADO (revisado/ + testes) =="
javac -encoding UTF-8 -d build/revisado revisado/*.java testes/comum/*.java testes/revisado/*.java

echo
java -cp build/legado TestesLegado | tee evidencias/saida_testes_legado.md
java -cp build/revisado TestesRevisado | tee evidencias/saida_testes_revisado.md
