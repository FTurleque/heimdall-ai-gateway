# Fiche FURY

Ce que les agents d'une campagne doivent savoir de ce dépôt et que [ses consignes](../../CLAUDE.md) ne disent pas déjà. Commandes complètes : [contrôles](../developer/controles.md).

## Préparer un worktree

`node scripts/foundation/setup.mjs` avant tout contrôle : sans les outils épinglés, `verify` échoue. Maven demande un JDK 21 dans `JAVA_HOME`.

## Contrôles par zone

Durées relevées sur le poste le 28 décembre 2026.

| Zone | Contrôle ciblé, lancé par l'agent | Durée |
| --- | --- | --- |
| `docs/**`, `openspec/**`, `contracts/**` | `node scripts/foundation/verify.mjs` | 7 s |
| `scripts/foundation/**` | le même, puis `node --test scripts/foundation/tests/negative.test.mjs` | 50 s |
| `benchmarks/**` | `node --test "benchmarks/tests/*.test.mjs"` | 20 s |
| `.claude/**` | `node --test ".claude/hooks/tests/*.test.mjs"` | 1 s |
| `prototypes/**` | `prototypes/quarkus-gateway/mvnw -B -f prototypes/<module>/pom.xml verify` | non déterminée |

Suite complète, lancée par le pilote : tous les contrôles ci-dessus, avec `-Pmutation` sur les deux modules Maven.
Seulement dans la CI : fondations sous Linux, Dependency-Check, Gitleaks s'il manque au poste. Une exécution de pull request dure environ 23 minutes, fixées par le job « Mutation ».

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
| Recette Compose, projet `heimdall-h10` | `node benchmarks/h10.mjs`, après `mvnw package` | `docker rm --force heimdall-h10-chargement`, puis `docker compose -f prototypes/quarkus-gateway/deploiement/compose.yaml -p heimdall-h10 --profile simulateur --profile negatif --profile outils down --remove-orphans --volumes`, puis `docker image rm heimdall-gateway:h10 heimdall-gateway:h10-gardee` |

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
- Une classe Java nouvelle est mutée ou exclue avec sa raison.
