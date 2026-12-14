# Le grade de l'apprenant

Le grade reprend **l'échelle des kanji** : « grade 3 » signifie que
l'utilisateur réussit, sans aide, des quiz portant sur les kanji appris jusqu'à
la troisième année du primaire. Qui ne travaille que les kana plafonne donc
à 1, puisque les syllabaires comptent comme grade 1 : **pour monter, il faut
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

## La courbe de progression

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

[← Retour au README](../README.md)
