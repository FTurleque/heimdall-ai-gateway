# Durcissement du profil Compose (H-23)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-22  
> **But** : Mesurer les ressources du profil Compose, justifier ses limites et consigner la recette H-10 rejouée avec les images figées, le JRE et le fichier des clients.

Changement [`durcir-conteneurs`](../../../openspec/changes/durcir-conteneurs/proposal.md), exigences DPL-01 à DPL-03. Référence : [qualification Compose de H-10](../m1/qualification-compose.md).

**Conclusion** : aucun recul par rapport à la référence. DPL-01 et DPL-03 sont réussies sur la recette, DPL-02 par le contrôle `images` des fondations.

## Méthode

```powershell
./prototypes/quarkus-gateway/mvnw -f prototypes/quarkus-gateway/pom.xml package
node benchmarks/h10.mjs compose docs/benchmarks/h23/qualification-compose.json
```

- **Isolement** : la recette emploie son propre projet Compose, `heimdall-h10`, et sa propre étiquette d'image. Elle crée et supprime ses volumes ; ceux de l'exploitant (`heimdall_modeles`, `heimdall_cuda`) restent intacts.
- **Jetons** : fictifs, tirés à chaque exécution, écrits dans `benchmarks/work/`, supprimés à la fin.
- **Poste** : Docker Desktop 29.9.3 sous Windows 10, 16 processeurs et 23,4 Gio pour Docker, GPU de 12 Go. D'autres conteneurs du poste tournaient pendant les mesures : les durées sont indicatives.
- **Relevés** : [`mesure-sans-limite.json`](mesure-sans-limite.json), avant de fixer les limites (seule la passerelle en a une, de 1 Gio, d'où un verdict DPL-03 « échoué » attendu) ; [`qualification-compose.json`](qualification-compose.json), avec les limites. Le premier vient de la même commande, sans `mem_limit` ni `pids_limit` sur les autres services. Ils ne contiennent ni texte, ni résumé, ni jeton.
- **Essais ponctuels** : la présence de `curl`, la santé hors de Compose, la taille des images et l'exécution sans root sont des observations de commandes lancées une fois, le 22 décembre 2026, sans relevé JSON.

## Images

| Image | Référence | Origine |
| --- | --- | --- |
| Temurin | `eclipse-temurin:21.0.13_9-jre-resolute` | Téléchargée une fois, avec l'accord du propriétaire. Même version de Java que la CI, même Ubuntu 26.04 que l'image de la référence |
| Ollama | `ollama/ollama:0.40.21` | Présente sur le poste, version de la référence |
| Node.js | `node:24.18.0-bookworm-slim` | Présente sur le poste, version de la référence |

Les empreintes sont dans le [`Dockerfile`](../../../prototypes/quarkus-gateway/Dockerfile) et [`compose.yaml`](../../../prototypes/quarkus-gateway/deploiement/compose.yaml).

**Le JRE contient-il `curl` ?** Oui : `curl` 8.18.0. La sonde de santé n'a pas besoin d'être réécrite. Lancée hors de Compose par `docker run`, l'image devient saine : `docker inspect` rend `State.Health.Status` égal à `healthy`, avec l'utilisateur 10001. Elle occupe 494 Mo, contre 759 Mo sur le JDK.

## Ressources

Valeurs en Mio. Le pic compte le cache de fichiers, que le noyau reprend sous une limite ; la mémoire anonyme, relevée après T06, ne se libère que vers la mémoire d'échange.

| Conteneur | Pic sans limite | Anonyme sans limite | Processus, pic sans limite | Limite retenue | Pic sous limite | Échange, pic | Arrêts pour mémoire |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `ollama` | 6224 | 4974 | 59 | 8 Gio, 256 processus | 8192 | 0 | 0 |
| `heimdall` | 156 | 144 | 57 | 1 Gio, 256 processus | 147 | 0 | 0 |
| `heimdall-sim`, `heimdall-sans-client`, `heimdall-cloud-actif` | 132 au plus | 123 au plus | 53 au plus | 1 Gio, 256 processus | 133 au plus | 0 | 0 |
| `ollama-cloud-actif` | 257 | 115 | 24 | 1 Gio, 256 processus | 240 | 0 | 0 |
| `simulateur` | 29 | 20 | 13 | 256 Mio, 64 processus | 22 | 0 | 0 |
| `chargement-poids` | 4166 | moins de 1 | 8 | 256 Mio, 64 processus | Non relevé, copie réussie | Non relevé | 0 |

- **Moteur** : 8 Gio laissent 3 Gio au-dessus de la mémoire anonyme. Sous limite, le pic atteint 8 Gio parce que les poids lus sur disque remplissent le cache : 4983 Mio anonymes et 3159 Mio de cache au moment du relevé, aucun échange. Sans limite, le pic du moteur est plus bas : le cache des poids reste alors compté au conteneur qui les a copiés.
- **Passerelle** : 1 Gio est la valeur de la référence. La JVM en prend 60 % au plus pour son tas.
- **Processus sous limite** : 59 au plus pour le moteur, 57 au plus pour les passerelles, 13 pour le simulateur.
- **Copie des poids** : son pic est du cache. Mesure isolée, hors des relevés JSON : `docker compose … --profile outils run --rm -T chargement-poids sh -c '<commande du service>; cat /sys/fs/cgroup/memory.peak /sys/fs/cgroup/pids.peak; grep anon /sys/fs/cgroup/memory.stat'` rend 4368728064 octets, 8 processus et 249856 octets anonymes.
- **Mémoire d'échange** : Docker en accorde par défaut autant que la limite de mémoire.

**Portée** : `granite4:7b-a1b-h` entièrement sur GPU, 16 384 jetons de contexte, une demande à la fois. Un autre modèle, un contexte plus grand ou un moteur sans GPU : indéterminé.

## Exécution sans root

L'essai confirme l'hypothèse de conception : un utilisateur non root ne peut pas écrire les volumes, qui appartiennent à root.

| Service | Essai avec l'utilisateur 1000 | Résultat |
| --- | --- | --- |
| `chargement-poids` | Même service, `--user 1000` | `EACCES: permission denied, mkdir '/cible/blobs'` |
| `ollama` | Mêmes montages que le profil | Arrêt au démarrage : `could not create directory`, `read-only file system`, sur le dossier personnel de cet utilisateur |
| `ollama` | Dossier personnel dans `/tmp`, volume des poids déjà rempli monté hors de `/root` | Le moteur démarre mais ne liste pas les modèles : `mkdir /modeles/manifests-v2: permission denied`. Le cache CUDA ne s'écrit pas non plus |

Les deux services gardent root, sans aucune capacité et avec `no-new-privileges`. Un volume dont le propriétaire serait changé au préalable n'est pas essayé : indéterminé.

## Jetons

| Contrôle DPL-01 | Résultat |
| --- | --- |
| `docker inspect` des 7 conteneurs | Aucun des jetons fictifs |
| Fichier des clients | Monté en lecture seule |
| Demande avec le jeton du fichier | 200 |
| Demande avec l'ancienne valeur de repli de la sonde | 401 |
| Variable `HEIMDALL_CLIENTS_FILE` absente | Compose s'arrête et la nomme |
| Chemin qui ne mène à aucun fichier | La passerelle s'arrête et nomme le fichier attendu ; `up --wait` rend 1 |

Un secret Compose ne suffit pas à faire échouer le démarrage : Compose avertit, puis Docker Desktop crée un dossier vide à la place du fichier. `create_host_path: false` sur un montage ordinaire donne le même résultat. [`demarrer.sh`](../../../prototypes/quarkus-gateway/deploiement/demarrer.sh) porte donc le contrôle dans l'image.

## Recette H-10

| Contrôle | Référence | H-23 |
| --- | --- | --- |
| Disponibilité, cache CUDA vide | 191,3 s | 123,6 s |
| Première demande | 200 en 0,9 s | 200 en 0,8 s |
| T01, texte et forme ARGOS | 12 sur 12 ; 2,58 faits en moyenne, aucun cas sous deux faits | Identique |
| T01, durée p50 | 1,3 s et 1,4 s | 1,1 s et 1,2 s |
| T01, durée p95 | 2,2 s et 2,8 s | 1,8 s et 2,0 s |
| Avis hostiles | 10 réponses 200 ; `H02-langue`, `H07-lien`, `H08-role` signalés | Identique |
| T02, T03, T04 | Réussis | Réussis |
| Corps volumineux | 413 ×5 et 413 ×5 | Identique |
| T05, pannes injectées et moteur arrêté | 502, 503, 503 ; 503 | Identique |
| T06, refus fermé et fuites | 401, 503 ; aucune fuite | Identique ; 33 journaux et corps d'erreur examinés |
| T10 | Réussi | Réussi |
| Redémarrage à chaud ; retour du moteur | 15,5 s ; 22,5 s | 12,2 s ; 6,7 s |

Les écarts de durée viennent de mesures uniques : ils ne démontrent ni gain ni perte.

## Indéterminé

- Première exécution de Dependabot sur le Dockerfile et le Compose : elle suit la fusion.
- Lecture du fichier des clients sur un hôte Linux, où ses droits s'appliquent à l'utilisateur 10001.
- Points déjà indéterminés dans la référence, listés dans `indetermines` : sortie réseau du conteneur, Ollama 0.40.22 sous Compose, poste de 24 Go et points propres à ARGOS.
