# Licences et répétition de la publication (H-42)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-27  
> **But** : Dire ce que contient une version publiée, sous quelles licences, et ce qui est essayé du workflow avant la première étiquette.

Changement [`publication-artefacts`](../../../openspec/changes/archive/2026-12-27-publication-artefacts/proposal.md), décision [ARCH-014](../../architecture/adr/ARCH-014-publication-des-artefacts.md). Relevé complet : [licences](licences.md).

**Conclusion** : les 122 bibliothèques Java et l'environnement Java déclarent leur licence. L'image contient aussi 140 paquets d'Ubuntu, dont beaucoup sous GPL ou LGPL ; 18 ne donnent pas de licence principale lisible par un programme et portent « Non déterminé ». Aucune version n'est publiée : la publication réelle est indéterminée.

## Rejouer le relevé

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package
mvn -f prototypes/java-client/pom.xml package
docker build --tag heimdall-gateway:h42-essai prototypes/quarkus-gateway
node scripts/publication/inventory.mjs --image=heimdall-gateway:h42-essai --sortie=docs/benchmarks/h42/licences.md
```

Le script ne télécharge rien : il lit `target/quarkus-app`, le dépôt Maven du poste et l'image, lancée sans réseau. Il échoue si un jar embarqué manque à la liste de Quarkus, ou si le contenu de l'image ne se lit pas jusqu'au bout. Les outils épinglés de `tools/foundation/` doivent être installés.

`licences.md` décrit une construction faite sur le poste, sous Windows, le 27 décembre 2026. Le workflow refait le relevé sur ce qu'il construit et joint celui-là à la version : lui seul fait foi pour une version publiée.

| Écart attendu entre les deux | Cause |
| --- | --- |
| `native-windows-x86_64` ou `native-linux-x86_64` de Brotli4j | Maven choisit la bibliothèque native du système qui construit |
| Condensé de l'image | Une construction n'est pas reproductible à l'octet près |

L'archive publiée est construite sous Linux x86-64. La lancer sous Windows n'est pas essayé : indéterminé.

## À considérer avant la première étiquette

- Diffuser l'image, c'est diffuser des composants GPL et LGPL : leurs licences posent des conditions, dont l'accès aux sources. Ce relevé ne dit pas si elles sont remplies ; ce n'est pas un avis juridique.
- L'archive et le jar du client ne contiennent aucun paquet d'Ubuntu ni environnement Java.
- Les images d'Ollama et de Node du Compose ne sont pas embarquées : chaque poste les prend chez leur éditeur.

## Répétition locale du workflow

Les scripts des étapes de [`publication.yml`](../../../.github/workflows/publication.yml) ont été extraits puis exécutés sur le poste le 27 décembre 2026, sans rien publier.

| Étape | Résultat |
| --- | --- |
| Construire l'image, attendre l'état sain sans réseau | Image saine |
| Rassembler l'archive, le jar, `LICENSE`, `licences.md` et `SHA256SUMS` | Écrits |
| Vérifier les empreintes à la réception | Acceptées |
| Un fichier modifié, ou une empreinte de transfert vide | Refusé, code 1 |
| Recharger l'image après l'avoir supprimée | Même condensé que l'image contrôlée |
| Condensé attendu différent | Refusé, code 1 |

**Indéterminé avant la première étiquette** : la lecture de l'API et des paquets par le jeton du job, l'artefact transmis entre les deux jobs, l'envoi sur `ghcr.io`, l'empreinte rendue par le registre et la création de la version GitHub.
