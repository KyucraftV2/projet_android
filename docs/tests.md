# Tests

> [!IMPORTANT]
> **Les tests unitaires ont été réalisés par l'IA.** Voir
> [Utilisation de l'IA](utilisation-ia.md).

## 318 tests unitaires — `./gradlew :app:testDebugUnitTest`

| Classe | Couvre |
|---|---|
| `JapaneseDataParserTest` | décodage intégral des 2 136 kanji et des 208 kana, champs `null`, tri, marqueurs du KANJIDIC |
| `RomajiConverterTest` | yōon, sokuon, chōonpu, katakana, et transcription de **toutes** les lectures jōyō |
| `QuizGeneratorTest` | forme des quiz, justesse des réponses, distracteurs jamais justes, respect du grade, reproductibilité, aides, vocalisation qui ne trahit pas la réponse |
| `QuizSessionTest` | suivi des réponses, score, double appui, quiz vide |
| `QuizSettingsTest` | cohérence des réglages et réparation du type de question |
| `UserGradeCalculatorTest` | formule du grade, seuil du hasard, pénalité d'aide, fenêtre glissante, rattrapage, croissance de la courbe |
| `CharacterViewModelTest` | navigation bornée, changement de mode, position mémorisée, erreur de chargement |
| `QuizSetupViewModelTest` | grades disponibles, taille des viviers, cohérence des choix |
| `QuizViewModelTest` | déroulement d'un quiz, enregistrement unique du résultat, quiz abandonné, échec d'écriture |
| `BattleSessionTest` | mêmes questions pour les deux joueurs, joueurs indépendants, vainqueur et égalité, issue inconnue avant la fin des deux séries, réponses invalides ignorées |
| `BattleViewModelTest` | tirage, avancement indépendant, vainqueur, égalité, revanche, réponse avant le tirage, échec de chargement |
| `ProtocolCodecTest` | lit les exemples exacts de `regleProtocole.md`, écrit des messages équivalents, tolère les champs inconnus, refuse JSON invalide, enveloppe incomplète, mauvaise version, `kind` inconnu |
| `HostBattleTest`, `ClientBattleTest` | accueil du client, première réponse seule comptée, clôture à deux réponses, scores, gagnant et égalité, messages d'un tiers ou de soi ignorés, départs |
| `BattleDuelTest` | un host contre un client à travers le vrai codec : ordre des messages, scores identiques des deux côtés, abandons |
| `SocketIoBattleTransportTest` | lecture du login, des rooms, des accusés et des messages du serveur ; refus de démarrer sans identifiants |
| `RemoteQuizTest` | conversion des questions en protocole, refus des kana et des lectures, identifiants de joueur |
| `RemoteBattleViewModelTest` | host et client complets sur un faux serveur, y compris quand il renvoie chaque message à son émetteur ; départs, coupure, envoi refusé |
| `RemoteLobbyViewModelTest` | rooms triées, room pleine non proposée, nom de room déjà pris, pseudo, une seule connexion à la fois |
| `LiveServerTest` | **vrai serveur** : connexion, rooms, message de bout en bout, room pleine non listée (voir ci-dessous) |
| `ProgressViewModelTest` | grade et courbe depuis l'historique, record conservé après une rechute, mise à jour sans rafraîchissement |

`LiveServerTest` ne se lance que si les identifiants sont dans
`local.properties` **et** que la variable `KANAQUIZ_LIVE=1` est positionnée, pour
qu'un `gradle test` ordinaire ne dépende jamais du réseau ni d'un compte :
`KANAQUIZ_LIVE=1 ./gradlew :app:testDebugUnitTest --tests '*LiveServerTest'`.
Ses 4 tests sont donc *ignorés* par défaut.

`app/build.gradle.kts` ajoute `src/main/res/raw` au classpath des tests : les
tests valident exactement les fichiers embarqués dans l'APK, sans dupliquer le
mégaoctet de `kanji_jouyou.json`.

## 10 tests instrumentés — `./gradlew :app:connectedDebugAndroidTest`

| Classe | Couvre |
|---|---|
| `QuizResultDaoTest` | base **en mémoire** : aller-retour des réglages, ordre chronologique, nettoyage qui épargne les vrais quiz |
| `SampleResultsTest` | remplit la **vraie** base de résultats factices, vérifie le grade calculé et l'affichage du graphique |
| `SampleResultsCleanupTest` | supprime les résultats factices **sans toucher** à ceux de l'utilisateur |

La vérification du grade ne se contente pas de rejouer la fonction testée, ce
qui ne prouverait rien : la valeur attendue est **recalculée dans le test**,
constantes réécrites en dur, puis comparée à une valeur de référence figée
(`4,1272777814`) pour qu'un changement de formule se voie. Un second contrôle,
exact celui-là, vérifie que dix sans-faute de grade 4 donnent **exactement
4,00**, quels que soient les poids d'ancienneté.

Les tests instrumentés sont **rejouables** : chacun s'assure que l'historique
factice est présent sans le dupliquer, JUnit ne garantissant pas l'ordre des
méthodes.

[← Retour au README](../README.md)
