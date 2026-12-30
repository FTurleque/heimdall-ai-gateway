# Fiche FURY

Ce que les agents d'une campagne doivent savoir de ce dépôt et que [ses consignes](../../CLAUDE.md) ne disent pas déjà. Commandes complètes : [contrôles](../developer/controles.md).

## Préparer un worktree

`node scripts/foundation/setup.mjs` avant tout contrôle : sans les outils épinglés, `verify` échoue. Maven demande un JDK 21 dans `JAVA_HOME`.

## Contrôles par zone

Durées relevées sur le poste les 28 et 29 décembre 2026. Elles doublent quand un autre projet compile.

| Zone | Contrôle ciblé, lancé par l'agent | Durée |
| --- | --- | --- |
| `docs/**`, `openspec/**`, `contracts/**` | `node scripts/foundation/verify.mjs` | 7 s |
| `scripts/foundation/**` | le même, puis `node --test scripts/foundation/tests/negative.test.mjs` | 50 s |
| `benchmarks/**` | `node --test "benchmarks/tests/*.test.mjs"` | 20 s |
| `.claude/**` | `node --test ".claude/hooks/tests/*.test.mjs"` | 1 s |
| `prototypes/**` | `prototypes/quarkus-gateway/mvnw -B -f prototypes/<module>/pom.xml verify` | passerelle : environ 6 min |

Suite complète, lancée par le pilote : tous les contrôles ci-dessus, avec `-Pmutation` sur les deux modules Maven : 13 à 28 min pour la passerelle, 2 min 20 pour le client.
Seulement dans la CI : fondations sous Linux, Dependency-Check, Gitleaks s'il manque au poste. La durée d'une exécution de pull request est celle du job « Mutation », limité à 40 minutes.

## Relecteurs par zone

La première ligne qui correspond à un fichier l'emporte. Deux relecteurs au plus.

| Fichiers touchés | Relecteur |
| --- | --- |
| `contracts/**`, `prototypes/quarkus-gateway/src/main/**` | `heimdall-relecteur` et `heimdall-auditeur` |
| `prototypes/**`, `benchmarks/**`, `scripts/**`, `.github/**`, `docs/**`, `openspec/**` | `heimdall-relecteur` |
| autres | `fury:reviewer` |

## Ressources Docker

| Besoin | Démarrer | Arrêter et tout retirer |
| --- | --- | --- |
| Recette Compose, projet `heimdall-h10` | `node benchmarks/h10.mjs`, après `mvnw package` ; plus de 6 min avant la première demande. Ollama du poste arrêté, sinon MOT-08 échoue | `docker rm --force heimdall-h10-chargement`, puis `docker compose -f prototypes/quarkus-gateway/deploiement/compose.yaml -p heimdall-h10 --profile simulateur --profile negatif --profile outils down --remove-orphans --volumes`, puis `docker image rm heimdall-gateway:h10 heimdall-gateway:h10-gardee` |

`down` exige que `HEIMDALL_CLIENTS_FILE` et `HEIMDALL_MODELS_DIR` aient une valeur, quelle qu'elle soit. Une seule recette ou mesure sur GPU à la fois. Si le projet `heimdall-h10` existe déjà, ne pas le lancer. Les volumes `heimdall_modeles` et `heimdall_cuda` et l'image `heimdall-gateway:local` appartiennent au propriétaire.

## Skills du projet

| Travail | Skill |
| --- | --- |
| Choix des contrôles | `heimdall-verification` |
| Support d'une information | `heimdall-routage-documentaire` |
| Mesure ou recette | `heimdall-qualification-mesures` |

## Commandes qui demandent une confirmation

| Règle ou hook | À éviter | À employer |
| --- | --- | --- |
| Code en ligne | `node -e`, `python -c` | un script dans un fichier |
| `curl`, `wget`, `Invoke-WebRequest` | appel local | un script Node |
| `git tag` avec option | liste des étiquettes | `git for-each-ref refs/tags` |
| `git reset`, `git rebase` | reprise d'un commit | un nouveau commit |
| Garde des fichiers | édition de `.claude/hooks/**` et des ADR | aucune : la confirmation est voulue |

## Pièges connus

- Un seul build Maven avec mutation à la fois.
- Archiver un changement qui modifie une exigence laisse deux lignes dans [la traçabilité](TRACEABILITY.md) : les fusionner, avec tous les scénarios et toutes les preuves, puis relancer `verify`.
- Un jeton fictif est répétitif et sans aléa, pour que Gitleaks ne le prenne pas pour une clé.
- Une classe Java nouvelle est mutée ou exclue avec sa raison. PIT n'exécute pas les `@QuarkusTest` : un refus a aussi un test unitaire.
- PIT varie de quelques mutants d'une exécution à l'autre, par expiration : dater chaque chiffre publié.
- `InstructionMeter` publie un compte avant de rendre sa place : après un compte réussi, un test attend `gate.active() == 0`, il ne le lit pas une seule fois.
- `git add` avant `verify` : un fichier non indexé échappe à des contrôles.
- L'archivage déplace le dossier d'un changement : corriger les liens de `tasks.md`, de l'état du projet, du backlog et de la traçabilité.
- Une capacité OpenSpec nouvelle s'ajoute à la table des parties d'`openspec/config.yaml`.
- Une série simulée du banc remplace son relevé publié : ne la lancer que pour le publier.
- Changer `src/main` ou la version du projet change l'empreinte de la passerelle : un rapport nomme la version mesurée.
- Un jeton d'application a au moins 32 caractères, tous en ASCII visible, fictif compris.
- Ne pas lancer deux suites du banc à la fois dans un même worktree : elles écrivent les mêmes journaux.
- Avant une mesure, relever la charge du processeur. `OLLAMA_MODELS` peut désigner un dossier sans le modèle de vecteurs.
- Une erreur imprévue se provoque dans un test par un `@Alternative` de `src/test`, sans réglage invalide.
- Les manifestes Ollama récents sont sous `manifests-v2/`, pas sous `manifests/`. `OLLAMA_MODELS` peut désigner un autre dossier que celui du moteur en service.
- Les fichiers du dépôt sont en CRLF : une suppression par plage `sed` bornée par `/^$/` efface jusqu'à la fin du fichier. Relire `git diff --stat`.
- Une sonde Docker qui vise un témoin du même processus Node demande un Docker asynchrone : `spawnSync` bloque le témoin.
- Sous Compose, le premier chargement d'Alfred dépasse l'échéance de 30 s.
