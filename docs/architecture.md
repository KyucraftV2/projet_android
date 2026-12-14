# Architecture

```
KanaQuizApplication                        AppContainer : dépendances partagées
data/
  dto/          KanjiDto, KanaDto          collés au JSON (@SerialName)
  model/        JapaneseCharacter          sealed interface
                Kana, Kanji, CharacterSet  modèle métier
  JapaneseDataParser                       parsing pur, sans Android
  RomajiConverter                          transcription kana → romaji
  JapaneseDataRepository                   lecture de res/raw, cache
  results/      KanaQuizDatabase           Room : base des résultats
                QuizResultEntity, Dao      table plate + convertisseurs
                QuizResultRepository       QuizResultSource ↔ modèle
quiz/                                      domaine pur, testable en JVM
  QuizQuestionType, QuizSettings           ce qu'on demande et comment
  Quiz, QuizGenerator                      tirage des questions
  QuizSession                              progression dans un quiz
  BattleSession                            deux QuizSession sur le même quiz
remote/                                    battle en ligne, domaine pur sauf le transport
  BattleMessage, ProtocolCodec             les 9 messages et leur format JSON
  HostBattle, ClientBattle                 machines d'état : messages reçus → messages à envoyer
  RemoteBattle                             phases, vue commune, Transition
  RemoteQuiz, PlayerId                     questions du quiz → protocole, identifiants
  BattleTransport                          interface du serveur
  SocketIoBattleTransport                  son implémentation Socket.IO
  QuizResult                               résultat enregistrable
  UserGrade, UserGradeCalculator           grade et courbe
tts/
  JapaneseSpeaker                          API Text-to-Speech
  SpeechRateAlternator                     alternance normal / lent
ui/
  theme/        Color, Theme, Type         palette, formes, typographie
  KanaQuizApp, Destinations                graphe de navigation type-safe
  HomeScreen                               accueil et grade
  CharacterScreen / ViewModel              apprentissage
  QuizSetupScreen / ViewModel              réglages d'un quiz
  QuizScreen / QuizViewModel               déroulement d'un quiz
  BattleScreen / BattleViewModel           deux joueurs, un téléphone
  RemoteLobbyScreen / ViewModel            rooms ouvertes, création
  RemoteBattleScreen / ViewModel           partie en ligne
  ProgressScreen / ViewModel               grade et graphique
  AboutDialog                              crédits
```

Quelques partis pris :

- **Le domaine du quiz ne dépend ni d'Android ni de Room.** Le paquet `quiz`
  n'utilise que du Kotlin : tirage, correction et calcul du grade se testent
  donc intégralement en JVM, avec un `Random` injectable pour que les tirages
  soient reproductibles.
- **Le parsing ne dépend pas d'Android.** `JapaneseDataParser` ne reçoit qu'une
  `String` ; seul `JapaneseDataRepository` touche au `Context`. C'est ce qui
  permet de tester le décodage des 2 136 kanji sans émulateur.
- **Les sources sont des interfaces** (`JapaneseDataSource`,
  `QuizResultSource`) : les ViewModels se testent sur de faux dépôts en
  mémoire.
- **Les composables ne reçoivent aucun `ViewModel`**, seulement des données et
  des lambdas : les `@Preview` fonctionnent et les écrans n'ont pas de logique.
- **Les réglages d'un quiz voyagent dans la route de navigation**, étalés en
  champs simples que Navigation Compose sérialise sans type sur mesure. Ils
  survivent ainsi à la mort du processus, ce qu'un état partagé entre écrans ne
  permettrait pas.
- **Une battle réutilise le quiz au lieu de le dupliquer.** `BattleSession` est
  faite de deux `QuizSession`, une par joueur : correction, double appui ignoré
  et fin de série sont celles du quiz solo, et l'adversaire n'est jamais
  touché quand un joueur répond. Les réglages passent par le même écran de
  configuration, dont le titre, le bouton et l'option de vocalisation
  s'adaptent.
- **`BattleViewModel` n'a pas de source de résultats** : une battle ne compte
  pas dans le grade, et l'absence de dépendance rend l'impossibilité
  d'enregistrer une battle vérifiable à la lecture du constructeur.
- **Les machines d'état de la battle en ligne ne touchent jamais au réseau.**
  `HostBattle` et `ClientBattle` sont immuables : chaque événement rend une
  `Transition`, c'est-à-dire un nouvel état et les messages à envoyer, dans
  l'ordre. Une partie entière se joue donc en mémoire dans un test, en faisant
  passer chaque message par le vrai codec JSON ; le ViewModel n'est qu'un
  branchement entre le transport et la machine.
- **Tout le format du protocole tient dans `ProtocolCodec`.** Si le protocole
  change un nom de champ ou le format de la date, c'est le seul fichier à
  modifier.
- **Les envois passent par une file à un seul consommateur** : `end_question`
  doit partir avant la question suivante, ce que des envois lancés en parallèle
  ne garantiraient pas.
- **Le transport est une interface** : les ViewModels se testent sur un faux
  serveur en mémoire, le vrai demandant le réseau et un compte. La
  reconnexion automatique de Socket.IO est coupée : un client reconnecté a perdu
  sa room côté serveur, et une partie reprise à moitié serait pire qu'une partie
  signalée comme interrompue.
- **Les identifiants du serveur sont des secrets** : ils viennent de
  `local.properties` (ignoré par git) et sont injectés en `BuildConfig` à la
  compilation, jamais écrits dans le dépôt.
- **Un seul `AppContainer`** porte la source de données et la base : sans lui,
  chaque entrée dans un écran recréerait son dépôt et re-parserait le
  mégaoctet de `kanji_jouyou.json`.
- **Le moteur vocal est créé au-dessus du graphe de navigation** : apprentissage
  et quiz le partagent, au lieu d'ouvrir une connexion au service à chaque
  changement d'écran.
- **La table des résultats est plate** : les réglages du quiz sont étalés en
  colonnes plutôt que sérialisés, pour pouvoir filtrer la progression en SQL.
  Les énumérations y sont stockées **par leur nom et non leur ordinal**, afin
  qu'insérer une valeur au milieu d'une énumération ne réécrive pas le sens des
  résultats déjà enregistrés.
- **Chaque résultat porte sa provenance** (`USER` ou `SAMPLE`) : c'est ce qui
  permet au test de nettoyage de n'effacer que les faux résultats.
- **Le résultat est enregistré à l'instant précis où la dernière question est
  répondue**, une seule fois ; un quiz abandonné n'est pas enregistré, et un
  échec d'écriture est signalé sous le score plutôt que silencieux.
- **Les données sont embarquées dans `res/raw`** plutôt que téléchargées :
  l'application fonctionne hors ligne. Le fichier kanji pèse 1 Mo, il est donc
  lu et parsé sur `Dispatchers.IO` et mis en cache.
- **Les kanji sont triés par grade puis par fréquence**, c'est-à-dire dans
  l'ordre où on les apprend, et non dans l'ordre arbitraire du fichier.
- **La table de romaji n'est pas écrite en dur** : elle est construite à partir
  des 208 couples kana/romaji de `kana_data.json`.
- **Un kanji est prononcé via sa lecture en hiragana**, pas via l'idéogramme
  seul, qui n'a pas de prononciation que le moteur saurait deviner.

[← Retour au README](../README.md)
