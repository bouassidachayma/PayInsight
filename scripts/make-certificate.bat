@echo off
rem Creates a self-signed TLS certificate for PayInsight. Usage: scripts\make-certificate.bat 192.168.1.20 my-server.local
rem List every IP address / host name that clients will use. Output: certs\server.p12 (servers), certs\truststore.p12 (clients).
if "%~1"=="" (echo Give at least one IP address or host name. & exit /b 1)
cd /d "%~dp0.."
if not exist certs mkdir certs
set /p PW=Password for the certificate files (8+ characters; it will be visible): 
set SAN=dns:localhost,ip:127.0.0.1
:loop
if "%~1"=="" goto done
echo %~1| findstr /r "^[0-9.]*$" >nul && (set SAN=%SAN%,ip:%~1) || (set SAN=%SAN%,dns:%~1)
shift
goto loop
:done
del certs\server.p12 certs\truststore.p12 certs\server.crt 2>nul
keytool -genkeypair -alias payinsight -keyalg RSA -keysize 3072 -validity 365 -storetype PKCS12 -keystore certs\server.p12 -storepass %PW% -dname "CN=PayInsight" -ext "SAN=%SAN%"
keytool -exportcert -alias payinsight -keystore certs\server.p12 -storepass %PW% -rfc -file certs\server.crt
keytool -importcert -noprompt -alias payinsight -file certs\server.crt -storetype PKCS12 -keystore certs\truststore.p12 -storepass %PW%
echo Created certs\server.p12 (servers) and certs\truststore.p12 + certs\server.crt (clients). Valid for: %SAN%
