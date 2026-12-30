# Proposal

## Why

[Existant vérifié] Depuis un conteneur Docker Desktop, `host.docker.internal` atteint un Ollama qui n'écoute que sur `127.0.0.1` : une inférence sans jeton y est servie (`docs/benchmarks/h33/rapport.md`, « Accès depuis un conteneur »). Un appel direct échappe aux droits, à la file et aux quotas, et peut évincer un modèle en cours d'emploi (R-19).

[Existant vérifié] L'Ollama du poste, sur son port 11434, répond de même à un conteneur ; l'essai n'y demande que la version (`docs/benchmarks/h53/rapport.md`).

[Existant vérifié] `moteur-unique` (H-33) retire l'adresse du moteur de la configuration des applications. Rien n'empêche une application de l'appeler encore.

[Décision] Le propriétaire tolère cet accès le 27 décembre 2026, sous suivi, et demande le même jour de cadrer sa fermeture. R-19 en fixe l'échéance : avant la bascule de la première application.

## What Changes

- Comparer par un essai les moyens de rendre le moteur inaccessible aux conteneurs des applications.
- Proposer un ADR qui choisit ce moyen ; le propriétaire décide.
- Appliquer le moyen retenu au déploiement de référence, avec son contrôle et son retour.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `shared-engine` : moteur hors de portée des applications (MOT-08, ajoutée)

## Hors périmètre

- La bascule des applications et le retrait de leurs moteurs : `moteur-unique` (H-33).
- Un processus du poste lancé par le propriétaire : il a les droits du propriétaire et peut toujours atteindre la boucle locale.
- Une authentification dans Ollama, qui n'en offre pas pour son API locale à la connaissance du projet ; la tâche 1.1 le vérifie dans sa documentation.

## Impact

- **Type et jalon** : architectural, M2
- **Parties touchées** : Déploiement, Banc de mesure
- **Application et opérations** : ARGOS, MINOS et JARVIS, exécutées en conteneur ; `summary`, `vectors` et `generation`
- **Effets coûteux à inverser** : l'emplacement du moteur, s'il passe en conteneur : poids à copier, GPU à partager, mesures à rejouer
- **Contrats et clients** : aucun ; les applications joignent déjà la passerelle
- **ADR** : un nouvel ADR est nécessaire, à rédiger au statut proposé, avec la topologie réseau de `non-sortie-reseau` (H-54). ARCH-009 et SEC-001 (acceptés) s'appliquent. ARCH-009 retient un Ollama et une passerelle natifs : l'option A en change un point, que l'ADR proposé doit nommer. MOT-08 suppose aussi l'arrêt de l'Ollama natif, geste du propriétaire
- **Dépendances et licences** : aucune avant la décision
- **Tâches du backlog** : H-53. Dépend de H-33, première part (livrée) ; précède la tâche 4.1 de `moteur-unique`
- **Documentation durable** : `docs/architecture/arc42/07-vue-deploiement.md`, `docs/etude/exploitation.md`, `docs/architecture/risks/register.md`
