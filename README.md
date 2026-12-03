# PayInsight

**Plateforme intelligente multi-canaux de gestion et de surveillance des paiements électroniques**
Mini-projet *Architecture SOA et services web* – LSI3 – Faculté des Sciences de Sfax – 2026-2027

PayInsight centralise l'enregistrement, le suivi et l'analyse des transactions de paiement réalisées sur
quatre canaux : **ONLINE**, **MOBILE**, **ATM** et **POS**.

> **Principe directeur :** PayInsight *gère et surveille* les transactions. Il ne transfère pas d'argent
> et ne traite aucun identifiant bancaire réel.

## Architecture

```
 Tableau de bord web (index.html) ──REST/JSON──┐
 Postman / autres clients ─────────REST/JSON───┤      ┌──────────────────────────────┐
                                               ├────► │  Couche SERVICE              │
 SoapUI / SoapClientDemo ───────────SOAP/XML───┘      │  service.rest  |  service.soap│
                                                      └──────────────┬───────────────┘
                                                                     ▼
                                                      ┌──────────────────────────────┐
                                                      │  Couche MÉTIER               │
                                                      │  business.PaymentBusinessService
                                                      │  validation.TransactionRules │  ← règles uniques
                                                      └──────────────┬───────────────┘
                                                                     ▼
                                                      ┌──────────────────────────────┐
                                                      │  Couche ACCÈS AUX DONNÉES    │  dao.* (JDBC)
                                                      └──────────────┬───────────────┘
                                                                     ▼
                                                                  MySQL
        Couche MODÈLE : model.* (Transaction, Customer, Merchant, Terminal… annotés JAXB)
        Volet XML     : xml.* + Main (XSD, règles métier, XPath) – mêmes règles que REST et SOAP
```

* **REST et SOAP appellent la même couche métier** : une règle n'est écrite qu'une fois.
* **SOAP** (contrat WSDL, SOAP Fault) pour les opérations « contractuelles » : consulter, **valider**, **enregistrer** une transaction, statistiques.
* **REST** (ressources, verbes HTTP, JSON) pour la gestion des ressources et le tableau de bord : CRUD complet sur transactions, clients, commerçants, terminaux.

## Application répartie et application mobile

PayInsight est aussi une **application répartie** (plusieurs nœuds sur plusieurs machines qui coopèrent par
services web) et possède une **application mobile** pour les clients. Voir les deux sections dédiées plus bas.

## Structure du projet

| Dossier / fichier | Contenu |
|---|---|
| `src/main/resources/data/payments.xml`, `payments.xsd` | Document XML multi-canaux et son schéma (types, énumérations, motifs, `xs:key`/`xs:keyref`, `xs:unique`) |
| `src/main/resources/data/invalid/` | Deux fichiers volontairement invalides (rejeté par le XSD / rejeté par les règles métier) |
| `database/payinsight.sql` | Création de la base MySQL + jeu de données de test (`create-app-user.sql.example` : compte MySQL à droits minimaux) |
| `src/main/java/com/payinsight/` | `model`, `dao`, `business`, `validation`, `xml`, `service/soap`, `service/rest`, `config`, `exception`, `Main` |
| `src/main/webapp/index.html` | Tableau de bord d'administration (remplace la console), mode « Live » |
| `src/main/webapp/mobile/` | **Application mobile** (PWA installable : page, manifeste, service worker, icônes) |
| `src/main/java/com/payinsight/agent/` | **Nœuds distants** : `ChannelAgent` (agent de canal) et `TransactionGenerator` |
| `src/main/java/com/payinsight/security/`, `tools/` | **Sécurité** (mots de passe, jetons, rôles, TLS) ; `AccountTool` (comptes) et `DistributedSmokeTest` (test de bout en bout) |
| `scripts/` | Lanceurs `.sh` / `.bat` : nœud SOAP, agents, comptes, test de bout en bout, génération du certificat |
| `docs/` | `SECURITE-ET-HTTPS.md` (sécurité, HTTPS, installation du mobile) et `PROTOCOLE-TESTS-REPARTIS.md` (tests sur plusieurs machines) |
| `src/test/java/` | Tests JUnit 4 |
| `postman/` | Collection Postman (38 requêtes, avec cas d'erreur) |
| `soap-samples/` | Exemples de requêtes SOAP (SoapUI les génère aussi depuis le WSDL) |

## Prérequis

Java 17, Maven 3.9+, MySQL 8.0.16+ (les contraintes `CHECK` sont appliquées à partir de cette version), Tomcat 10.1 (Jakarta EE 10).

## Installation

1. **Créer la base** (attention : le script supprime et recrée les tables PayInsight) :
   ```bash
   mysql -u root -p < database/payinsight.sql
   ```
2. **Configurer l'accès à MySQL** : aucun mot de passe n'est écrit dans le code.
   ```bash
   cp src/main/resources/db.properties.example src/main/resources/db.properties
   # puis éditer db.properties (user / password)
   ```
   `db.properties` est dans `.gitignore`. On peut aussi utiliser les variables d'environnement
   `PAYINSIGHT_DB_URL`, `PAYINSIGHT_DB_USER`, `PAYINSIGHT_DB_PASSWORD`.
3. **Construire** : `mvn clean package dependency:copy-dependencies -DoutputDirectory=target/lib` → produit `target/PayInsight.war` et les bibliothèques des outils.
4. **Créer les comptes** (aucun compte n'existe par défaut) :
   ```bash
   scripts/account-tool.sh demo      # admin, agent, un compte par client ; mots de passe aléatoires affichés UNE fois
   ```
5. **Secret des jetons** (recommandé) : `PAYINSIGHT_TOKEN_SECRET` (32+ caractères aléatoires) ; sans lui, tout le monde est déconnecté à chaque redémarrage.

## Lancement

| Volet | Commande / action | Adresse |
|---|---|---|
| **REST + tableau de bord** | Copier `target/PayInsight.war` dans `webapps/` de Tomcat et le démarrer | `http://localhost:8080/PayInsight/` (connexion **administrateur** requise) · `…/api/…` ; en réseau : **HTTPS** `https://<serveur>:8443/PayInsight/` (voir `docs/SECURITE-ET-HTTPS.md`) |
| **Application mobile** | Incluse dans le WAR | `http://localhost:8080/PayInsight/mobile/` (sur un téléphone : voir « Application mobile » : installation en HTTPS ou via `localhost`) |
| **SOAP** | Exécuter `com.payinsight.service.soap.PayInsightServer` (IntelliJ) ou `scripts/soap-server.sh` | WSDL : `http://localhost:8086/PayInsight/PaymentService?wsdl` (le serveur écoute sur toutes les interfaces et affiche ses adresses réseau) |
| **Client SOAP (proxy généré)** | Exécuter `SoapClientDemo` (serveur SOAP démarré ; identifiants dans `SOAP_USER` / `SOAP_PASSWORD`) | console |
| **XML / XSD / XPath** | Exécuter `com.payinsight.Main` (option : chemin d'un autre fichier XML) | console |

Le port de Tomcat peut différer (8081…) : adapter la variable `baseUrl` de la collection Postman.

## API REST (`/api`)

**Toutes les routes exigent un jeton** (`Authorization: Bearer …`), sauf `POST /api/auth/login`. Les routes ci-dessous sont réservées aux
**administrateurs** ; un client n'a accès qu'à `/api/me/*` et à la lecture des commerçants et des codes d'erreur.

| Méthode | URI | Rôle | Résultat |
|---|---|---|---|
| POST | `/auth/login` `{"username","password"}` | public | 200 `{token, expiresIn, role, customerId, name}` · 401 · 429 (trop d'échecs) |
| GET | `/me` | CUSTOMER | profil du client connecté |
| GET | `/me/transactions?status=` | CUSTOMER | **ses** transactions uniquement |
| POST | `/me/payments` `{"merchantId","amount"}` | CUSTOMER | 201 : canal, moyen, date et **statut** fixés par le serveur |

Routes d'administration :

| Méthode | URI | Succès | Erreurs |
|---|---|---|---|
| GET | `/transactions?channel=&status=&customerId=&merchantId=&minAmount=` | 200 | 400 (filtre invalide) |
| GET | `/transactions/{id}` | 200 | 404 |
| POST | `/transactions` (l'`id` est **facultatif** : le serveur attribue le suivant) | 201 + `Location` | 400 (règle violée, liste détaillée), 409 (ID déjà utilisé) |
| PUT | `/transactions/{id}` | 200 | 400, 404 |
| DELETE | `/transactions/{id}` | 204 | 404 |
| POST | `/transactions/validate` | 200 (`valid`, `errors`) | – |
| GET/POST/PUT/DELETE | `/customers`, `/merchants`, `/terminals` (+ `/{id}`) | 200 / 201 / 204 | 400, 404, 409 (ex. suppression d'un client qui a des transactions) |
| GET | `/stats/channels` | 200 | – |
| GET | `/error-codes` | 200 | – |

Toutes les erreurs ont le même corps JSON : `{"status":400,"error":"VALIDATION_FAILED","message":"…","details":["…"]}`.

## Service SOAP

Espace de noms `http://payinsight.com/payment`, service `PaymentService`, port `PaymentPort`.

`getTransaction`, `getTransactionsByChannel`, `getApprovedTransactions`, `getTransactionsAboveAmount`,
`getTransactionCount`, `validateTransaction`, `registerTransaction` (id facultatif), `getChannelStatistics`,
et les données de référence `getCustomers`, `getMerchants`, `getTerminals`, `getErrorCodes`
(un nœud distant n'a besoin de rien d'autre que ce contrat).

**Identifiants HTTP Basic obligatoires** (compte AGENT ou ADMIN ; un compte client reçoit `FORBIDDEN`). Le WSDL lui-même reste public.

Les erreurs métier sont renvoyées sous forme de **SOAP Fault** (`PaymentFault`) avec un code
(`UNAUTHORIZED`, `FORBIDDEN`, `TOO_MANY_ATTEMPTS`, `VALIDATION_FAILED`, `NOT_FOUND`, `CONFLICT`, `INTERNAL_ERROR`) et la liste des problèmes.

Cycle de vie illustré : annotations (`@WebService`, `@WebMethod`, `@WebParam`, `@WebFault`) → publication
(`Endpoint.publish`) → WSDL/XSD générés → proxy client (`Service.getPort`) → tests SoapUI → SOAP Fault → objets JAXB.

## Application répartie

Une application répartie est formée de composants qui s'exécutent sur des machines différentes et
communiquent par le réseau. PayInsight est découpée en **nœuds indépendants** ; chacun peut tourner sur sa propre machine.

```
   Machine A                Machine B                         Machine C                  Machines D, E, F…
 ┌───────────┐  JDBC   ┌──────────────────────────┐        ┌─────────────────┐ SOAP  ┌───────────────────────┐
 │  MySQL    │◄────────┤ Tomcat : REST + tableau  │        │ Nœud SOAP       │◄──────┤ Agents de canal       │
 │ (données) │         │ de bord + appli mobile   │        │ (PaymentService)│ HTTP  │ ATM · POS · ONLINE ·  │
 └───────────┘◄──────────────────────────────────┼────────┤ + couche métier │       │ MOBILE (simulés)      │
        ▲   JDBC                                 │        └─────────────────┘       └───────────────────────┘
        └────────────────────────────────────────┘
                 ▲ HTTP/JSON                 ▲ HTTP/JSON
         Navigateur (administrateur)   Téléphone (client)
```

| Nœud | Rôle | Dépend de |
|---|---|---|
| Base de données | persistance (MySQL) | – |
| Serveur REST (Tomcat) | CRUD, statistiques, tableau de bord, application mobile | MySQL (JDBC) |
| Nœud SOAP | contrat WSDL, enregistrement / validation de transactions | MySQL (JDBC) |
| **Agent de canal** | simule un distributeur (ATM), un TPE (POS), un site marchand (ONLINE) ou un portefeuille mobile (MOBILE) et **déclare ses transactions** au serveur | **uniquement du contrat SOAP** (WSDL) |

Les agents n'ont ni base de données, ni code du serveur : ils sont **interopérables** (on pourrait les écrire en C# ou
Python à partir du WSDL) et **faiblement couplés**. Le serveur attribue lui-même les identifiants des transactions
(nouveau) : plusieurs agents peuvent écrire en même temps sans se heurter (en cas de collision, la clé primaire refuse le
doublon et la couche métier réessaie).

### Mise en place

```bash
# Sur chaque machine qui exécute du code Java : récupérer le projet puis
mvn clean package dependency:copy-dependencies -DoutputDirectory=target/lib

# Machine A : MySQL (compte à droits minimaux : database/create-app-user.sql.example ; port 3306 limité à B et C)
# Machine B : db.properties → machine A ; WAR dans Tomcat avec un connecteur HTTPS (docs/SECURITE-ET-HTTPS.md § 4.2)
# Machine C : db.properties → machine A ;
export PAYINSIGHT_TLS_KEYSTORE=certs/server.p12 PAYINSIGHT_TLS_PASSWORD='…'
scripts/soap-server.sh                      # affiche l'adresse https du WSDL
# Machines D, E… (agents) : identifiants d'un compte AGENT dans l'environnement, certificat dans un truststore
export PAYINSIGHT_AGENT_USER=agent PAYINSIGHT_AGENT_PASSWORD='…'
scripts/agent.sh --wsdl https://<IP-machine-C>:8086/PayInsight/PaymentService?wsdl --channel POS --count 100 --delay 500 \
                 --truststore certs/truststore.p12 --truststore-password '…'
```

Tout peut aussi tourner sur **une seule machine** (plusieurs terminaux, `localhost`) pour essayer, mais seul un test sur **au moins deux machines**
prouve la répartition : voir `docs/PROTOCOLE-TESTS-REPARTIS.md`.
Options de l'agent : `--channel ATM|POS|ONLINE|MOBILE|ALL`, `--count N` (0 = sans fin), `--delay ms`, `--name`, `--seed`,
`--user/--password` (préférer les variables d'environnement : un mot de passe en argument est visible dans la liste des processus),
`--truststore/--truststore-password`. Cochez **Live (5 s)** dans le tableau de bord pour voir les transactions arriver.

## Sécurité

Voir **`docs/SECURITE-ET-HTTPS.md`** : rôles (ADMIN, CUSTOMER, AGENT), mots de passe hachés (PBKDF2), jetons signés qui expirent, cloisonnement des clients,
statut d'un paiement décidé **par le serveur** (jamais par l'application), limitation des tentatives, HTTPS (Tomcat, nœud SOAP, MySQL), refus du HTTP
(`require.https`), et la liste honnête des limites restantes (pas de révocation des jetons, pas d'authentification à deux facteurs, pas de journal d'audit…).
Le HTTP simple n'est acceptable que sur la machine locale ou pour la démonstration : mots de passe et paiements y circulent en clair.

## Application mobile

Application pour les **clients** (le tableau de bord est pour l'administrateur). C'est elle qui produit le canal **MOBILE** :
le client choisit un commerçant et un montant ; le **serveur** enregistre un paiement `MOBILE / DIGITAL_WALLET / PURCHASE`.

* **Connexion obligatoire** (nom d'utilisateur + mot de passe créés par l'administrateur). Le jeton signé identifie le client : l'application n'envoie
  jamais d'identifiant client et ne peut donc voir ni modifier les données d'un autre client.
* **Le client ne choisit pas le résultat du paiement** : l'application n'envoie que `merchantId` et `amount` ; le statut vient du fournisseur de paiement (simulé côté serveur).
* Écrans : **Accueil** (total approuvé, dernières transactions), **Payer** (reçu avec la référence attribuée par le serveur), **Historique** (filtres, détail avec motif), **Profil** (état de l'appareil, test de connexion, déconnexion).
* Application web progressive (PWA) conçue pour téléphone. **Hors ligne :** le dernier historique est affiché avec un bandeau ; le paiement exige la connexion ; à la déconnexion, toutes les données du téléphone sont effacées.
* **Avertissement de sécurité :** en HTTP sur une adresse autre que `localhost`, l'écran de connexion affiche un avertissement (mot de passe lisible sur le réseau).
* **Installation sur téléphone** (nécessite un contexte sécurisé : HTTPS reconnu par le téléphone, ou `localhost`). Le plus simple pour la démonstration :
  `adb reverse tcp:8080 tcp:8080` puis ouvrir `http://localhost:8080/PayInsight/mobile/` sur le téléphone ; autres options (autorité locale mkcert, tunnel HTTPS)
  et explications dans `docs/SECURITE-ET-HTTPS.md` § 5. La page **Profil › Cet appareil** indique ce qui est réellement disponible.

Une version Android native (Kotlin) consommerait exactement la même API REST.

## Règles métier (une seule implémentation : `TransactionRules`)

* Formats identiques au XSD : identifiant `TX…`, énumérations, montant > 0 avec 2 décimales maximum, devise TND, date valide.
* Le client, le commerçant, le terminal et le code d'erreur référencés doivent exister.
* **ATM / POS** : terminal obligatoire, actif, appartenant au commerçant, de type égal au canal. **ONLINE / MOBILE** : pas de terminal.
* **ATM** ⇒ retrait (`WITHDRAWAL`) par carte ; un retrait n'existe que sur ATM ; **POS** ⇒ achat, pas de virement bancaire ; `TRANSFER` ⇔ `BANK_TRANSFER`, uniquement en ONLINE/MOBILE.
* Une transaction `declined` a un code d'erreur défini ; les autres n'en ont pas.

Ces règles s'appliquent au XML (`Main`), au REST et au SOAP. La base MySQL les double par des contraintes
(`FOREIGN KEY`, `CHECK`, `ENUM`) : double protection.

## Tests

```bash
mvn test
```

* `XmlValidationTest`, `TransactionRulesTest`, `TransactionGeneratorTest` (6 000 transactions simulées, toutes conformes aux règles) : sans base de données.
* `PaymentBusinessServiceDbTest` : cycle CRUD complet, doublons, références, statistiques (dont l'attribution automatique d'ID) – **ignoré automatiquement si MySQL n'est pas joignable**.
* `SecurityTest` (hachage, jetons falsifiés/expirés, verrouillage après échecs, politique HTTPS), `SoapAuthenticatorTest` (identifiants SOAP, rôles, décision du serveur sur les paiements), `TlsSupportTest` (**vraie poignée de main TLS** sur une connexion locale : certificat accepté, certificat inconnu refusé, HTTP simple sans données).
* Tests d'API : collection Postman (dossier « 0. Authentication and authorization » : 401, 403, 429…) ; tests SOAP : SoapUI sur le WSDL (Basic Auth).
* **Test de bout en bout sur plusieurs machines** : `scripts/smoke-test.sh` (depuis une machine **autre** que le serveur) et scénarios manuels de pannes dans `docs/PROTOCOLE-TESTS-REPARTIS.md`.
  Les tests JUnit seuls ne prouvent pas que des ordinateurs différents communiquent.

## Correspondance services web ↔ applications réparties (B6)

| Concept | Où dans PayInsight |
|---|---|
| Service / contrat | `IPaymentService` → WSDL `PaymentService?wsdl` |
| Proxy (souche) | `service.getPort(...)` dans `SoapClientDemo` (ou classes générées par `wsimport`) |
| Skeleton (squelette) | `PaymentService` + runtime JAX-WS qui décode la requête SOAP et appelle la méthode |
| Ressource REST | `/api/transactions/{id}`, `/api/customers/{id}`… |
| Nœud distant (application répartie) | `ChannelAgent` : appelle le service par proxy depuis une autre machine, sans connaître le serveur |
| Interopérabilité | XML/JSON sur HTTP : tableau de bord, application mobile, agents Java, Postman et SoapUI consomment les mêmes services |
| Par rapport à RMI / CORBA | Pas de dépendance à Java ni à un ORB : le contrat est du texte (WSDL/XSD, URI + JSON) et passe les pare-feu HTTP |

## Changements par rapport à la version précédente

* Packages réorganisés : `model` / `dao` / `business` / `service.soap` / `service.rest` / `xml`. `PayInsightServer` est maintenant dans `service.soap`.
* Migration complète vers les packages **`jakarta.*`** (SOAP, JAXB) et Java 17.
* REST : `/approved`, `/above` et `/count` sont remplacés par des paramètres de requête (`?status=approved`, `?minAmount=…`) et `/stats/channels`.
* **Sécurité (nouvelle version) :** connexion obligatoire (REST et SOAP), rôles, jetons signés, mots de passe hachés, HTTPS, application mobile limitée aux données du client, statut des paiements décidé par le serveur, protocole de test sur plusieurs machines. Les anciennes routes REST sans jeton n'existent plus.
* Ajout : agents de canal (application répartie), application mobile, attribution des ID par le serveur, 4 opérations SOAP de référence, serveur SOAP joignable depuis le réseau, mode « Live » du tableau de bord.
* Montants en `BigDecimal` / `DECIMAL(12,2)`. Mot de passe retiré du code. Schéma MySQL recréé (script fourni).

## Livrables restant à produire par l'équipe

Rapport PDF (schéma d'architecture, choix technologiques, captures des tests), vidéo explicative,
fiches de feedback aux autres équipes, dépôt GitHub avec ce README.

> **Sécurité :** si l'ancien mot de passe MySQL a déjà été publié (GitHub, captures, rapport), changez-le.
