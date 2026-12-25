# Proposal

## Why

Le propriétaire veut un seul Ollama sur le poste, le même pour ARGOS, MINOS et JARVIS, joint à travers HEIMDALL, afin de ne tenir qu'une version et un jeu de modèles (demande du 25 décembre 2026).

[Existant vérifié] Trois moteurs coexistent : `minos-ollama` en 0.40.13, celui de JARVIS en 0.31.2 sur une image sans étiquette, et celui d'ARGOS dans son profil Compose `ia` (`docs/benchmarks/m2/releve-partage.md`, `docs/etude/integration.md`). [Existant vérifié] Le Compose de JARVIS publie le port 11434 de l'hôte, celui qu'un Ollama natif écoute. [Existant vérifié] ARGOS route trois tâches sur sept vers HEIMDALL, option désactivée par défaut.

Les opérations existent ou sont cadrées (`local-summary`, `local-embeddings`, `generation-locale`). Il manque le déploiement qui les réunit : un moteur, un client par application, un ordre de bascule et la preuve que chaque application revient en arrière.

[Décision] ARCH-009 (accepté) ouvre ce changement.

## What Changes

- Décrire et qualifier le profil de référence : un Ollama natif en boucle locale, une passerelle native, trois applications en conteneurs qui la joignent par `host.docker.internal`.
- Déclarer un client par application, avec ses seules opérations, sa file et son quota.
- Faire passer les sept tâches d'ARGOS par HEIMDALL : trois par les résumés, quatre par la génération.
- Installer une seule fois les profils de Watchtower dans le moteur unique, et les offrir à toute application par sa route.
- Qualifier ensemble les trois applications sur le moteur réel : charge mixte, changement de modèle, passerelle arrêtée, retour par configuration.
- Fixer l'ordre de retrait des moteurs embarqués, chacun décidé dans le dépôt de son application.

## Capabilities

### New Capabilities

- `shared-engine` : servir plusieurs applications par un seul moteur local, sans qu'aucune n'en dépende pour fonctionner — préfixe d'exigence `MOT`

### Modified Capabilities

Aucune. `gateway-deployment` (DPL-01 à DPL-03) décrit le profil Compose, qui reste qualifié et inchangé. `client-isolation` (ISO-01 à ISO-04) sert tel quel ; ses valeurs 4 et 600 se révisent avec la charge relevée ici, par décision du propriétaire.

## Hors périmètre

- L'opération de génération elle-même : changement `generation-locale` (H-32).
- Les vecteurs de MINOS et de JARVIS, leurs index et leur signature : changements `qualification-minos` (H-13) et `qualification-jarvis` (H-14).
- Un moteur sur le NAS, ou joint par le réseau local : `profil-nas` (H-15) et une évolution de SEC-001.
- Une passerelle et un moteur en conteneurs sur un réseau partagé : alternative écartée par ARCH-009 (accepté).
- NEXUS, ARIANE et MORPHEUS : `arbitrage-extensions` (H-18).
- L'outillage de Watchtower (création, évaluation et déchargement de modèles) : il vise le même moteur, en accès direct de l'exploitant. Watchtower reste propriétaire de ses profils (ARCH-005, accepté) ; son nom et son dépôt ne changent pas ici.
- Le code d'ARGOS dans ce dépôt : il fait l'objet d'une PR dans le sien.

## Impact

- **Type et jalon** : architectural et de déploiement, M2
- **Parties touchées** : Déploiement (profil natif, fichier des clients), Assemblage et configuration, Banc de mesure ; l'adaptateur et le Compose d'ARGOS vivent dans son dépôt
- **Application et opérations** : ARGOS (`summary`, `generation`), MINOS (`vectors`), JARVIS (`vectors`, `generation`)
- **Effets coûteux à inverser** : le retrait du moteur embarqué d'une application ; un port de l'hôte libéré par JARVIS ; la version d'Ollama, qui nomme l'espace vectoriel (R-11)
- **Contrats et clients** : aucun champ ajouté ; chaque application reçoit un jeton et une adresse de passerelle
- **ADR** : ARCH-009 (accepté) ; DATA-001 (proposé) pour la qualification d'une version du moteur ; SEC-001 et ARCH-008 (acceptés) s'appliquent. Dans les dépôts des applications : BE-0052 (proposé) et BE-0029 (accepté) d'ARGOS, BE-0089 (accepté) de MINOS sont à réviser par leur propriétaire
- **Dépendances et licences** : aucune ; les modèles requis sont ceux que les applications emploient déjà, à installer dans le moteur unique avec l'accord du propriétaire
- **Tâches du backlog** : H-33. Dépend de H-32 (`generation-locale`) ; se coordonne avec H-13 et H-14
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/etude/integration.md`, `docs/architecture/arc42/07-vue-deploiement.md`
