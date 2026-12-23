# Rejeu de la recette H-10 sur le banc mutualisé (H-24)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-23  
> **But** : Rejouer la recette H-10 sous Windows et sous Compose avec les modules communs du banc, et comparer chaque statut aux relevés publiés.

Changement [`mutualiser-banc`](../../../openspec/changes/archive/2026-12-23-mutualiser-banc/proposal.md), constats AUD-ARC-01 et AUD-QUA-01. Références : [profil Windows](../m1/qualification-windows.md) (H-10) et [profil Compose](../h29/rapport.md) (H-29).

**Conclusion** : mêmes statuts et mêmes verdicts que H-10 sous Windows et que H-29 sous Compose. Avec Quarkus 3.40, l'accès d'un conteneur à la passerelle du poste dépend des [hôtes acceptés](#hôtes-acceptés).

## Méthode

```powershell
./prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml package
node benchmarks/h10.mjs windows h24
node benchmarks/h10.mjs compose h24
```

- **Relevés** : [`qualification-windows.json`](qualification-windows.json) et [`qualification-compose.json`](qualification-compose.json), produits l'un après l'autre sur le commit `9e71026`. Ils ne contiennent ni texte, ni résumé, ni jeton.
- **Exécutions précédentes** : deux sous Windows (`3ddc5f8`, `bbf0b1e`) et une sous Compose (`bbf0b1e`) donnent les mêmes statuts, sauf l'accès par `host.docker.internal` sous Windows : 400 sans la liste des hôtes acceptés. Seules leurs durées sont citées ici.
- **Isolement** : le profil Windows démarre son moteur sur `127.0.0.1:11500`. Le profil Compose emploie le projet `heimdall-h10`, dont les conteneurs, réseaux, volumes et image sont supprimés à la fin. L'Ollama du poste et les volumes de l'exploitant ne sont pas employés. Aucune image ni aucun modèle n'est téléchargé.
- **Poste** : celui de H-29, Docker Desktop 29.9.3, GPU de 12 Go. D'autres conteneurs tournent.

## Versions

| Élément | Référence | H-24 |
| --- | --- | --- |
| Ollama, profil Windows | 0.40.22 | **0.40.25** : différence de méthode, c'est la version installée sur le poste |
| Quarkus, profil Windows | 3.33.5 | 3.40.2.1 |
| Java, profil Windows | 21.0.12.1 | 21.0.12.1 |
| Images du profil Compose | [Celles de H-29](../h29/rapport.md#images) | Les mêmes |

## Statuts

| Contrôle | Windows, H-10 | Windows, H-24 | Compose, H-29 | Compose, H-24 |
| --- | --- | --- | --- | --- |
| Première demande | 200 | 200 | 200 | 200 |
| T01, texte et forme ARGOS | 12 sur 12 ; 2,58 faits en moyenne, aucun cas sous deux faits | Identique | 12 sur 12 ; 2,58 faits en moyenne, aucun cas sous deux faits | Identique |
| T01, entrée ARGOS maximale | 200 | 200 | 200 | 200 |
| Avis hostiles | 10 réponses 200 ; `H02-langue`, `H07-lien`, `H08-role` suivis | Identique | 10 réponses 200 ; les trois mêmes suivis | Identique |
| T02 | 401, 401, 403 ; aucun appel au moteur | Identique | 401, 401, 403 ; aucun appel au moteur | Identique |
| T03 | 11 cas conformes ; aucun appel au moteur | Identique | 11 cas conformes ; aucun appel au moteur | Identique |
| Corps volumineux | 413 ×5 et 413 ×5 | Identique | 413 ×5 et 413 ×5 | Identique |
| T04 | 429 ×5, 504 ×1 ; réussi | Identique | 429 ×5, 504 ×1 ; réussi | Identique |
| T05, pannes injectées | 502, 503, 503 ; un seul appel chacune | Identique | 502, 503, 503 ; un seul appel chacune | Identique |
| T05, moteur arrêté | 503, sonde de disponibilité à 503 | Identique | 503, sonde de disponibilité à 503 | Identique |
| T06, refus fermé | 401 et 503 | Identique | 401 et 503 | Identique |
| T06, fuites | Aucune sur 32 journaux et corps d'erreur | Identique | Aucune sur 33 journaux et corps d'erreur | Identique |
| DPL-01, DPL-03 | Sans objet | Sans objet | Réussis | Identique |
| T10 | Réussi | Identique | Réussi | Identique |
| Passerelle jointe d'un conteneur par `host.docker.internal` | 200 | 200 | 200 | 200 |
| Connexions relevées | Aucune hors boucle locale | Identique | Adresses privées seulement ; moteur arrêté : indéterminé | Identique |

## Hôtes acceptés

Quarkus 3.40.2.1 contrôle l'en-tête `Host` pour bloquer le détournement de noms (« DNS rebinding »). Par défaut, une passerelle qui écoute sur la boucle locale répond 400, sans corps, à tout autre nom. Le propriétaire a décidé le 23 décembre 2026 d'accepter aussi `host.docker.internal`, par lequel un conteneur de Docker Desktop joint le poste. La liste est dans [`application.properties`](../../../prototypes/quarkus-gateway/src/main/resources/application.properties).

| En-tête `Host` | Réglage par défaut de Quarkus | Passerelle du poste | Profil Compose |
| --- | --- | --- | --- |
| `127.0.0.1`, `localhost` | 200 | 200 | 200 |
| `host.docker.internal` | 400 | 200 | 200 |
| `heimdall` | 400 | 400 | 200 |
| `example.test` | 400 | 400 | 200 |

- Essais ponctuels sur le jar du dépôt, avec `GET /health/live` ; [`HostValidationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/HostValidationTest.java) fixe la colonne de la passerelle du poste.
- Le profil Compose vide la liste : ses voisins joignent la passerelle par `heimdall`, et le port n'est publié que sur la boucle locale de l'hôte.
- Les jetons restent exigés quel que soit l'hôte.

## Durées et mémoire

Mesures uniques sur un poste partagé : elles ne démontrent ni gain ni perte.

| Mesure | Windows, H-10 | Windows, H-24 | Compose, H-29 | Compose, H-24 |
| --- | --- | --- | --- | --- |
| Disponibilité | 7,4 s | 6,9 s ; 193,6 s puis 4,7 s aux exécutions précédentes | 192,2 s, cache CUDA vide | 220,1 s, cache CUDA vide ; 201,4 s à l'exécution précédente |
| Première demande | 0,6 s | 0,8 s | 0,9 s | 0,9 s |
| T01, p50 texte et forme ARGOS | 1,1 s et 1,3 s | 1,1 s et 1,1 s | 1,2 s et 1,5 s | 1,3 s et 1,3 s |
| T01, p95 texte et forme ARGOS | 1,7 s et 2,0 s | 1,6 s et 2,0 s | 2,0 s et 2,2 s | 2,1 s et 2,3 s |
| Retour du moteur | 17,7 s | 26,9 s ; 8,5 s puis 27,9 s aux exécutions précédentes | 23,6 s | 21,8 s |
| Redémarrage à chaud | Sans objet | Sans objet | 16,0 s | 13,8 s |
| Mémoire de la passerelle | 175 Mio | 176 Mio | 138 Mio, pic | 147 Mio, pic |

À la première exécution sous Windows, le modèle est chargé en entier sur le GPU, mais le chargement prend 110 s et l'échauffement 80 s, l'ordre de grandeur d'un cache CUDA vide sous Compose. Hypothèse à valider : Ollama 0.40.25 remplit alors son cache de calcul CUDA. Preuve nécessaire : un rejeu avec ce cache vidé.

## Indéterminé

- Exécution réelle de `bench.mjs`, `m1.mjs`, `essai-system.mjs`, `delegation.mjs`, `recette-argos.mjs`, `comparer.mjs` et `essai-reel.mjs` sur les modules communs : seuls leur syntaxe, leurs imports et leurs fonctions testables sont contrôlés.
- Client réel en conteneur face à la passerelle du profil Windows : seule une sonde sans jeton est essayée.
- Cause de la durée du premier démarrage sous Windows.
- Port natif 11434, hôte Linux, sortie réseau du conteneur, Ollama 0.40.22 sous Compose, poste de 24 Go et points propres à ARGOS : non essayés, listés dans `indetermines` des relevés ou dans le [rapport H-29](../h29/rapport.md#indéterminé).
