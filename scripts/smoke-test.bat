@echo off
rem Run "mvn clean package dependency:copy-dependencies -DoutputDirectory=target/lib" first.
cd /d "%~dp0.."
java %JAVA_OPTS% -cp "target\classes;target\lib\*" com.payinsight.tools.DistributedSmokeTest %*
