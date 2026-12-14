# Fonctionnalités

## Apprentissage

| Onglet | Informations affichées |
|---|---|
| **Hiragana** / **Katakana** | le kana en 120 sp, son romaji, sa famille et sa ligne dans le tableau des kana |
| **Kanji** | l'idéogramme, sa traduction anglaise, ses lectures **ON** et **KUN** en hiragana *avec leur romaji*, son grade, son nombre de traits, son niveau JLPT et son rang de fréquence |

Les boutons **‹ Précédent** et **Suivant ›** parcourent la liste et se
désactivent aux extrémités. Le bouton **Écouter la prononciation** vocalise le
caractère, en **alternant vitesse normale et vitesse réduite** à chaque écoute
successive, comme Google Traduction.

## Quiz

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
[Choix de conception](choix-de-conception.md)).

**Aucun distracteur n'est une seconde bonne réponse.** Le générateur écarte
tout caractère dont l'une des informations — et pas seulement la principale —
répondrait aussi à la question : un kanji dont *une autre* signification est
celle du kanji interrogé, ou qui se lit lui aussi `はん` quand c'est la lecture
demandée. Les distracteurs sont par ailleurs tirés dans le même vivier que le
caractère interrogé, donc du même syllabaire ou du même niveau de kanji : un
quiz de grade 5 dont les mauvaises réponses viendraient du grade 1 serait trop
facile.

## Battle

La battle pose **le même quiz à deux joueurs**, assis de part et d'autre du
téléphone posé à plat. Le gagnant est celui qui donne le plus de bonnes
réponses ; à nombre égal, c'est une égalité. Les réglages sont ceux d'un quiz
(jeu de caractères, sens de la question, difficulté, aide) et le tirage est
unique : les deux joueurs reçoivent exactement les mêmes dix questions.

L'écran est coupé en deux moitiés identiques. Celle du haut est pivotée de
180° avec `Modifier.rotate(180f)` : son texte se lit depuis l'autre côté du
téléphone. La rotation passe par le calque graphique,
donc les zones d'appui sont retournées avec l'image et le joueur du haut touche
ce qu'il voit. La mise en page n'est écrite qu'une fois : bande de résultats,
carte de question et boutons de réponse sont ceux du quiz solo.

- **Chaque joueur avance à son rythme.** Celui qui finit le premier voit son
  score et attend l'autre ; le vainqueur n'est désigné qu'une fois les deux
  séries terminées, un joueur en tête à mi-parcours pouvant être rattrapé.
- **Chacun voit l'issue dans son sens** — Victoire, Défaite ou Égalité, avec
  le score de l'adversaire — et dispose de ses boutons **Revanche** (un quiz
  neuf, mêmes réglages) et **Terminer**.
- **Rien n'est enregistré** : la battle n'alimente ni la base de résultats ni
  le grade, qui mesure un apprenant seul.
- **Pas de barre d'application** : elle ne serait lisible que d'un côté. Un
  séparateur central porte le bouton pour quitter, et le geste retour système
  fonctionne comme ailleurs.

[← Retour au README](../README.md)
