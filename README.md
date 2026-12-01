# KanaQuiz — TP 1, TP 2 et TP 3

Application Android d'apprentissage des caractères japonais : **hiragana**,
**katakana** et **kanji**. On parcourt les caractères un par un, on les écoute,
puis on se teste avec des **quiz** dont les résultats alimentent un **grade**
qui mesure la progression de l'apprenant, ou à deux en **battle** : autour du
même téléphone, ou en ligne contre un joueur sur un autre appareil.

- **Auteurs** : kreiner, ablamart, vrouet (ENSSAT)
- **`applicationId`** : `fr.enssat.kanaquiz.kreiner_ablamart_vrouet`
- **Sujets** : [`TP1.md`](TP1.md) (apprentissage), [`TP2.md`](TP2.md) (quiz et
  statistiques) et [`TP3.md`](TP3.md) (mode battle)

## Lancer le projet

```bash
./gradlew :app:installDebug             # compile et installe sur l'appareil connecté
./gradlew :app:testDebugUnitTest        # 318 tests unitaires (4 réseau ignorés), sans émulateur
./gradlew :app:connectedDebugAndroidTest # 10 tests instrumentés, émulateur requis
```

Pour la **battle en ligne**, les identifiants du serveur de l'enseignant vont
dans `local.properties`, que git ignore (voir [Battle en ligne](#battle-en-ligne-tp-3)) :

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

### Apprentissage (TP 1)

| Onglet | Informations affichées |
|---|---|
| **Hiragana** / **Katakana** | le kana en 120 sp, son romaji, sa famille et sa ligne dans le tableau des kana |
| **Kanji** | l'idéogramme, sa traduction anglaise, ses lectures **ON** et **KUN** en hiragana *avec leur romaji*, son grade, son nombre de traits, son niveau JLPT et son rang de fréquence |

Les boutons **‹ Précédent** et **Suivant ›** parcourent la liste et se
désactivent aux extrémités. Le bouton **Écouter la prononciation** vocalise le
caractère, en **alternant vitesse normale et vitesse réduite** à chaque écoute
successive, comme Google Traduction.

### Quiz (TP 2)

Un quiz est une série de **dix questions** à **quatre réponses**, tirées au
hasard et indépendamment les unes des autres.

| Jeu de caractères | Sens de la question |
|---|---|
| Hiragana, Katakana | caractère → romaji, romaji → caractère |
| Kanji | kanji → signification, signification → kanji, kanji → prononciation, prononciation → kanji |

Deux options s'ajoutent aux réglages :

- **l'aide** affiche l'autre information connue du caractère — la signification
  quand on demande la prononciation et inversement, la place dans le tableau
  des kana pour un syllabaire ;
- **la vocalisation** prononce l'énoncé dès son affichage, avec un bouton pour
  réécouter plus lentement. Elle se tait quand l'énoncé *est* la réponse
  attendue, et quand la question porte justement sur la prononciation.

La difficulté d'un quiz de kanji est son **grade**, et les grades proposés sont
lus dans le jeu de données plutôt qu'écrits en dur (voir
[Écarts au sujet](#écarts-au-sujet)).

**Aucun distracteur n'est une seconde bonne réponse.** Le générateur écarte
tout caractère dont l'une des informations — et pas seulement la principale —
répondrait aussi à la question : un kanji dont *une autre* signification est
celle du kanji interrogé, ou qui se lit lui aussi `はん` quand c'est la lecture
demandée. Les distracteurs sont par ailleurs tirés dans le même vivier que le
sujet, donc du même syllabaire ou du même niveau de kanji : un quiz de grade 5
dont les mauvaises réponses viendraient du grade 1 serait trop facile.

### Battle (TP 3)

La battle pose **le même quiz à deux joueurs**, assis de part et d'autre du
téléphone posé à plat. Le gagnant est celui qui donne le plus de bonnes
réponses ; à nombre égal, c'est une égalité. Les réglages sont ceux d'un quiz
(jeu de caractères, sens de la question, difficulté, aide) et le tirage est
unique : les deux joueurs reçoivent exactement les mêmes dix questions.

L'écran est coupé en deux moitiés identiques. Celle du haut est pivotée de
180° avec `Modifier.rotate(180f)`, comme le suggère le sujet : son texte se lit
depuis l'autre côté du téléphone. La rotation passe par le calque graphique,
donc les zones d'appui sont retournées avec l'image et le joueur du haut touche
ce qu'il voit. La mise en page n'est écrite qu'une fois : bande de résultats,
carte de question et boutons de réponse sont ceux du quiz solo.

- **Chaque joueur avance à son rythme.** Celui qui finit le premier voit son
  score et attend l'autre ; le vainqueur n'est désigné qu'une fois les deux
  séries terminées, un joueur en tête à mi-parcours pouvant être rattrapé.
- **Chacun voit l'issue dans son sens** — Victoire, Défaite ou Égalité, avec
  le score de l'adversaire — et dispose de ses boutons **Revanche** (un quiz
  neuf, mêmes réglages) et **Terminer**.
- **Rien n'est enregistré**, comme le demande le sujet : la battle n'alimente
  ni la base de résultats ni le grade, qui mesure un apprenant seul.
- **Pas de barre d'application** : elle ne serait lisible que d'un côté. Un
  séparateur central porte le bouton pour quitter, et le geste retour système
  fonctionne comme ailleurs.

### Battle en ligne (TP 3)

Deux joueurs sur deux téléphones jouent la même série de questions, **sur les
kanji** : *kanji → signification* ou *signification → kanji*, au choix du
créateur de la room, avec la difficulté (grade) de son choix. Le protocole ne
connaît que ces deux sortes de questions, d'où la limite aux kanji.

**Le serveur** est celui de l'enseignant. Son client web (`/index.js`) en donne
le fonctionnement, qui n'est pas du WebSocket brut mais du **Socket.IO** :

1. `POST /auth/login` avec `{username, password}` — le `clientID` et le
   `clientSecret` — rend un jeton ;
2. la socket s'ouvre avec ce jeton ;
3. `getRooms` liste les rooms qui peuvent encore accueillir un joueur,
   `signin {user, room}` en rejoint ou en crée une, `sendMessage` envoie un
   texte et `message {user, text}` en reçoit.

Les messages du jeu sont du JSON passé comme texte dans `sendMessage`. Le
protocole est celui de [`regleProtocole.md`](regleProtocole.md) : une enveloppe
`{version, kind, payload, timestamp, user}` et neuf types de messages (`join`,
`joinACK`, `ready`, `start_game`, `send_question`, `submit_answer`,
`end_question`, `end_game`, `leave`).

**Le déroulement** : le *host* crée la room, le *client* la rejoint et envoie
`join`, le host répond `joinACK`, le client dit `ready`, le host lance la
partie. Le host coordonne tout : il garde les bonnes réponses (jamais envoyées
avec la question), clôt une question quand **les deux** ont répondu, compte un
point par bonne réponse sans bonus de rapidité, puis envoie la suivante ou
`end_game` avec le gagnant. Le client affiche et répond ; il reprend à la lettre
les scores du host et ne calcule rien, ce qui évite que deux applications ne
soient pas d'accord sur un résultat.

- **Seule la première réponse de chaque joueur compte**, même fausse ; une
  réponse à une autre question est ignorée.
- **Une réponse est envoyée sous la forme de son texte**, pas de sa position :
  deux applications n'ont pas à s'accorder sur l'ordre des choix.
- **Chaque joueur a un identifiant** : son pseudo suivi d'un suffixe aléatoire
  (`Killian-4f2a`). Les machines d'état ignorent les messages portant leur
  propre identifiant, le serveur pouvant les renvoyer à l'émetteur : sans
  suffixe, deux joueurs au même pseudo se seraient ignorés et la partie serait
  restée bloquée sans explication.
- **Rien n'est enregistré**, comme pour la battle locale.
- **Un message qui n'est pas du protocole est ignoré** (autre version, type
  inconnu, JSON invalide), sans casser la partie. Les champs inconnus d'un
  message valide sont tolérés : un autre groupe peut en ajouter sans nous
  casser.

Le lobby refuse de créer une room dont le nom est déjà pris (la liste est
relue juste avant) : on rejoindrait sinon sans le savoir la room d'un autre.

## Le grade de l'apprenant

Le grade reprend **l'échelle des kanji** : « grade 3 » signifie que
l'utilisateur réussit, sans aide, des quiz portant sur les kanji appris jusqu'à
la troisième année du primaire. Qui ne travaille que les kana plafonne donc
à 1, puisque le sujet donne le grade 1 aux syllabaires : **pour monter, il faut
affronter des quiz plus difficiles**, et c'est exactement l'incitation
recherchée.

```
         Σ wᵢ · gᵢ · qᵢ
grade = ───────────────     sur les 10 derniers quiz
            Σ wᵢ
```

| Terme | Définition | Pourquoi |
|---|---|---|
| `gᵢ` | le grade du quiz, **moins 15 %** si les aides étaient activées | réussir avec la signification sous les yeux ne prouve pas la même maîtrise. La vocalisation, elle, ne pénalise rien : le générateur se tait dès qu'entendre l'énoncé donnerait la réponse, c'est un confort d'écoute et non une aide |
| `qᵢ` | `(taux − ¼) / ¾`, borné à 0 | avec quatre réponses proposées, **25 % s'obtiennent au hasard** : un quiz répondu n'importe comment ne rapporte rien, et 10/10 vaut exactement le grade du quiz |
| `wᵢ` | `0,85` puissance le nombre de quiz joués depuis | le dernier quiz compte pleinement, le dixième en arrière environ un quart : les progrès se voient vite |

**Pourquoi une fenêtre glissante.** Une moyenne sur tout l'historique ferait
traîner indéfiniment les débuts de l'apprenant et deviendrait de plus en plus
lente à bouger, donc décourageante — précisément l'inverse d'une
gamification. Dix quiz, soit une centaine de questions, c'est assez large pour
que le grade ne saute pas à chaque partie et assez court pour récompenser un
progrès réel en deux ou trois quiz.

**Le grade peut redescendre** : c'est un niveau courant, pas un trophée. La
décote d'ancienneté garantit cependant qu'une mauvaise série se rattrape vite,
ce qu'un test vérifie explicitement.

Exemple de parcours, tel que le produit la fonction :

```
 4. hiragana maîtrisés   10/10 grade 1  →  0,75   Débutant
 8. kanji                 8/10 grade 3  →  1,13   Grade 1
 9. kanji                10/10 grade 3  →  1,49   Grade 1
10. tentative trop dure   3/10 grade 5  →  1,28   Grade 1
12. kanji                 9/10 grade 4  →  2,00   Grade 2
16. kanji                 9/10 grade 8  →  4,13   Grade 4
```

### La courbe de progression

`progressionOf` recalcule le grade après chaque quiz **avec la même fonction**
que le grade affiché : la courbe se termine donc exactement sur le grade de
l'accueil. Elle est dessinée au `Canvas`, sans bibliothèque de graphiques :

- **l'axe vertical s'arrête juste au-dessus du record**, et non au grade 8 :
  sinon la courbe d'un débutant resterait écrasée en bas de l'écran, là où
  aucun progrès ne se verrait ;
- **l'axe horizontal compte les quiz et non le temps**, pour qu'une semaine
  sans jouer n'aplatisse pas la progression ;
- le **record** reste marqué d'un trait pointillé même après une rechute : il
  devient l'objectif à rebattre ;
- le graphique porte une description pour les lecteurs d'écran, une courbe
  seule n'étant pas lisible.

## Apparence

L'interface est entièrement en Material 3 / Compose, avec un thème propre
(`ui/theme/`) inspiré du Japon plutôt que les couleurs par défaut de Material.

| Rôle | Clair | Sombre | Sert à |
|---|---|---|---|
| **Indigo** (*ai*, teinture) | `#2B3A67` | `#B4C3F2` | couleur principale : boutons, sélections, titres de section |
| **Vermillon** (*shu*, torii) | `#C8442F` | `#FFB4A5` | accent : médaillon du grade, mauvaises réponses, adversaire |
| **Vert thé** (*matcha*) | `#5E7B4E` | `#B4D09F` | bonnes réponses, victoire, connexion établie |
| **Papier** (*washi*) / **encre** | `#FAF6EE` | `#14161C` | fond de l'application |

- **Les couleurs dynamiques d'Android 12 sont désactivées.** Elles remplaçaient
  la palette par celle du fond d'écran de l'utilisateur ; l'application n'aurait
  plus eu d'identité propre. Le thème clair ou sombre suit celui du système.
- **Le fond de la fenêtre est défini en XML dans les deux modes**
  (`values/` et `values-night/`) : sans cela, Android affichait un fond clair
  avant le premier dessin de Compose, d'où un flash au démarrage en mode sombre.
- **L'icône** est un torii vermillon devant un soleil pâle, sur le dégradé indigo
  de l'en-tête de l'accueil. C'est une icône adaptative (Android 8+) avec une
  couche monochrome pour les icônes thématiques d'Android 13 ; comme `minSdk` est
  24, les images raster `mipmap-*` de repli sont générées depuis la même
  géométrie. Elle est dessinée à la main (rectangles et deux courbes) : aucun
  contour de police n'est embarqué.
- **Les formes** sont plus arrondies que celles de Material par défaut (de 8 à
  32 dp) et **la typographie** n'est que le style Material resserré (titres plus
  gras) : aucune police n'est embarquée, les caractères japonais restent ceux du
  système.
- **Pas de nouvelle dépendance d'icônes.** Les pastilles de l'accueil, de l'état
  vide de la progression et des rooms sont des kanji évocateurs (問 quiz, 戦
  battle, 網 en ligne, 学 apprendre, 始 commencer, 部 salle) plutôt que des
  icônes de `material-icons-extended`.
- **Le vert et le vermillon ne sont presque jamais seuls à porter le sens.** La
  correction d'un quiz, le bandeau d'une partie en ligne et l'issue d'une battle
  ajoutent un symbole (✓ / ✗) ou un libellé. Limite connue : la bande des
  résultats pendant un quiz n'a que la couleur, avec une description pour les
  lecteurs d'écran, ce qui ne suffit pas à quelqu'un qui distingue mal ces deux
  teintes.
- **La battle locale teinte chaque moitié d'écran** (vermillon en haut, indigo en
  bas) par une couche de fond placée derrière tout l'écran, jusque sous les
  barres système ; la mise en page compacte, sans défilement, est inchangée.
- **Les blocs communs sont partagés** : la carte de réglages (`Section`) et la
  ligne de choix (`ChoiceRow`) de `QuizSetupScreen.kt` servent aussi au lobby, et
  `QuestionCard` du quiz accepte `framed = false` pour que la battle garde sa
  présentation compacte.

## Architecture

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
  CharacterScreen / ViewModel              apprentissage (TP 1)
  QuizSetupScreen / ViewModel              réglages d'un quiz
  QuizScreen / QuizViewModel               déroulement d'un quiz
  BattleScreen / BattleViewModel           deux joueurs, un téléphone (TP 3)
  RemoteLobbyScreen / ViewModel            rooms ouvertes, création (TP 3)
  RemoteBattleScreen / ViewModel           partie en ligne (TP 3)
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
- **`BattleViewModel` n'a pas de source de résultats** : le sujet exclut la base
  de données, et l'absence de dépendance rend l'impossibilité d'enregistrer une
  battle vérifiable à la lecture du constructeur.
- **Les machines d'état de la battle en ligne ne touchent jamais au réseau.**
  `HostBattle` et `ClientBattle` sont immuables : chaque événement rend une
  `Transition`, c'est-à-dire un nouvel état et les messages à envoyer, dans
  l'ordre. Une partie entière se joue donc en mémoire dans un test, en faisant
  passer chaque message par le vrai codec JSON ; le ViewModel n'est qu'un
  branchement entre le transport et la machine.
- **Tout le format du protocole tient dans `ProtocolCodec`.** Si les groupes
  changent un nom de champ ou le format de la date, c'est le seul fichier à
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

## Tests

### 318 tests unitaires — `./gradlew :app:testDebugUnitTest`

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

### 10 tests instrumentés — `./gradlew :app:connectedDebugAndroidTest`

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

## Écarts au sujet

- **La difficulté est `grade ≤ g`, pas `grade ≥ g`.** Le sujet écrit que les
  kanji d'un quiz de grade `g` sont tirés parmi ceux de grade *supérieur ou
  égal* à `g` ; nous y voyons une coquille. Avec cette lecture, le grade 1 —
  censé être le plus facile — tirerait dans les 2 136 kanji dont 1 130 de
  collège, et le grade le plus élevé serait le plus simple : la difficulté ne
  serait pas croissante et le grade de l'utilisateur n'aurait plus de sens.
  Nous tirons donc parmi les kanji **appris jusqu'à l'année `g`**, soit 80
  caractères au grade 1 et 2 136 au grade 8.
- **Les grades proposés sont 1 à 6 et 8.** Le sujet annonce des grades de 1
  à 9, mais `kanji_jouyou.json` ne contient ni grade 7 ni grade 9. La liste est
  donc construite à partir du jeu de données, pour ne jamais proposer un
  niveau vide.

- **En battle, les joueurs ne sont pas synchronisés.** Le sujet ne précise pas
  si la question suivante attend les deux joueurs. Nous laissons chacun avancer
  à son rythme, ce qui réutilise `QuizSession` telle quelle ; la contrepartie est
  que le plus rapide attend à la fin plutôt qu'à chaque question.
- **La vocalisation est coupée en battle**, la voix d'un joueur couvrirait celle
  de l'autre.
- **En ligne, les mots sont ceux de l'application, donc en anglais.** L'exemple
  du protocole est en français, mais la langue commune est un point ouvert du
  document ; nous gardons les significations du jeu de données plutôt que de
  traduire 2 136 kanji. Deux applications qui n'écrivent pas les réponses dans
  la même langue ne pourraient pas jouer ensemble.
- **La battle en ligne ne porte que les kanji**, dans les deux sens que le
  protocole connaît ; les kana et les lectures n'y ont pas de place.
- **Une réponse hors des choix compte comme fausse** plutôt que d'être ignorée :
  l'ignorer bloquerait la partie pour toujours.
- **Un client qui part avant le lancement rouvre la room** ; en cours de partie,
  elle est abandonnée. Le protocole laisse ce comportement à définir.
- **L'égalité s'annonce par `"winner": "draw"`**, la proposition du document.
- **Si l'application d'un joueur est tuée en pleine partie**, aucun `leave` n'est
  envoyé : l'adversaire ne le sait que par la coupure de connexion.

## Corrections apportées aux jeux de données

- `kana_data.json` contenait un **`я` cyrillique (U+044F)** à la place du
  hiragana **`や` (U+3084)**. Corrigé, avec un test de non-régression qui
  vérifie qu'aucun caractère ne sort des plages Unicode japonaises.
- `kanji-jouyou.json` a été renommé **`kanji_jouyou.json`** : les noms de
  ressources Android interdisent le tiret.
- La combinaison `ぢゅ`, présente dans les lectures jōyō, manque au
  `kana_data.json` fourni ; elle est ajoutée en secours dans `RomajiConverter`.

## Crédits

Les données des kanji proviennent du projet **kanji-data** de David Gouveia,
sous licence MIT : <https://github.com/davidluzgouveia/kanji-data>

Ce jeu de données compile lui-même :

- **KANJIDIC** — Electronic Dictionary Research and Development Group :
  <http://www.edrdg.org/wiki/index.php/KANJIDIC_Project>
- les ressources **JLPT** de Jonathan Waller : <http://www.tanos.co.uk/jlpt/>
- le contenu **WaniKani** : <https://docs.api.wanikani.com/>

Le fichier `kana_data.json` a été fourni avec le sujet du TP.

Ces crédits sont également accessibles dans l'application, via « À propos ».
