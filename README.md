# KanaQuiz — Apprendre le japonais en s'amusant

KanaQuiz est une application Android pour apprendre les caractères japonais :
**hiragana**, **katakana** et **kanji**.

On parcourt les caractères un par un et on les écoute prononcer, puis on se
teste avec des **quiz** qui font évoluer un **grade** mesurant sa progression.
On peut aussi s'affronter à deux en **battle** : le même quiz, en même temps,
et le meilleur score gagne, autour d'un même téléphone ou en ligne sur deux
appareils.

**Auteurs** : Killian Reiner, Arthur Blamart, Victor Rouet

## Lancer le projet

### Installation de l'APK

Pour l'installer sur un smartphone standard, télécharger l'APK depuis les
[releases GitHub](https://github.com/KyucraftV2/projet_android/releases) et
l'ouvrir sur le téléphone (autoriser l'installation d'applications inconnues
si Android le demande).

Ces APK sont produits automatiquement : à chaque push sur la branche
`release`, un workflow GitHub Actions lance les tests, compile l'APK et le
publie dans une nouvelle release (voir [Publier une release](docs/release.md)).

### Build du projet

```bash
./gradlew :app:installDebug             # compile et installe sur l'appareil connecté
./gradlew :app:testDebugUnitTest        # 318 tests unitaires (4 réseau ignorés), sans émulateur
./gradlew :app:connectedDebugAndroidTest # 10 tests instrumentés, émulateur requis
```

Pour la **battle en ligne**, les identifiants du serveur de battle vont
dans `local.properties`, que git ignore (voir [Battle en ligne](docs/battle-en-ligne.md)) :

```properties
battle.clientId=<votre clientID>
battle.clientSecret=<votre clientSecret>
```

Sans eux, l'application compile et fonctionne ; seul le lobby de la battle en
ligne affiche ce qu'il manque.

Pour la vocalisation, les **données vocales japonaises** doivent être
installées sur l'appareil (Paramètres › Synthèse vocale). Si elles manquent,
l'application le signale explicitement au lieu de rester muette, et l'option
de vocalisation des quiz est désactivée avec la raison affichée.

## Ce que fait l'application

| Écran | Contenu |
|---|---|
| **Accueil** | le grade de l'utilisateur et son avancement vers le suivant, cliquable ; accès au quiz, aux deux battles et à l'apprentissage ; crédits |
| **Apprendre les caractères** | onglets Hiragana / Katakana / Kanji, le caractère en grand, ses informations, la vocalisation |
| **Lancer un quiz** | choix du jeu de caractères, du sens de la question, de la difficulté, de l'aide et de la vocalisation |
| **Quiz** | la bande des résultats, la question, quatre réponses, puis le bilan corrigé |
| **Lancer une battle** | les mêmes réglages qu'un quiz, sans la vocalisation |
| **Battle** | l'écran coupé en deux, un quiz orienté vers chaque joueur, puis l'issue du duel |
| **Battle en ligne** | pseudo, rooms ouvertes à rejoindre, création d'une room (sens des questions, difficulté) |
| **Partie en ligne** | attente de l'adversaire, « prêt », lancement, questions avec les deux scores, puis l'issue |
| **Ma progression** | le grade, la courbe de son évolution et les compteurs d'assiduité |

Le détail de chaque mode (apprentissage, quiz, battle) est dans
[docs/fonctionnalites.md](docs/fonctionnalites.md).

## Documentation

| Document | Contenu |
|---|---|
| [Fonctionnalités](docs/fonctionnalites.md) | apprentissage, quiz et battle sur un téléphone, en détail |
| [Battle en ligne](docs/battle-en-ligne.md) | serveur Socket.IO, protocole, déroulement d'une partie |
| [Le grade de l'apprenant](docs/grade.md) | formule du grade et courbe de progression |
| [Apparence](docs/apparence.md) | palette, thème clair et sombre, icône |
| [Architecture](docs/architecture.md) | organisation du code et partis pris techniques |
| [Tests](docs/tests.md) | tests unitaires et instrumentés, test sur le vrai serveur |
| [Choix de conception](docs/choix-de-conception.md) | décisions de comportement et corrections des jeux de données |
| [Publier une release](docs/release.md) | workflow GitHub Actions qui compile l'APK et le publie dans les releases |
| [Utilisation de l'IA](docs/utilisation-ia.md) | ce qui a été produit avec une IA, et ce qui a été fait par nous |

## Utilisation de l'IA

Nous avons utilisé **Claude Code** pour accélérer l'écriture des parties
redondantes du code et pour la refonte graphique, réalisée à partir d'une
direction artistique que nous avons donnée. La structure globale de
l'application reste une décision humaine. Le détail est dans [docs/utilisation-ia.md](docs/utilisation-ia.md).

## Crédits

Les données des kanji proviennent du projet **kanji-data** de David Gouveia,
sous licence MIT : <https://github.com/davidluzgouveia/kanji-data>

Ce jeu de données compile lui-même :

- **KANJIDIC** — Electronic Dictionary Research and Development Group :
  <http://www.edrdg.org/wiki/index.php/KANJIDIC_Project>
- les ressources **JLPT** de Jonathan Waller : <http://www.tanos.co.uk/jlpt/>
- le contenu **WaniKani** : <https://docs.api.wanikani.com/>

Ces crédits sont également accessibles dans l'application, via « À propos ».
