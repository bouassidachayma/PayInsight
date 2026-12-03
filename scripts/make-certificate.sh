#!/bin/sh
# Creates a self-signed TLS certificate for PayInsight (encrypts the traffic; for a demonstration network).
#   scripts/make-certificate.sh 192.168.1.20 my-server.local
# Every IP address and host name that clients will use to reach the server must be listed.
# Output (folder certs/, ignored by git):  server.p12 (private key + certificate, for the servers)
#                                          truststore.p12 (certificate only, to give to the clients)
set -e
if [ "$#" -eq 0 ]; then echo "Give at least one IP address or host name."; exit 1; fi
cd "$(dirname "$0")/.."
mkdir -p certs
printf "Password for the certificate files: "; stty -echo; read PW; stty echo; echo
if [ "${#PW}" -lt 8 ]; then echo "Use at least 8 characters."; exit 1; fi
SAN="dns:localhost,ip:127.0.0.1"
for h in "$@"; do
  case "$h" in *[!0-9.]*) SAN="$SAN,dns:$h" ;; *) SAN="$SAN,ip:$h" ;; esac
done
rm -f certs/server.p12 certs/truststore.p12 certs/server.crt
keytool -genkeypair -alias payinsight -keyalg RSA -keysize 3072 -validity 365 -storetype PKCS12 \
  -keystore certs/server.p12 -storepass "$PW" -dname "CN=PayInsight" -ext "SAN=$SAN"
keytool -exportcert -alias payinsight -keystore certs/server.p12 -storepass "$PW" -rfc -file certs/server.crt
keytool -importcert -noprompt -alias payinsight -file certs/server.crt -storetype PKCS12 \
  -keystore certs/truststore.p12 -storepass "$PW"
echo
echo "Created certs/server.p12 (servers) and certs/truststore.p12 + certs/server.crt (clients)."
echo "Valid for: $SAN"
echo "Keep server.p12 private. Give clients only truststore.p12 or server.crt."
