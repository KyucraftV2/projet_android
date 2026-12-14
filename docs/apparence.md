# Apparence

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

[← Retour au README](../README.md)
