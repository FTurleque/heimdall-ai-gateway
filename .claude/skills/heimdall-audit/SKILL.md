---
name: heimdall-audit
description: Méthode d'audit de HEIMDALL en lecture seule — dimensions à parcourir (décisions, contrat, politique locale, confidentialité, tests, banc, dépendances, CI, documentation), classes de constats prouvés et format de rapport. À utiliser pour « audite », « état de santé », « le dépôt est-il conforme ? », avant un jalon ou une PR de fond.
---

# Audit

Les audits ne modifient rien. Pour la conformité aux ADR et la cohérence documentaire, s'appuyer sur les skills du poste `adr-check` (contrôle d'un changement ou global), `adr-audit` (cohérence du registre) et `audit-application` (audit de code complet avec rapport versionné) ; ne pas les dupliquer. Un rapport n'est écrit dans le dépôt que si le porteur le demande, à l'endroit qu'il désigne.

## Dimensions

| Dimension | Source de vérité | Contrôle |
| --- | --- | --- |
| Décisions | `docs/architecture/arc42/09-decisions.md`, `docs/architecture/adr/` | `archgate check`, `verify --only=registry,rules` ; statut annoncé = statut du fichier ; aucun ADR accepté sans décision écrite |
| Contrat | `docs/api/heimdall.yaml`, `docs/api/exemples.json` | `verify --only=openapi` ; champs inconnus refusés ; schéma JSON borné, aucune référence externe |
| Politique locale | SEC-001, ARCH-003 | adresse du moteur en boucle locale ; aucun modèle, URL, fournisseur ni identité acceptés dans une demande ; aucune bascule distante |
| Confidentialité | `verify --only=privacy`, Gitleaks (CI) | aucun jeton, chemin personnel, contenu métier ni résumé dans le code, les tests, journaux et rapports |
| Prototype | `prototypes/quarkus-gateway/` | `mvn verify` (JDK 21) : JUnit, ArchUnit (ARCH-007), JaCoCo, SpotBugs ; mutation PIT sur `domain`, `application` et `watchtower` |
| Banc | `benchmarks/`, `docs/benchmarks/` | `node --test` ; mesures simulées et réelles séparées ; données absentes laissées vides |
| Dépendances | `pom.xml`, `tools/foundation/`, `.github/dependabot.yml` | versions épinglées, SBOM, OSV ; LiteLLM et Portkey figés par les mesures M0 |
| CI | `.github/workflows/` | actions épinglées par SHA, permissions minimales, noms de jobs exigés inchangés |
| Documentation | `docs/`, `openspec/` | arc42 en phase avec le code, diagrammes valides, liens, matrice de traçabilité, tâches cochées avec preuve |
| Jalons | `STATUS.md`, `backlog.md` | aucun code M2 avant la fin de H-10, rien de M3 |
| Assistants | `.claude/` | hooks testés, permissions strictes, aucun secret |

## Classes et gravité

- **Violation prouvée** : une règle, un test ou le texte d'un ADR est contredit. Gravité *bloquante*, *majeure* ou *mineure*.
- **Écart documentaire** : une documentation contredit le code ou l'état réel.
- **Risque** : plausible, non démontré ; toujours accompagné de la preuve qui manque.
- **Absence de contrôle** : un comportement important sans test ni règle.

Un constat sans preuve n'est pas un constat. Un contrôle sans règle pertinente ne prouve aucune conformité.

## Format d'un constat

`[classe][gravité] titre — fichier:ligne ou commande — preuve — correction proposée (non appliquée)`.

Terminer par : périmètre couvert et non couvert, contrôles exécutés, contrôles indéterminés (avec la raison), décisions qui reviennent au propriétaire.
