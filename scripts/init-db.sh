#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p target
./mvnw -q dependency:build-classpath -Dmdep.outputFile=target/db-init-classpath.txt
java -Dfile.encoding=UTF-8 --class-path "$(cat target/db-init-classpath.txt)" scripts/DatabaseInit.java
