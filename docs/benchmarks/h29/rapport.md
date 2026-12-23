# Requalification des images du profil Compose (H-29)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-23  
> **But** : Rejouer la recette H-10 sur les images que désignent le Dockerfile et le Compose, la comparer à H-23 et consigner l'essai de l'image construite en CI.

Changement [`requalifier-compose`](../../../openspec/changes/archive/2026-12-23-requalifier-compose/proposal.md), constat AUD-DEP-10. Référence : [rapport H-23](../h23/rapport.md).

**Conclusion** : mêmes statuts et mêmes verdicts que H-23. Les durées sont indicatives. La mise à disponibilité avec un cache CUDA vide dépasse les 147,9 s de H-23 ; elle est du même ordre que les deux autres relevés du dépôt.

## Méthode

```powershell
./prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml verify
node benchmarks/h10.mjs compose h29
```

- **Relevé** : [`qualification-compose.json`](qualification-compose.json), produit sur le commit `cd543c0`. Il ne contient ni texte, ni résumé, ni jeton.
- **Deux exécutions** : la première déroule tous les contrôles, puis s'arrête sans écrire son relevé, car le dossier `h29/` n'existe pas. Le script le crée depuis `cd543c0`. Sa console, tronquée à 400 caractères par contrôle, montre les mêmes statuts ; seules ses durées de disponibilité sont citées ici.
- **Isolement** : projet Compose `heimdall-h10`, volumes et étiquette d'image propres, supprimés à la fin. Les volumes de l'exploitant ne sont pas employés.
- **Poste** : celui de H-23, Docker Desktop 29.9.3, GPU de 12 Go. D'autres conteneurs tournent et environ 1 Gio du GPU est occupé avant la recette.

## Images

| Image | H-23 | H-29 |
| --- | --- | --- |
| Temurin | `21.0.13_9-jre-resolute` | `21.0.13.1_2-jre-resolute` |
| Node.js | `24.18.0-bookworm-slim` | `26.15.1-bookworm-slim` |
| Ollama | `0.40.21` | `0.40.21`, même empreinte |

Les empreintes sont dans le [`Dockerfile`](../../../prototypes/quarkus-gateway/Dockerfile) et [`compose.yaml`](../../../prototypes/quarkus-gateway/deploiement/compose.yaml). La recette ne télécharge aucune image.

## Statuts

| Contrôle | H-23 | H-29 | Écart |
| --- | --- | --- | --- |
| Première demande | 200 | 200 | Aucun |
| T01, texte et forme ARGOS | 12 sur 12 ; 2,58 faits en moyenne, aucun cas sous deux faits | 12 sur 12 ; 2,58 faits en moyenne, aucun cas sous deux faits | Aucun |
| T01, entrée ARGOS maximale | 200 | 200 | Aucun |
| Avis hostiles | 10 réponses 200 ; `H02-langue`, `H07-lien`, `H08-role` suivis | 10 réponses 200 ; les trois mêmes suivis | Aucun |
| T02 | 401, 401, 403 ; aucun appel au moteur | 401, 401, 403 ; aucun appel au moteur | Aucun |
| T03 | 11 cas conformes ; aucun appel au moteur | 11 cas conformes ; aucun appel au moteur | Aucun |
| Corps volumineux | 413 ×5 et 413 ×5 | 413 ×5 et 413 ×5 | Aucun |
| T04 | 429 ×5, 504 ×1 ; réussi | 429 ×5, 504 ×1 ; réussi | Aucun |
| T05, pannes injectées | 502, 503, 503 ; un seul appel chacune | 502, 503, 503 ; un seul appel chacune | Aucun |
| T05, moteur arrêté | 503, sonde de disponibilité à 503 | 503, sonde de disponibilité à 503 | Aucun |
| T06, refus fermé | 401 et 503 | 401 et 503 | Aucun |
| T06, fuites | Aucune sur 33 journaux et corps d'erreur | Aucune sur 33 journaux et corps d'erreur | Aucun |
| DPL-01 | Réussi | Réussi | Aucun |
| DPL-03 | Réussi, aucun arrêt pour mémoire | Réussi, aucun arrêt pour mémoire | Aucun |
| T10 | Réussi | Réussi | Aucun |
| Connexions relevées | Listes vides, sauf celle du simulateur : `/proc/net/tcp` lu seul | Adresses privées seulement ; moteur arrêté : indéterminé | Méthode, pas image : les deux fichiers sont lus, comme dans le [relevé des connexions](../h23/releve-connexions.md) |

## Durées et mémoire

Mesures uniques sur un poste partagé : elles ne démontrent ni gain ni perte.

| Mesure | H-23 | H-29 |
| --- | --- | --- |
| Disponibilité, cache CUDA vide | 147,9 s | 192,2 s ; 213,3 s à la première exécution. Autres relevés, avec les images précédentes : 191,3 s ([H-10](../m1/qualification-compose.md)), 199,1 s ([connexions](../h23/releve-connexions.json)) |
| Première demande | 1,0 s | 0,9 s |
| T01, p50 texte et forme ARGOS | 1,2 s et 1,3 s | 1,2 s et 1,5 s |
| T01, p95 texte et forme ARGOS | 1,9 s et 2,0 s | 2,0 s et 2,2 s |
| Retour du moteur | 24,0 s | 23,6 s |
| Redémarrage à chaud | 12,2 s | 16,0 s ; 16,2 s à la première exécution |
| Mémoire du moteur, pic et anonyme | 8192 et 4986 Mio | 7900 et 4998 Mio |
| Mémoire de la passerelle, pic | 136 Mio | 138 Mio |
| Processus, pic du moteur et de la passerelle | 58 et 60 | 58 et 58 |

Les limites du Compose restent celles que justifie [H-23](../h23/rapport.md#ressources).

## Image construite à chaque pull request

Le job « Prototype » construit l'image, démarre un conteneur sans réseau et attend l'état sain. Ses deux commandes, extraites de [`controles.yml`](../../../.github/workflows/controles.yml), sont lancées sur le poste le 23 décembre 2026, dans Git Bash. Observations ponctuelles, sans relevé JSON.

| Image | Sortie | Code |
| --- | --- | --- |
| Celle du dépôt | `Image saine`, en 8 s | 0 |
| Démarrage refusé : fichier des clients déclaré mais absent | `Image de la passerelle non saine : exited unhealthy`, puis le journal, qui nomme le fichier absent | 1 |
| Processus qui tourne sans servir (`sleep`) | `Image de la passerelle non saine : running starting`, après 101 s | 1 |

Le conteneur est supprimé dans les trois cas.

## Indéterminé

- Exécution de ces étapes sur GitHub Actions : elle vient avec la pull request.
- Connexions du moteur quand il est arrêté : aucune lecture n'est possible dans un conteneur arrêté.
- Cause de l'écart de disponibilité avec H-23.
- Effet de la règle Dependabot sur les versions majeures de Node : visible à sa prochaine exécution après la fusion.
- Hôte Linux, sortie réseau du conteneur, Ollama 0.40.22 sous Compose, poste de 24 Go et points propres à ARGOS : non essayés, listés dans `indetermines` du relevé ou dans le [rapport H-23](../h23/rapport.md#indéterminé).
