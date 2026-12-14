#!/bin/bash
set -e
cd "$(dirname "$0")"
JAVA=${JAVA:-java}; JAVAC=${JAVAC:-javac}
if [ -x "$HOME/workspace/tools/jdk21/bin/java" ]; then JAVA="$HOME/workspace/tools/jdk21/bin/java"; JAVAC="$HOME/workspace/tools/jdk21/bin/javac"; fi
mkdir -p out
$JAVAC -d out $(find src -name '*.java')
case "${1:-play}" in
  play) exec $JAVA -cp out com.kuortane.desktop.Main ;;
  screenshot) exec $JAVA -cp out com.kuortane.desktop.Main --screenshot "${2:-screenshot.png}" ;;
  test) $JAVA -cp out com.kuortane.test.SelfTest; exec $JAVA -cp out com.kuortane.test.AiSelfTest ;;
  bench) shift; exec $JAVA -cp out com.kuortane.ai.Bench "$@" ;;
  *) echo "usage: ./run.sh [play|screenshot file|test|bench games tempo]"; exit 1;;
esac
