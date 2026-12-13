# Contrôles

Aucun contrôle ne s'exécute en CI : H-09 reste ouvert. Les colonnes suivantes sont une cible pour cette tâche.

| Contrôle | Local | Chaque PR | Planifié | Livraison |
| --- | :---: | :---: | :---: | :---: |
| `scripts/foundation/verify` et ses tests négatifs | oui | oui | | oui |
| `node --test "benchmarks/tests/*.test.mjs"` | oui | oui | | |
| `mvn verify` : JUnit, ArchUnit, JaCoCo, SpotBugs | oui | oui | | oui |
| `mvn verify -Pmutation` : PIT sur politique et admission | oui | | oui | |
| `mvn package -Psbom` : CycloneDX | oui | | | oui |
| Gitleaks | oui | oui | | oui |
| OWASP Dependency-Check, base à jour | | | oui | oui |
| Dependabot : Maven, npm, pip, actions | | | oui | |
| Campagne sur moteur réel, runner maîtrisé | oui | | sur demande | |

Pas de SonarQube : SpotBugs, JaCoCo et PIT couvrent le prototype, et un serveur de plus ne se justifie pas à cette taille. Une analyse indisponible a le statut « indéterminé », jamais « réussi ». Aucune inférence GPU ni dépense en CI par défaut.

Les résultats obtenus sont dans l'[état du projet](../project/STATUS.md).
