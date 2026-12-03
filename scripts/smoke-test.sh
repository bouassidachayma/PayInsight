#!/bin/sh
# Run "mvn clean package dependency:copy-dependencies -DoutputDirectory=target/lib" first.
cd "$(dirname "$0")/.." || exit 1
exec java $JAVA_OPTS -cp "target/classes:target/lib/*" com.payinsight.tools.DistributedSmokeTest "$@"
