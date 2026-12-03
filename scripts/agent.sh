#!/bin/sh
# Starts a channel agent. Example:
#   scripts/agent.sh --wsdl http://192.168.1.20:8086/PayInsight/PaymentService?wsdl --channel POS --count 50 --delay 500
cd "$(dirname "$0")/.." || exit 1
exec java $JAVA_OPTS -cp "target/classes:target/lib/*" com.payinsight.agent.ChannelAgent "$@"
