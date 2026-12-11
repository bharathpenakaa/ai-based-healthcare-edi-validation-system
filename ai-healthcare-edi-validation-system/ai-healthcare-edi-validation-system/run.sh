#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
mkdir -p out
javac -d out src/main/java/com/edi/validator/*.java
java -cp out com.edi.validator.Main "${@:-data/sample_837_errors.edi}"
