# Publier une release

Chaque push sur la branche **`release`** lance le workflow GitHub Actions
[`release.yml`](../.github/workflows/release.yml). Il :

1. lance les tests unitaires ;
2. compile l'APK ;
3. crée une release GitHub, avec l'APK en pièce jointe et des notes générées à
   partir des commits.

Chaque release reçoit le tag `v<versionName>-build<n>`, où `n` est le numéro
d'exécution du workflow : deux pushes ne donnent jamais le même tag. Le
workflow se lance aussi à la main, depuis l'onglet *Actions* (*Run workflow*).

Pour publier :

```bash
git push origin main:release
```

## Déroulement du workflow

Le workflow tourne sur une machine Ubuntu fournie par GitHub, avec Java 25
(la version que demande Gradle pour ce projet) et un cache Gradle pour
accélérer les exécutions suivantes.

| Étape | Ce qu'elle fait |
|---|---|
| **Identifiants de la battle en ligne** | écrit `battle.clientId` et `battle.clientSecret` dans un `local.properties` créé pour l'occasion, à partir des secrets du dépôt. Sans ces secrets, un avertissement s'affiche et l'APK est compilé sans la battle en ligne |
| **Tests unitaires** | `./gradlew :app:testDebugUnitTest`. Un test qui échoue arrête le workflow : aucune release n'est publiée |
| **Compilation de l'APK** | avec un keystore dans les secrets, APK **release** signé avec la clé du projet ; sinon, APK **debug** signé avec une clé jetable |
| **Publication** | crée le tag, la release et ses notes, puis y joint l'APK sous le nom `KanaQuiz-<tag>.apk` |

Deux workflows ne tournent jamais en même temps : un second push sur `release`
attend la fin du premier.

Le suivi d'une exécution se fait dans l'onglet *Actions* du dépôt ; les
avertissements (secrets manquants) apparaissent dans le résumé de l'exécution.

## Rendre l'APK jouable en ligne

Pour que l'APK téléchargé depuis les releases donne accès à la battle en
ligne, sans aucune configuration de la part de l'utilisateur, il suffit de
déclarer `BATTLE_CLIENT_ID` et `BATTLE_CLIENT_SECRET` dans les secrets du dépôt
(voir ci-dessous), avec les valeurs de son `local.properties`. Rien n'est à
modifier dans le code, et les identifiants ne sont jamais écrits dans le dépôt.

## Secrets à configurer

Les secrets se déclarent dans *Settings › Secrets and variables › Actions* du
dépôt. Aucun n'est obligatoire : le workflow fonctionne sans, avec les limites
indiquées.

| Secret | Contenu | Sans lui |
|---|---|---|
| `KANAQUIZ_KEYSTORE_BASE64` | le keystore de signature, encodé en base64 | APK debug signé avec une clé jetable : il faut désinstaller l'application avant d'installer la release suivante |
| `KANAQUIZ_KEYSTORE_PASSWORD` | mot de passe du keystore | |
| `KANAQUIZ_KEY_ALIAS` | alias de la clé | |
| `KANAQUIZ_KEY_PASSWORD` | mot de passe de la clé | |
| `BATTLE_CLIENT_ID` | identifiant du serveur de battle | la battle en ligne est indisponible dans l'APK |
| `BATTLE_CLIENT_SECRET` | secret du serveur de battle | |

### Créer le keystore

À faire une seule fois. Il faut garder le keystore et ses mots de passe en
lieu sûr : une clé perdue empêche de publier des mises à jour installables
par-dessus les précédentes.

```bash
keytool -genkeypair -keystore kanaquiz-release.jks -alias kanaquiz \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 kanaquiz-release.jks   # valeur de KANAQUIZ_KEYSTORE_BASE64
```

Le fichier `.jks` ne doit jamais être commité.

> [!WARNING]
> Si `BATTLE_CLIENT_ID` et `BATTLE_CLIENT_SECRET` sont renseignés, ils sont
> copiés dans l'APK (`BuildConfig`). Une release étant publique, n'importe qui
> peut les en extraire en décompilant l'APK.

[← Retour au README](../README.md)
