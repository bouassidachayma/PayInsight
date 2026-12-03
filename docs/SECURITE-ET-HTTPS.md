# Sécurité, HTTPS et installation de l'application mobile

PayInsight manipule des données de paiement : cette page décrit ce qui est protégé, comment le mettre en place, et ce qui
reste à faire avant un usage réel.

## 1. Qui peut faire quoi

| Rôle | Utilise | Peut |
|---|---|---|
| **ADMIN** | tableau de bord (REST), SOAP | tout : CRUD, statistiques, enregistrer des transactions |
| **CUSTOMER** | application mobile (REST `/api/me/*`, lecture des commerçants et codes d'erreur) | voir **ses** transactions et faire **ses** paiements ; **rien d'autre** |
| **AGENT** | nœuds distants (SOAP) | enregistrer/consulter des transactions via le contrat SOAP |

Principes appliqués :

* **Authentification :** mot de passe + jeton signé (REST), identifiants HTTP Basic (SOAP). Aucun compte par défaut.
* **Mots de passe :** jamais stockés : seulement un hachage PBKDF2-HMAC-SHA256 salé (600 000 itérations). Règle : 10 caractères minimum, lettres et chiffres.
* **Jeton :** signé HMAC-SHA256, expire (8 h par défaut), contient le rôle et le client ; toute modification est détectée. Le client **n'envoie jamais** son identifiant : il vient du jeton.
* **Le client ne décide pas du résultat de son paiement :** il envoie seulement `merchantId` et `amount` ; canal, moyen, date et **statut** sont fixés par le serveur (fournisseur de paiement simulé : ≤ 500 TND accepté, au-dessus refusé).
* **Cloisonnement :** un client ne lit que ses transactions ; les autres routes lui répondent 403. Un administrateur ne peut pas utiliser les routes client.
* **Anti-devinette :** 5 échecs en 15 minutes verrouillent temporairement le compte (HTTP 429) ; message identique pour « utilisateur inconnu » et « mauvais mot de passe », avec un coût identique (pas d'énumération par le temps de réponse).
* **Réponses :** `Cache-Control: no-store`, `X-Content-Type-Options: nosniff` ; les erreurs internes n'exposent pas de détails (ils sont dans les journaux du serveur).
* **Application mobile :** à la déconnexion (ou si la session expire), toutes les données mémorisées sur le téléphone sont effacées.

## 2. Créer les comptes

Aucun compte n'existe après `payinsight.sql`. Après avoir configuré `db.properties` :

```bash
scripts/account-tool.sh demo                    # admin, agent et un compte par client, mots de passe ALÉATOIRES affichés une seule fois
scripts/account-tool.sh create alice ADMIN       # demande le mot de passe (non affiché)
scripts/account-tool.sh create c005 CUSTOMER C005
scripts/account-tool.sh passwd c001
scripts/account-tool.sh list
```

Notez les mots de passe dans un gestionnaire de mots de passe. Pour un vrai déploiement, supprimez les comptes de démonstration.

## 3. Réglages importants (`db.properties` ou variables d'environnement)

| Réglage | Variable | Rôle |
|---|---|---|
| `token.secret` | `PAYINSIGHT_TOKEN_SECRET` | secret de signature des jetons (32+ caractères aléatoires). Sans lui : secret aléatoire à chaque démarrage |
| `require.https` | `PAYINSIGHT_REQUIRE_HTTPS` | `true` : l'API REST refuse tout appel qui n'est pas arrivé en HTTPS |
| `tls.keystore`, `tls.password` | `PAYINSIGHT_TLS_KEYSTORE`, `PAYINSIGHT_TLS_PASSWORD` | active HTTPS sur le nœud SOAP |
| `demo.provider` | `PAYINSIGHT_DEMO_PROVIDER` | `false` : les paiements clients restent « pending » |

## 4. Chiffrer les échanges (HTTPS)

Sans HTTPS, mots de passe, jetons et paiements circulent **en clair** : n'importe qui sur le même Wi-Fi peut les lire
(la capture réseau de l'étape 6 du protocole de test le montre).

### 4.1 Certificat (démonstration)

```bash
scripts/make-certificate.sh 192.168.1.20 mon-serveur.local     # toutes les adresses/noms utilisés par les clients
```

Produit dans `certs/` (ignoré par git) : `server.p12` (clé privée : **reste sur les serveurs**), `truststore.p12` et `server.crt`
(à donner aux clients). Un certificat auto-signé chiffre les échanges mais n'est reconnu que des machines qui le reçoivent.

### 4.2 Serveur REST / tableau de bord / application mobile (Tomcat 10.1)

Dans `conf/server.xml`, ajouter à côté du connecteur HTTP :

```xml
<Connector port="8443" protocol="org.apache.coyote.http11.Http11NioProtocol" maxThreads="150"
           SSLEnabled="true" scheme="https" secure="true">
  <SSLHostConfig>
    <Certificate certificateKeystoreFile="/chemin/vers/certs/server.p12"
                 certificateKeystorePassword="MOT_DE_PASSE" certificateKeystoreType="PKCS12" type="RSA"/>
  </SSLHostConfig>
</Connector>
```

Redémarrer Tomcat : `https://<serveur>:8443/PayInsight/`. Pour **interdire** le HTTP simple côté API, définir `require.https=true`
(et ne pas exposer le port 8080 en dehors de la machine).

### 4.3 Nœud SOAP

```bash
export PAYINSIGHT_TLS_KEYSTORE=certs/server.p12
export PAYINSIGHT_TLS_PASSWORD='...'
scripts/soap-server.sh                 # affiche https://…:8086/PayInsight/PaymentService?wsdl
```

### 4.4 Agents et outils côté client

```bash
export PAYINSIGHT_AGENT_USER=agent PAYINSIGHT_AGENT_PASSWORD='...'
scripts/agent.sh --wsdl https://192.168.1.21:8086/PayInsight/PaymentService?wsdl --channel POS \
                 --truststore certs/truststore.p12 --truststore-password '...'
```

Le certificat est vérifié (nom/adresse inclus) : un client qui ne le possède pas est refusé (c'est testé : `TlsSupportTest`).

### 4.5 MySQL sur une autre machine

Utiliser le compte à droits minimaux de `database/create-app-user.sql.example`, limiter le port 3306 au serveur PayInsight
(pare-feu) et ajouter `&sslMode=REQUIRED` à l'URL JDBC.

## 5. Installer l'application mobile sur un téléphone

Un navigateur n'autorise l'**installation** (« ajouter à l'écran d'accueil ») et le **mode hors ligne** que dans un « contexte sécurisé » :
HTTPS avec un certificat **reconnu par le téléphone**, ou l'adresse `localhost`. L'adresse IP de l'ordinateur en HTTP simple ne suffit pas, et un
certificat auto-signé non reconnu non plus (le navigateur peut afficher la page après un avertissement, mais refuse le service worker).
La page **Profil** de l'application indique l'état exact (connexion sécurisée, installation/hors ligne disponibles, mode installé).

| Option | Comment | Convient pour |
|---|---|---|
| **A. USB + `localhost`** | Téléphone Android en mode débogage USB : `adb reverse tcp:8080 tcp:8080`, puis ouvrir `http://localhost:8080/PayInsight/mobile/` sur le téléphone. Le téléphone voit « localhost » = l'ordinateur : contexte sécurisé, aucune configuration de certificat | **la démonstration / la vidéo** (le plus simple) |
| **B. HTTPS avec une autorité locale** | [mkcert](https://github.com/FiloSottile/mkcert) : `mkcert -install`, `mkcert -pkcs12 -p12-file certs/server.p12 192.168.1.20 localhost` (mot de passe `changeit`), connecteur Tomcat du § 4.2, puis installer l'autorité (`mkcert -CAROOT`/`rootCA.pem`) sur le téléphone (Android : Paramètres › Sécurité › Installer un certificat CA ; iOS : installer le profil puis l'activer dans Réglages › Général › Informations › Réglages des certificats). **Ne jamais partager la clé de cette autorité** | un réseau local de test durable |
| **C. Tunnel HTTPS public** | par exemple `cloudflared tunnel --url http://localhost:8080` : fournit une adresse `https://…` au certificat reconnu | essai rapide ; le trafic passe par un tiers : **données fictives uniquement** |
| En production | domaine + certificat d'une autorité publique (Let's Encrypt) derrière un proxy inverse | déploiement réel |

## 6. Limites connues (à citer dans le rapport) et suites

* Pas de révocation d'un jeton avant son expiration (déconnexion = effacement côté client). Production : liste de révocation ou jetons courts + renouvellement.
* Le jeton de l'application mobile est conservé dans le stockage local du navigateur ; l'échappement systématique du HTML limite le risque XSS, une politique `Content-Security-Policy` le réduirait encore.
* SOAP : HTTP Basic sur TLS ; WS-Security serait la norme SOAP complète. Pas de limitation par adresse IP, seulement par compte.
* Pas d'authentification à deux facteurs, pas de journal d'audit des accès, pas de rotation automatique du secret des jetons.
* Les identifiants de démonstration doivent être supprimés avant tout usage réel ; PayInsight ne traite aucun identifiant bancaire réel (principe directeur).
