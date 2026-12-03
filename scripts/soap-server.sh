#!/bin/sh
# Starts the SOAP node. Run "mvn clean package dependency:copy-dependencies -DoutputDirectory=target/lib" first.
# Optional arguments: [host] [port] (default 0.0.0.0 8086)
cd "$(dirname "$0")/.." || exit 1
exec java $JAVA_OPTS -cp "target/classes:target/lib/*" com.payinsight.service.soap.PayInsightServer "$@"
