---
id: ARCH-009
title: Moteur mutualisé et opération de génération
domain: architecture
rules: false
---

# Moteur mutualisé et opération de génération

## Context

ARGOS, MINOS et JARVIS ont chacun un Ollama, de version différente ([relevé de partage](../../benchmarks/m2/releve-partage.md#3-moteur-et-modèle-actuels)). Le propriétaire veut un seul moteur sur le poste, le même pour les trois applications, joint à travers HEIMDALL (demande du 25 décembre 2026).

Faits établis, par lecture du code des trois applications le 25 décembre 2026 ([inventaire](../../etude/integration.md#usages-du-moteur-par-application)) :

- **ARGOS** : sept tâches, toutes par `POST /api/chat` avec un schéma de sortie. Trois résumés passent par `POST /v1/summaries`. Quatre tâches portent leurs propres consignes et appellent Ollama directement.
- **JARVIS** : des vecteurs de requête et d'indexation par `POST /api/embed`, et une génération par `POST /api/generate`, dont la consigne vit dans JARVIS ou dans le profil Alfred de Watchtower.
- **MINOS** : des vecteurs seulement, par `POST /api/embed`.

Le contrat de HEIMDALL couvre les résumés et les vecteurs. Une tâche qui porte sa propre consigne n'y a pas de place : [ARCH-002](ARCH-002-frontiere-entre-metier-et-inference.md) le constate pour quatre tâches d'ARGOS. Tant qu'elles gardent un chemin direct, chaque application garde son moteur.

[ARCH-003](ARCH-003-reprise-jusqu-a-m1.md) s'arrête à M1 et [ARCH-008](ARCH-008-isolation-des-applications.md) n'ouvre que H-11 : H-13 et H-14 attendent un ADR accepté.

### Critères de décision

- Un seul moteur à installer, à mettre à jour et à qualifier.
- Le contrat reste étroit : chaque choix offert au client est à contrôler.
- Les règles métier, consignes comprises, restent chez l'application qui les possède.
- Chaque application revient à son fonctionnement antérieur par configuration.

Le premier critère prime : c'est le but demandé.

### Alternatives

Analyse du 25 décembre 2026.

- **Vecteurs et résumés seulement** — contrat inchangé, mais ARGOS et JARVIS gardent un moteur pour leurs autres tâches : le but n'est pas atteint.
- **Tâches nommées, consignes dans HEIMDALL** — contrat plus étroit, mais les consignes d'ARGOS et de JARVIS deviennent une seconde source de vérité dans la passerelle, et chaque tâche nouvelle demande une livraison de HEIMDALL.
- **Relais du protocole d'Ollama** — aucun adaptateur à écrire, mais le client choisit le modèle, les options et la route : ARCH-002 l'écarte.
- **Un Ollama partagé, sans passerelle** — un seul moteur, mais ni identité, ni file par application, ni quota : une réindexation de MINOS retarde les alertes d'ARGOS sans borne.
- **HEIMDALL et Ollama en conteneurs, réseau partagé** — aucun port sur l'hôte, mais le GPU en conteneur et un réseau commun à quatre projets Compose restent à qualifier. À réexaminer si le profil natif échoue.

## Decision

**Statut : Accepté (2026-12-25).** Décideur : propriétaire du projet.

Servir ARGOS, MINOS et JARVIS par un seul Ollama, à travers HEIMDALL, et compléter ARCH-002 et ARCH-003 sur trois points.

- **Ouverture** : H-13 (`qualification-minos`), H-14 (`qualification-jarvis`), H-32 (`generation-locale`), H-33 (`moteur-unique`) et H-34 (`generation-interactive`) peuvent se lancer. M3 reste fermé.
- **Opération de génération** : `POST /v1/generations` reçoit un usage nommé, une consigne facultative, un texte et un schéma de sortie facultatif. Le serveur déclare les usages de chaque application et en déduit le modèle et ses paramètres : une application a autant d'usages que de réglages distincts. La consigne appartient à l'application, qui en reste la seule source ; HEIMDALL la transmet et ne la conserve pas. L'opération passe par la réception, l'admission, la file et le quota communs.
- **Une instruction par appel** ([ARCH-005](ARCH-005-strategie-de-prompt-des-profils.md)) : un usage de route `INJECTED` exige la consigne de l'application ; un usage de route `EMBEDDED` la refuse.
- **Suite** : H-34 ajoute à cette opération la conversation à plusieurs tours et la réponse au fil de l'eau. Il suit H-32.
- **Moteur unique** : un Ollama natif sur le PC de référence, en boucle locale, et une passerelle native sur `127.0.0.1:8085`. Une application en conteneur joint la passerelle par `host.docker.internal`. Aucune application ne porte l'adresse du moteur.
- **Profils** : un profil de Watchtower est créé une fois dans le moteur unique ; toute application peut l'employer par sa route. Watchtower en reste propriétaire (ARCH-005).
- **Droits** : un client par application, avec ses seules opérations : ARGOS `summary` et `generation`, MINOS `vectors`, JARVIS `vectors` et `generation`.
- **Retrait** : l'Ollama embarqué d'une application reste activable par configuration jusqu'à la fin de sa qualification, puis sort de son déploiement par une décision prise dans son dépôt.

Périmètre : le contrat `docs/api/heimdall.yaml`, la passerelle `prototypes/quarkus-gateway/`, son déploiement natif et l'adaptateur de chaque application. Hors périmètre : un moteur sur le NAS ou joint par le réseau local, les images et la vision, l'appel d'outils par le modèle, l'administration des modèles (téléchargement, création, déchargement), qui reste un geste de l'exploitant sur le moteur.

## Do's and Don'ts

### Do

- Déduire le modèle, le contexte, la borne de sortie et la graine de la politique du serveur.
- Borner ensemble la consigne et le texte comme le texte d'un résumé.
- Traiter la consigne comme une donnée confidentielle : jamais dans un journal, un rapport ou un test.
- Qualifier chaque application sur une copie de ses données, avec son retour par configuration (T10).
- Qualifier une version d'Ollama sur les témoins vectoriels avant de l'installer ([DATA-001](DATA-001-compatibilite-vectorielle.md), proposé).

### Don't

- Accepter dans la demande un modèle, une URL, un fournisseur, une identité, une option de génération, une image ou une durée de maintien.
- Révéler, par un refus, les usages déclarés pour une autre application.
- Relayer une route du protocole d'Ollama.
- Envoyer au moteur deux instructions système dans le même appel.
- Publier le port du moteur hors de la boucle locale.
- Retirer le moteur d'une application avant la fin de sa qualification.

## Consequences

### Positive

- Une version d'Ollama et un jeu de modèles à tenir, au lieu de trois.
- Un même modèle de vecteurs rend la même signature à MINOS et à JARVIS.
- Une application garde ses consignes et change de modèle sans code.

### Negative

- HEIMDALL devient un point de passage unique : passerelle arrêtée, aucune application n'a d'inférence.
- Le contrat gagne une opération et un champ libre, la consigne : la surface à contrôler grandit.
- Un seul traitement actif à la fois : une réindexation et une demande interactive se suivent à tour de rôle.
- Plusieurs modèles se partagent la mémoire du GPU : un changement de modèle ajoute un chargement à la demande suivante.
- Chaque application maintient un adaptateur, et MINOS comme ARGOS révisent une décision de leur dépôt.

### Neutral

- Ollama reste le moteur. Les index, le découpage et les règles métier restent chez les applications.

### Risks

- **Point de passage unique** — réduit par le mode sans IA de chaque application (T05) et par le retour par configuration (T10).
- **Consigne hostile ou démesurée** — réduit par la borne commune, le refus des champs inconnus et le choix du modèle par le serveur. La passerelle ne juge pas le contenu d'une consigne.
- **Chargements répétés de modèles** — durée `Non déterminé` ; mesurée par H-33 avant tout retrait d'un moteur embarqué.
- **Accès direct d'un conteneur au moteur natif** — `Hypothèse à valider` : un conteneur joint peut-être `host.docker.internal:11434`. Preuve nécessaire : essai de H-33.
- **Réévaluation** : une application hébergée hors du PC, un besoin d'images ou d'outils, ou une attente interactive que le tour de rôle rend inacceptable.

### Réversibilité

Chaque application rétablit son fournisseur direct par configuration tant que son moteur embarqué existe. Après retrait, le retour demande de le redéployer. Retirer l'opération de génération demande un changement de contrat et un nouvel ADR.

## Compliance and Enforcement

### Automated Enforcement

- Aucun contrôle propre à cette décision. La règle Archgate `contract-exposes-no-routing-choice` d'ARCH-002 s'applique au schéma d'entrée de la nouvelle opération. H-32 livre les tests de contrat de la génération, exécutés par `mvn -f prototypes/quarkus-gateway/pom.xml verify`.

### Manual Enforcement

- Vérifier en revue qu'aucun champ de la demande ne choisit une route, un modèle ou un paramètre de génération.
- Vérifier en revue qu'aucune consigne n'apparaît dans un journal, un rapport ou un test.
- Preuve de réussite : GNR-01 à GNR-10, MOT-01 à MOT-06, DLG-01 à DLG-08 pour H-34, et T05, T08 et T10 chez chaque application.

## References

- Changements OpenSpec : `generation-locale` (H-32) · `moteur-unique` (H-33) · `generation-interactive` (H-34) · `qualification-minos` (H-13) · `qualification-jarvis` (H-14)
- Vues arc42 : [§3 Contexte](../arc42/03-contexte-perimetre.md) · [§5 Vue des blocs](../arc42/05-vue-blocs.md) · [§7 Vue de déploiement](../arc42/07-vue-deploiement.md) · Risques : [R-01](../risks/register.md#r-01), [R-06](../risks/register.md#r-06), [R-11](../risks/register.md#r-11)
- Décisions liées : [ARCH-002](ARCH-002-frontiere-entre-metier-et-inference.md) · [ARCH-003](ARCH-003-reprise-jusqu-a-m1.md) · [ARCH-005](ARCH-005-strategie-de-prompt-des-profils.md) · [ARCH-008](ARCH-008-isolation-des-applications.md) · [SEC-001](SEC-001-traitement-local-et-acces-distant.md) · [DATA-001](DATA-001-compatibilite-vectorielle.md) (proposé)
- Études : [intégration des clients](../../etude/integration.md) · [relevé de partage](../../benchmarks/m2/releve-partage.md)
- Remplace : — · Remplacé par : —
