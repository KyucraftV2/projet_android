# Choix de conception

- **Un quiz de grade `g` porte sur les kanji de grade `≤ g`**, c'est-à-dire
  ceux **appris jusqu'à l'année `g`** : 80 caractères au grade 1, 2 136 au
  grade 8. La difficulté croît ainsi avec le grade, et le grade de
  l'utilisateur garde son sens.
- **Les grades proposés sont 1 à 6 et 8** : `kanji_jouyou.json` ne contient ni
  grade 7 ni grade 9. La liste est construite à partir du jeu de données, pour
  ne jamais proposer un niveau vide.
- **En battle, les joueurs ne sont pas synchronisés.** Chacun avance à son
  rythme, ce qui réutilise `QuizSession` telle quelle ; la contrepartie est
  que le plus rapide attend à la fin plutôt qu'à chaque question.
- **La vocalisation est coupée en battle**, la voix d'un joueur couvrirait celle
  de l'autre.
- **En ligne, les mots sont ceux de l'application, donc en anglais.** Le
  protocole ne fixe pas de langue commune ; nous gardons les significations du
  jeu de données plutôt que de traduire 2 136 kanji. Deux applications qui
  n'écrivent pas les réponses dans la même langue ne pourraient pas jouer
  ensemble.
- **La battle en ligne ne porte que les kanji**, dans les deux sens que le
  protocole connaît ; les kana et les lectures n'y ont pas de place.
- **Une réponse hors des choix compte comme fausse** plutôt que d'être ignorée :
  l'ignorer bloquerait la partie pour toujours.
- **Un client qui part avant le lancement rouvre la room** ; en cours de partie,
  elle est abandonnée.
- **L'égalité s'annonce par `"winner": "draw"`**.
- **Si l'application d'un joueur est tuée en pleine partie**, aucun `leave` n'est
  envoyé : l'adversaire ne le sait que par la coupure de connexion.

## Corrections apportées aux jeux de données

- `kana_data.json` contenait un **`я` cyrillique (U+044F)** à la place du
  hiragana **`や` (U+3084)**. Corrigé, avec un test de non-régression qui
  vérifie qu'aucun caractère ne sort des plages Unicode japonaises.
- `kanji-jouyou.json` a été renommé **`kanji_jouyou.json`** : les noms de
  ressources Android interdisent le tiret.
- La combinaison `ぢゅ`, présente dans les lectures jōyō, manque au
  `kana_data.json` ; elle est ajoutée en secours dans `RomajiConverter`.

[← Retour au README](../README.md)
