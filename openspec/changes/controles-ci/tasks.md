# Tasks

## 1. Pull requests

- [x] 1.1 H-09 — Écrire `.github/workflows/controles.yml`. Fin : fondations sous Windows et Linux, banc, `mvn verify` et Gitleaks réussissent. Preuve : [exécution](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/49180997917)
- [x] 1.2 H-09 — Provoquer un défaut par contrôle sur une branche dédiée. Dépend de : 1.1. Fin : chaque défaut est détecté par le contrôle visé. Preuve : tableau des exécutions dans `docs/developer/controles.md`
- [x] 1.3 H-09 — **(manuelle, propriétaire)** Rendre les contrôles obligatoires sur `main`. Dépend de : 1.2. Preuve : règle « main : contrôles obligatoires », active

## 2. Contrôles planifiés

- [x] 2.1 H-09 — Écrire `.github/workflows/planifie.yml`. Fin : PIT, SBOM et OWASP Dependency-Check produisent un rapport ; une base absente fait échouer le travail. Preuve : [exécution](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/49364406905), trois rapports ; base indisponible vue en échec (HTTP 429) avant la clé
- [ ] 2.2 H-09 — Configurer `.github/dependabot.yml`. Fin : quatre écosystèmes reconnus. Preuve : journal de Dependabot

## 3. Clôture

- [ ] 3.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 3.2 Reporter les informations durables du design dans `docs/developer/controles.md`. Preuve : page mise à jour
- [ ] 3.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.
