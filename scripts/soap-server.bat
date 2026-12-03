@echo off
rem Starts the SOAP node. Run "mvn clean package dependency:copy-dependencies -DoutputDirectory=target/lib" first.
cd /d "%~dp0.."
java -cp "target\classes;target\lib\*" com.payinsight.service.soap.PayInsightServer %*
