# Proposal

## Why

[Décision] ARCH-009 (accepté) place ARGOS, MINOS et JARVIS derrière un seul Ollama natif et une passerelle native. Rien ne montre encore que ce profil tient la charge des trois.

[Existant vérifié] Aucun relevé ne combine résumés, vecteurs et générations sur un moteur réel : la charge réelle de H-37 n'a pas de vecteurs (`docs/benchmarks/h37/rapport.md`). [Existant vérifié] Le poste porte Ollama 0.40.26 ; l'équivalence de ses vecteurs avec la référence 0.40.21 est indéterminée (R-11).

Cette part de H-33 ne dépend d'aucun autre dépôt. `moteur-unique` garde la bascule des applications.

## What Changes

- Relever les moteurs du poste et comparer les vecteurs de la version installée à la référence.
- Décrire le profil de référence et son fichier des clients, un client par application avec ses seules opérations.
- Prouver le partage d'un profil de Watchtower par deux applications.
- Mesurer la charge commune de trois clients synthétiques et le coût d'un changement de modèle.
- Essayer l'accès d'un conteneur à la passerelle et au moteur.

## Capabilities

### New Capabilities

- `shared-engine` : servir plusieurs applications par un seul moteur local — préfixe d'exigence `MOT`. Ce changement en livre MOT-02, MOT-06 et MOT-07 ; `moteur-unique` y ajoute les siennes

### Modified Capabilities

Aucune.

## Hors périmètre

- La bascule d'ARGOS, de MINOS et de JARVIS, et le retrait de leurs moteurs : `moteur-unique` (H-33), `qualification-minos` (H-13), `qualification-jarvis` (H-14).
- La révision des valeurs 4 et 600 d'ARCH-008 : le relevé la documente, le propriétaire la décide.
- La modification de l'Ollama du poste ou d'un conteneur d'une application.

## Impact

- **Type et jalon** : déploiement et mesure, M2
- **Parties touchées** : Déploiement, Banc de mesure
- **Application et opérations** : ARGOS (`summary`, `generation`), MINOS (`vectors`), JARVIS (`vectors`, `generation`), représentées par des clients synthétiques
- **Effets coûteux à inverser** : aucun ; rien n'est installé dans une application
- **Contrats et clients** : `docs/api/heimdall.yaml` inchangé
- **ADR** : ARCH-005, ARCH-008, ARCH-009, ARCH-011 et SEC-001 (acceptés) s'appliquent. DATA-001 (proposé) n'est pas tranché ici
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-33, première partie. Dépend de H-32 et de H-35 (livrés)
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/architecture/arc42/07-vue-deploiement.md`, `docs/benchmarks/h33/`
