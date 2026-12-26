#!/bin/sh
set -eu
ref=${1:?Rev34 reference plan directory}
cd "$(dirname "$0")/../.."
t=$(mktemp -d)
trap 'rm -rf -- "$t"' EXIT
src=app/src/main/java/com/ethk3/novaonepro/research/slowstage/WindowMatrixR35.java
sha256sum "$ref/WindowMatrix34.java" "$src" tools/rev35/matrix/WindowParity35.java
javac -d "$t" "$ref/WindowMatrix34.java" "$src" tools/rev35/matrix/WindowParity35.java
java -Xmx128m -cp "$t" WindowParity35
