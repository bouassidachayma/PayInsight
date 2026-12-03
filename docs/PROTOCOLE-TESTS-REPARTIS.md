# Protocole de tests de l'application répartie

Les tests JUnit vérifient la logique **sur une seule machine**. Ils ne prouvent pas que des ordinateurs différents
communiquent. Ce protocole le prouve, avec un test automatique (`DistributedSmokeTest`) à lancer **depuis une autre machine**
et des scénarios manuels, dont des pannes volontaires. À exécuter avant la vidéo et à joindre au rapport (captures).

## Matériel

| Rôle | Exemple |
|---|---|
| **Machine S** (serveur) : MySQL, Tomcat (REST + tableau de bord + appli mobile), nœud SOAP | PC principal |
| **Machine C** (client/agent) : agents et test automatique | second PC, portable ou machine virtuelle en **réseau pont** (pas NAT) |
| **Téléphone** | Android/iOS sur le même Wi-Fi |

Si une seule machine est disponible, le test fonctionne mais le résultat l'indique (« THIS machine ») : il ne compte alors pas comme preuve de répartition.

## Étape 0 – Préparation (machine S)

1. `mysql -u root -p < database/payinsight.sql`, puis `db.properties` (voir `db.properties.example`).
2. `scripts/make-certificate.sh <IP-de-S>` ; Tomcat en HTTPS (voir `docs/SECURITE-ET-HTTPS.md` § 4).
3. `scripts/account-tool.sh demo` : **noter** les mots de passe de `admin`, `agent` et `c001`.
4. `mvn clean package dependency:copy-dependencies -DoutputDirectory=target/lib`, déployer le WAR, démarrer le nœud SOAP en HTTPS.
5. Pare-feu de S : autoriser 8443 et 8086 depuis le réseau local ; ne **pas** ouvrir 3306.
6. Copier sur C : le projet compilé (ou le dossier `target/`) et `certs/truststore.p12` (jamais `server.p12`).

## Étape 1 – Contrôles réseau (machine C)

| Commande | Résultat attendu |
|---|---|
| `ping <IP-de-S>` | réponses |
| `curl --cacert certs/server.crt https://<IP-de-S>:8443/PayInsight/api/error-codes` | **401** (l'API existe et refuse sans jeton) |
| `curl --cacert certs/server.crt "https://<IP-de-S>:8086/PayInsight/PaymentService?wsdl"` | le WSDL (XML) |
| `curl http://<IP-de-S>:8080/PayInsight/api/error-codes` (si `require.https=true`) | **403** « HTTPS is required » |
| `curl https://<IP-de-S>:8443/…` **sans** `--cacert` | erreur de certificat (le client refuse un certificat inconnu) |

En cas d'échec : mauvaise adresse, pare-feu de S, serveur lié à `localhost`, MySQL non démarré, certificat qui ne contient pas l'adresse utilisée.

## Étape 2 – Test automatique (machine C)

```bash
export PAYINSIGHT_ADMIN_USER=admin       PAYINSIGHT_ADMIN_PASSWORD='…'
export PAYINSIGHT_AGENT_USER=agent       PAYINSIGHT_AGENT_PASSWORD='…'
export PAYINSIGHT_CUSTOMER_USER=c001     PAYINSIGHT_CUSTOMER_PASSWORD='…'

scripts/smoke-test.sh --rest https://<IP-de-S>:8443/PayInsight/api \
                      --wsdl https://<IP-de-S>:8086/PayInsight/PaymentService?wsdl \
                      --truststore certs/truststore.p12 --truststore-password '…' \
                      --threads 8 --per-thread 5
```

Il vérifie, avec **PASS/FAIL** pour chaque point (code de sortie 0 si tout réussit) :

0. **Topologie** : affiche les machines ; avertit si un nœud tourne sur la machine du test ; signale HTTP non chiffré.
1. **REST** : sans jeton → 401 ; mauvais identifiants → 401 ; jeton falsifié → 401 ; connexion administrateur ; lecture des statistiques.
2. **SOAP** : sans identifiants / mauvais identifiants → faute `UNAUTHORIZED` ; compte client → `FORBIDDEN` ; compte agent accepté ; **SOAP et REST voient la même base**.
3. **Fautes SOAP** : transaction invalide → `VALIDATION_FAILED` ; inconnue → `NOT_FOUND`.
4. **Concurrence** : 8 agents × 5 transactions **en même temps** par le réseau, aucun échec, **identifiants tous distincts**, compteur SOAP augmenté exactement du bon nombre ; débit mesuré.
5. **Cohérence entre protocoles** : chaque transaction écrite par SOAP est relue par REST avec le même contenu.
6. **Client mobile** : connexion, paiement `MOBILE`, historique limité à **ses** transactions, impossibilité de choisir le statut, 403 sur `/transactions`, `/stats/channels`, `/customers`, `POST /transactions` ; l'administrateur n'a pas accès aux routes client.
7. **Nettoyage** : toutes les transactions de test sont supprimées.

> Lancer le test quand personne d'autre n'écrit (sinon la comparaison exacte des compteurs peut signaler un faux échec : le détail est affiché).
> Les quelques échecs de connexion volontaires du test portent sur un compte inexistant (`nobody-smoke-test`) : les vrais comptes ne sont jamais verrouillés par le test.

## Étape 3 – Agents sur plusieurs machines (démonstration visible)

1. Sur S, ouvrir le tableau de bord en HTTPS, se connecter, cocher **Live (5 s)**.
2. Sur C (et sur une 3ᵉ machine si possible), lancer en parallèle :
   ```bash
   scripts/agent.sh --wsdl https://<IP-de-S>:8086/PayInsight/PaymentService?wsdl --channel POS --count 40 --delay 400 --name pos-1 --truststore certs/truststore.p12 --truststore-password '…'
   scripts/agent.sh --wsdl … --channel ATM --count 40 --delay 400 --name atm-1 --truststore … --truststore-password '…'
   ```
   (les identifiants de l'agent sont lus dans `PAYINSIGHT_AGENT_USER` / `PAYINSIGHT_AGENT_PASSWORD`).
3. **Attendu :** le journal des agents affiche `TX0xx approved/declined…` ; le tableau de bord de S voit les transactions arriver, les compteurs par canal augmentent ; aucun identifiant en double.
4. Preuve à garder : capture des deux fenêtres d'agents + du tableau de bord (avec les noms de machines visibles).

## Étape 4 – Application mobile sur le téléphone

1. Ouvrir l'application (voir `docs/SECURITE-ET-HTTPS.md` § 5 : option A, B ou C).
2. Page **Profil › Cet appareil** : noter ce qui est affiché (connexion sécurisée / installation / hors ligne).
3. Se connecter avec `c001`, faire un paiement de 12,50 : reçu avec une référence `TX…` attribuée par le serveur.
4. Tableau de bord : la transaction apparaît, canal **MOBILE**, client **C001**.
5. Paiement de 900 : refusé par le serveur (code 51) ; vérifier qu'aucun champ de l'application ne permet de choisir le résultat.
6. Couper le Wi-Fi du téléphone : la bannière « Offline » apparaît, l'historique enregistré reste lisible, le paiement est désactivé.
7. Se déconnecter puis vérifier (outils de développement du navigateur, ou page Profil après reconnexion) qu'aucune donnée n'est restée.

## Étape 5 – Pannes et attaques volontaires

| Action | Résultat attendu |
|---|---|
| Arrêter le nœud SOAP pendant qu'un agent tourne | l'agent affiche « network problem » puis **s'arrête après 5 échecs** ; redémarré, un nouvel agent reprend sans perte |
| Mauvais mot de passe d'agent | « the server refused the credentials » et arrêt immédiat (pas de boucle) |
| Agent sans `--truststore` sur un serveur HTTPS auto-signé | échec de la poignée de main TLS : rien n'est envoyé |
| Arrêter MySQL | REST : **500** `INTERNAL_ERROR` sans détail technique ; SOAP : faute `INTERNAL_ERROR` ; le détail est dans les journaux du serveur |
| 6 mauvais mots de passe pour `c001` en 15 min | les 5 premiers : 401 ; le 6ᵉ : **429** `TOO_MANY_ATTEMPTS` ; même le bon mot de passe est refusé jusqu'à la fin de la fenêtre |
| Modifier un caractère du jeton | 401 |
| Attendre l'expiration de la session (ou redémarrer le serveur sans `token.secret`) | 401 puis retour automatique à l'écran de connexion |
| Débrancher le câble / couper le Wi-Fi de C | délai puis « network problem » ; aucune transaction partielle (une transaction est enregistrée ou refusée entièrement) |

## Étape 6 – Preuve du chiffrement (pour le rapport)

Sur la machine C, capturer le trafic (Wireshark, filtre `ip.addr == <IP-de-S>`), puis exécuter la même requête de connexion :

1. en **HTTP** (port 8080, `require.https=false`) : le mot de passe et le jeton sont lisibles dans la capture (« Follow TCP stream ») ;
2. en **HTTPS** (port 8443) : seuls des enregistrements TLS illisibles apparaissent.

Conserver les deux captures : elle montrent concrètement pourquoi HTTPS est obligatoire.

## Tableau de résultats (à remplir)

| # | Test | Résultat | Preuve (capture / extrait de journal) |
|---|---|---|---|
| 1 | Contrôles réseau | ☐ | |
| 2 | Test automatique : tout PASS | ☐ | sortie complète |
| 3 | Agents multi-machines + Live | ☐ | |
| 4 | Application mobile (téléphone) | ☐ | |
| 5 | Pannes volontaires (8 lignes) | ☐ | |
| 6 | Capture HTTP vs HTTPS | ☐ | |
