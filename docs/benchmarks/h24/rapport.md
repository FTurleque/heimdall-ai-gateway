# Rejeu de la recette H-10 sur le banc mutualisé (H-24)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-23  
> **But** : Rejouer la recette H-10 sous Windows et sous Compose avec les modules communs du banc, et comparer chaque statut aux relevés publiés.

Changement [`mutualiser-banc`](../../../openspec/changes/mutualiser-banc/proposal.md), constats AUD-ARC-01 et AUD-QUA-01. Références : [profil Windows](../m1/qualification-windows.md) (H-10) et [profil Compose](../h29/rapport.md) (H-29).

**Conclusion** : sous Compose, mêmes statuts et mêmes verdicts que H-29. Sous Windows, un statut recule : un conteneur qui joint la passerelle par `host.docker.internal` reçoit 400 au lieu de 200. Le banc n'en est pas la cause : [la passerelle refuse cet hôte](#recul--hôte-refusé-sous-windows). Les autres statuts sont les mêmes que ceux de H-10.

## Méthode

```powershell
./prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml package
node benchmarks/h10.mjs windows h24
node benchmarks/h10.mjs compose h24
```

- **Relevés** : [`qualification-windows.json`](qualification-windows.json) et [`qualification-compose.json`](qualification-compose.json), produits l'un après l'autre sur le commit `bbf0b1e`. Ils ne contiennent ni texte, ni résumé, ni jeton.
- **Deux exécutions sous Windows** : la première porte sur le commit `3ddc5f8`. Elle montre les mêmes statuts, recul compris. Le relevé publié est celui de la seconde ; seules les durées de la première sont citées ici.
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
| Passerelle jointe d'un conteneur par `host.docker.internal` | 200 | **400** | 200 | 200 |
| Connexions relevées | Aucune hors boucle locale | Identique | Adresses privées seulement ; moteur arrêté : indéterminé | Identique |

## Recul : hôte refusé sous Windows

Quarkus 3.40.2.1 contrôle l'en-tête `Host` quand la passerelle écoute sur la boucle locale. Il répond 400, sans corps, à un hôte autre que la boucle locale. Sous Compose, la passerelle écoute sur `0.0.0.0` : le contrôle ne s'applique pas.

Essai ponctuel sur le jar du dépôt, avec `GET /health/live` sur `127.0.0.1` :

| En-tête `Host` | Sans réglage | Avec `host.docker.internal` dans `quarkus.http.host-validation.allowed-hosts` |
| --- | --- | --- |
| `127.0.0.1`, `localhost` | 200 | 200 |
| `host.docker.internal` | 400 | 200 |
| `example.test` | 400 | 400 |

Effet : un client en conteneur ne joint pas la passerelle du profil Windows par `host.docker.internal`. Un client sur l'hôte n'est pas touché. Aucun réglage n'est appliqué ici : élargir les hôtes acceptés est une décision sur la passerelle, hors du périmètre du banc.

## Durées et mémoire

Mesures uniques sur un poste partagé : elles ne démontrent ni gain ni perte.

| Mesure | Windows, H-10 | Windows, H-24 | Compose, H-29 | Compose, H-24 |
| --- | --- | --- | --- | --- |
| Disponibilité | 7,4 s | 4,7 s ; 193,6 s à la première exécution | 192,2 s, cache CUDA vide | 201,4 s, cache CUDA vide |
| Première demande | 0,6 s | 0,5 s | 0,9 s | 1,5 s |
| T01, p50 texte et forme ARGOS | 1,1 s et 1,3 s | 1,0 s et 1,1 s | 1,2 s et 1,5 s | 1,5 s et 1,7 s |
| T01, p95 texte et forme ARGOS | 1,7 s et 2,0 s | 1,6 s et 1,8 s | 2,0 s et 2,2 s | 2,4 s et 2,8 s |
| Retour du moteur | 17,7 s | 27,9 s ; 8,5 s à la première exécution | 23,6 s | 29,0 s |
| Redémarrage à chaud | Sans objet | Sans objet | 16,0 s | 15,2 s |
| Mémoire de la passerelle | 175 Mio | 177 Mio | 138 Mio, pic | 148 Mio, pic |

À la première exécution sous Windows, le modèle est chargé en entier sur le GPU, mais le chargement prend 110 s et l'échauffement 80 s, l'ordre de grandeur d'un cache CUDA vide sous Compose. Hypothèse à valider : Ollama 0.40.25 remplit alors son cache de calcul CUDA. Preuve nécessaire : un rejeu avec ce cache vidé.

## Indéterminé

- Exécution réelle de `bench.mjs`, `m1.mjs`, `essai-system.mjs`, `delegation.mjs`, `recette-argos.mjs`, `comparer.mjs` et `essai-reel.mjs` sur les modules communs : seuls leur syntaxe, leurs imports et leurs fonctions testables sont contrôlés.
- Client réel en conteneur face à la passerelle du profil Windows : seule une sonde sans jeton est essayée.
- Cause de la durée du premier démarrage sous Windows.
- Port natif 11434, hôte Linux, sortie réseau du conteneur, Ollama 0.40.22 sous Compose, poste de 24 Go et points propres à ARGOS : non essayés, listés dans `indetermines` des relevés ou dans le [rapport H-29](../h29/rapport.md#indéterminé).
