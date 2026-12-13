# Proposal

## Why

[Question] Faut-il maintenir un service supplémentaire pour partager Ollama entre plusieurs applications ? Le partage seul fonctionne déjà en direct. Le bénéfice à démontrer est de refuser une demande, de borner l'attente et d'attribuer la consommation par client. Aucune mesure n'existe : ADR-0001 (proposé) et tout le jalon M1 attendent un arbitrage fondé sur des preuves.

## What Changes

- Figer un corpus synthétique, un prompt, un modèle et des paramètres par empreinte (H-01).
- Fournir un simulateur déterministe et un banc pilotable par une commande, sous Windows et Linux (H-02).
- Comparer Ollama direct, LiteLLM Proxy, Portkey Gateway et un prototype Java 21 Quarkus sur le même moteur, avec contrôles éliminatoires et grille pondérée (H-03).

## Capabilities

### New Capabilities
- `gateway-evaluation` : mesurer et qualifier des passerelles IA locales de façon reproductible — préfixe d'exigence `EVAL`

### Modified Capabilities

Aucune. `local-summary` reste portée par le changement `resume-local`.

## Hors périmètre

- API HEIMDALL livrable, adaptateur ARGOS, vecteurs, fournisseurs distants, interface de supervision : jalons M1 à M3.
- Acceptation d'ADR-0001 : décision du propriétaire.
- Toute modification des dépôts clients ou de leurs index.

## Impact

- **Contrats et clients** : aucun contrat modifié. Le prototype suit `docs/api/heimdall.yaml` sans le promettre.
- **ADR** : ADR-0001 et ADR-0002 (proposés) reçoivent les résultats ; leur statut ne change pas.
- **Dépendances et licences** : Ollama (MIT), LiteLLM (MIT hors répertoire `enterprise/`), Portkey Gateway (MIT), Quarkus (Apache-2.0), installés dans un espace isolé ignoré par Git.
- **Tâches du backlog** : H-01, H-02, H-03. Le changement `resume-local` y renvoie pour éviter un double suivi.
- **Documentation durable** : `docs/benchmarks/README.md`.
