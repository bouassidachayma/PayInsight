@echo off
rem Starts a channel agent. Example:
rem   scripts\agent.bat --wsdl http://192.168.1.20:8086/PayInsight/PaymentService?wsdl --channel POS --count 50 --delay 500
cd /d "%~dp0.."
java -cp "target\classes;target\lib\*" com.payinsight.agent.ChannelAgent %*
