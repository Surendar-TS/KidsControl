#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/tests
java com.sun.tools.javac.Main -d build/tests src/family/kidscontrol/{Rules,Wire}.java tests/Checks.java
java -ea -cp build/tests family.kidscontrol.Checks
python3 tests/ui.py
