# Proposal

## Why

L'audit du 19 décembre 2026 (commit `67ab1d2`, rapport hors dépôt) relève que le profil Compose, qualifié en H-10, peut changer sans que le dépôt change, et que ses jetons se lisent dans la configuration du conteneur.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-DEP-01 | Faible | `prototypes/quarkus-gateway/Dockerfile` part de `eclipse-temurin:21-jdk`, étiquette flottante ; Ollama et Node sont fixés à une version, sans empreinte (`deploiement/compose.yaml`) |
| AUD-DEP-02 | Faible | `.github/dependabot.yml` ne couvre ni le Dockerfile ni le Compose |
| AUD-DEP-03 | Faible | L'image embarque un JDK complet et ne déclare aucun `HEALTHCHECK` ; seule la passerelle porte une limite de mémoire ; `ollama` et `chargement-poids` tournent en root sans explication |
| AUD-SEC-06 | Faible | Les jetons des clients passent par `environment` ; celui de la sonde a une valeur de repli en clair. `docs/etude/exploitation.md` signale déjà leur lecture par `docker inspect` : le risque est connu, pas réduit |
| AUD-DEP-05 | Faible | Aucun fichier `LICENSE`, aucune licence dans `pom.xml` ni dans les `package.json` ; le dépôt est public |

[Décision] Le propriétaire retient « tous droits réservés », écrit explicitement (22 décembre 2026).

## What Changes

- Désigner chaque image par sa version et son empreinte, et surveiller celles qui peuvent monter seules.
- Exécuter la passerelle sur un JRE, avec un contrôle de santé porté par l'image.
- Borner la mémoire et le nombre de processus de chaque conteneur.
- Lire les jetons dans un fichier secret. **RUPTURE** pour l'exploitant du profil Compose : `HEIMDALL_ARGOS_TOKEN` et `HEIMDALL_PROBE_TOKEN` ne suffisent plus à le démarrer.
- Déclarer que tous les droits sont réservés.

## Capabilities

### New Capabilities

- `gateway-deployment` : garantir que le profil Compose démarre des images connues, borne ses ressources et protège ses jetons — préfixe d'exigence `DPL`

### Modified Capabilities

Aucune.

## Hors périmètre

- Profil Windows natif : ses jetons viennent de l'environnement du processus ou d'un fichier, sans `docker inspect`.
- Montée de version d'Ollama : elle change l'espace vectoriel et se qualifie à la main (DATA-001, proposé).
- Confinement des chemins de `charger-poids.mjs` (AUD-SEC-09, information sans action).
- Contrôle des licences des dépendances : à ouvrir si une diffusion est décidée.

## Impact

- **Contrats et clients** : contrat HTTP inchangé
- **ADR** : SEC-001 (accepté), DATA-001 (proposé) ; aucun nouvel ADR
- **Dépendances et licences** : JRE Temurin au lieu du JDK ; mention des droits du dépôt
- **Tâches du backlog** : H-23. Sans dépendance ; précède H-24, qui touche la recette Compose
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/architecture/arc42/07-vue-deploiement.md`
