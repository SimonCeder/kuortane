#!/bin/bash
set -e
cd "$(dirname "$0")"
JAVA=${JAVA:-java}; JAVAC=${JAVAC:-javac}
if [ -x "$HOME/workspace/tools/jdk21/bin/java" ]; then JAVA="$HOME/workspace/tools/jdk21/bin/java"; JAVAC="$HOME/workspace/tools/jdk21/bin/javac"; fi
mkdir -p out
$JAVAC -d out $(find src -name '*.java')
case "${1:-play}" in
  play) shift; exec $JAVA -cp out com.kuortane.desktop.Main "$@" ;;
  screenshot) exec $JAVA -cp out com.kuortane.desktop.Main --screenshot "${2:-screenshot.png}" ;;
  test) $JAVA -cp out com.kuortane.test.SelfTest; exec $JAVA -cp out com.kuortane.test.AiSelfTest ;;
  bench) shift; exec $JAVA -cp out com.kuortane.ai.Bench "$@" ;;
  *) echo "usage: ./run.sh [play [--graded]|screenshot file|test|bench ...]"; exit 1;;
esac
