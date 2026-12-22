---
paths:
  - ".github/**"
  - "scripts/**"
  - "tools/**"
---

# CI et scripts

Source de vérité : [contrôles](../../docs/developer/controles.md), [`controles.yml`](../../.github/workflows/controles.yml).

- Actions GitHub épinglées par SHA de commit, avec la version en commentaire ; permissions minimales (`contents: read`) ; aucun secret lu par les jobs de PR.
- Les noms de jobs « Fondations (Windows) », « Fondations (Linux) », « Banc », « Prototype », « Mutation », « Dépendances » et « Secrets » sont exigés sur `main` : les renommer impose de changer la règle de branche, donc une décision du porteur.
- Un script de fondation existe en `.ps1` et en `.sh` qui appellent le même `.mjs` ; garder la parité Windows et Linux. Node 24+, sans dépendance installée hors de `tools/foundation/` et `.cache/`.
- Aucune action ne télécharge un outil sans empreinte vérifiée (voir Gitleaks : version et SHA-256 épinglés).
- Les contrôles planifiés (`planifie.yml`) ne remplacent pas ceux des PR ; un contrôle indisponible est « indéterminé ».
- Un script n'écrit que dans des dossiers ignorés par Git, ou montre son `git diff` ; chaque modification se défait par `git restore`.
