# Battle en ligne

Deux joueurs sur deux téléphones jouent la même série de questions, **sur les
kanji** : *kanji → signification* ou *signification → kanji*, au choix du
créateur de la room, avec la difficulté (grade) de son choix. Le protocole ne
connaît que ces deux sortes de questions, d'où la limite aux kanji.

**Le serveur de battle** ne parle pas du WebSocket brut mais du
**Socket.IO** :

1. `POST /auth/login` avec `{username, password}` — le `clientID` et le
   `clientSecret` — rend un jeton ;
2. la socket s'ouvre avec ce jeton ;
3. `getRooms` liste les rooms qui peuvent encore accueillir un joueur,
   `signin {user, room}` en rejoint ou en crée une, `sendMessage` envoie un
   texte et `message {user, text}` en reçoit.

Les messages du jeu sont du JSON passé comme texte dans `sendMessage`. Le
protocole est celui de [`regleProtocole.md`](../regleProtocole.md) : une enveloppe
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
  message valide sont tolérés : une autre application compatible peut en
  ajouter sans nous casser.

Le lobby refuse de créer une room dont le nom est déjà pris (la liste est
relue juste avant) : on rejoindrait sinon sans le savoir la room d'un autre.

[← Retour au README](../README.md)
