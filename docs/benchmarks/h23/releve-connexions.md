# Connexions établies du profil Compose, IPv4 et IPv6

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-22  
> **But** : Consigner les connexions des conteneurs lues dans `/proc/net/tcp` et `/proc/net/tcp6`, et la portée des relevés qui n'ont lu que le premier fichier.

Relevé brut : [`releve-connexions.json`](releve-connexions.json), sans texte, ni résumé, ni jeton. Référence comparée : [qualification Compose de H-10](../m1/qualification-compose.md) et [rapport H-23](rapport.md).

**Conclusion** : la passerelle et le moteur n'ont, aux instants relevés, que des connexions vers des adresses privées. Moteur arrêté, ses connexions sont indéterminées. L'absence de sortie réseau reste non prouvée.

## Cause vérifiée

La JVM ouvre des sockets à double pile : le noyau les liste dans `/proc/net/tcp6`, avec des adresses IPv4 mappées (`::ffff:a.b.c.d`). Essai du 22 décembre 2026, observation ponctuelle sans relevé JSON : passerelle et simulateur seuls, une demande bloquée en vol.

| Conteneur | `/proc/net/tcp` | `/proc/net/tcp6` |
| --- | --- | --- |
| Passerelle | Aucune connexion distante établie | Connexion au simulateur (port 11600) et connexion du client publié |
| Simulateur (Node.js) | Connexion de la passerelle | Aucune |
| Moteur seul, sans réseau | Aucune écoute sur 11434 | Écoute sur 11434 |

Lire `/proc/net/tcp` seul ne montre donc ni les connexions de la passerelle, ni celles que le moteur reçoit.

## Méthode

```powershell
node benchmarks/h10.mjs compose h23
```

Le script écrit `qualification-compose.json`. Ce relevé est la sortie de cette commande, rangée sous un autre nom : le rapport H-23 cite les valeurs de l'exécution précédente.

- Les deux fichiers sont lus dans chaque conteneur. Si l'un manque, la liste vaut `null` et le contrôle rejoint `indetermines`.
- La boucle locale est écartée, y compris sous sa forme mappée.
- Pendant T04, une requête est en vol : une liste vide rend `connexions_toutes_privees` indéterminé.
- Chaque lecture est un instantané des connexions établies. Elle ne voit ni une connexion plus brève, ni une tentative sans réponse (`SYN_SENT`) : une sortie bloquée n'y paraît pas.

## Résultats

| Instant | Passerelle | Moteur ou simulateur |
| --- | --- | --- |
| T04, requête bloquée | Simulateur `192.168.128.2:11600` ; clients par `192.168.128.1` | Passerelle `192.168.128.5` |
| Moteur actif | Moteur `192.168.112.2:11434` ; client par `192.168.128.1` | Deux passerelles, `192.168.112.5` et `192.168.112.6` |
| Moteur arrêté | Clients par `192.168.128.1` seulement | **Indéterminé** : aucune lecture possible dans un conteneur arrêté |

`192.168.128.1` est la passerelle du réseau Docker `clients`, par où passe le port publié. T01 à T04, T10, DPL-01 et DPL-03 sont réussis ; les pannes de T05 et les refus de T06 rendent les statuts attendus.

## Affirmations antérieures fragilisées

Ces rapports datés ne sont pas modifiés.

| Affirmation | Portée |
| --- | --- |
| [Qualification Compose](../m1/qualification-compose.md#isolement-réseau) : « aucune connexion de la passerelle ni du moteur vers une adresse hors réseaux privés » | **Non étayée par son relevé** : les listes vides viennent de `/proc/net/tcp` seul et, moteur arrêté, d'une lecture qui a échoué. Le présent relevé l'observe pour la passerelle, et pour le moteur actif |
| Même page : « pendant T04 le simulateur ne voit que l'adresse privée de la passerelle » | Tient : le simulateur figure dans `/proc/net/tcp`. Le champ `connexions_toutes_privees` du relevé ne portait que sur lui, la liste de la passerelle étant vide |
| [Revue des ADR](../m1/revue-adr.md) : moteur arrêté, « aucune connexion non locale observée […] du conteneur (Compose) » | **Non étayée par son relevé**, pour la même raison. Le présent relevé ne montre que des adresses privées du côté de la passerelle |
| Même page de qualification, « Non prouvé » : absence de sortie réseau | Inchangée : indéterminée, dette D-05 ouverte |

Le relevé `qualification-compose.json` de H-23 porte les mêmes listes vides ; son rapport n'en tire aucune conclusion. Le profil Windows emploie une autre méthode, hors de ce constat.
