# Contrôles

GitHub Actions rejoue les commandes locales. [`controles.yml`](../../.github/workflows/controles.yml) s'exécute à chaque pull request et sur `main` ; [`planifie.yml`](../../.github/workflows/planifie.yml) s'exécute chaque semaine et à la demande ; [Dependabot](../../.github/dependabot.yml) passe chaque semaine. La colonne « Livraison » reste une cible : rien n'est livré.

| Contrôle | Local | Chaque PR | Planifié | Livraison |
| --- | :---: | :---: | :---: | :---: |
| `scripts/foundation/verify` et ses tests négatifs | oui | oui | | oui |
| `node --test "benchmarks/tests/*.test.mjs"` | oui | oui | | |
| `node --test ".claude/hooks/tests/*.test.mjs"` : [garde-fous des assistants](../../.claude/README.md), job « Fondations » | oui | oui | | |
| `mvn verify` : JUnit, ArchUnit, JaCoCo, SpotBugs | oui | oui | | oui |
| `mvn verify -Pmutation` : PIT sur politique et admission | oui | | oui | |
| `mvn package -Psbom` : CycloneDX | oui | | oui | oui |
| Gitleaks | oui | oui | | oui |
| OWASP Dependency-Check, base à jour | | | oui | oui |
| Dependabot : Maven, npm, pip, actions | | | oui | |
| Campagne sur moteur réel, runner maîtrisé | oui | | sur demande | |

Pas de serveur SonarQube : SpotBugs, JaCoCo et PIT couvrent le prototype, et un serveur de plus ne se justifie pas à cette taille. Une analyse indisponible a le statut « indéterminé », jamais « réussi ». Aucune inférence GPU ni dépense en CI par défaut.

## Contrôles de pull request

« Fondations (Windows) », « Fondations (Linux) », « Banc », « Prototype » et « Secrets ». Ces noms sont ceux qu'exige la règle de la branche `main` : renommer un job impose de modifier la règle. Aucun secret n'est lu. Gitleaks lit `.gitleaks.toml` : la seule exception écarte les `apiTagsDigest` de `docs/benchmarks/m2/signature-vectorielle.json`, condensés publics de manifestes de modèles que la règle `generic-api-key` prend pour des clés.

## Essai des défauts volontaires

Essai du 14 décembre 2026 : une PR en brouillon par contrôle, un seul défaut chacune, fermée sans fusion.

| Défaut | Contrôle en échec | Autres contrôles | Preuve |
| --- | --- | --- | --- |
| Lien Markdown cassé | Fondations (Windows et Linux) | réussis | [PR 6](https://github.com/FTurleque/heimdall-ai-gateway/pull/6) |
| Test du banc en échec | Banc | réussis | [PR 7](https://github.com/FTurleque/heimdall-ai-gateway/pull/7) |
| Test Java en échec | Prototype | réussis | [PR 8](https://github.com/FTurleque/heimdall-ai-gateway/pull/8) |
| Valeur secrète fictive | Secrets | réussis ; SonarCloud la signale aussi | [PR 9](https://github.com/FTurleque/heimdall-ai-gateway/pull/9) |

L'analyse SonarCloud, activée sur le dépôt hors de ces workflows, commente chaque PR. Elle ne fait pas partie des contrôles exigés.

## Contrôles planifiés

- OWASP Dependency-Check échoue à partir d'un score CVSS de 7, et aussi quand sa base est absente ou ne peut pas être mise à jour. Le secret `NVD_API_KEY` est nécessaire en pratique : sans lui, la base NVD refuse les téléchargements (HTTP 429) et le travail échoue.
- GitHub suspend les workflows planifiés d'un dépôt public après 60 jours sans activité. Les relancer : `gh workflow enable planifie.yml`.
- Dependabot ne propose aucune montée de version pour LiteLLM et Portkey, figés par les mesures M0. Leurs correctifs de sécurité arrivent par les mises à jour de sécurité Dependabot, activées dans les réglages du dépôt.

Les rapports sont conservés 14 jours.

Les résultats obtenus sont dans l'[état du projet](../project/STATUS.md).
