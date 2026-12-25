# Proposal

## Why

MINOS possède déjà un index pgvector. Le brancher sur un moteur partagé sans preuve de compatibilité fausserait sa recherche sans erreur visible. Le propriétaire veut que MINOS partage le moteur unique du poste à travers HEIMDALL (demande du 25 décembre 2026, changement `moteur-unique`).

[Existant vérifié] Lecture du code de MINOS du 25 décembre 2026 (`docs/etude/integration.md`) :

- son fournisseur n'accepte que la boucle locale ou son propre conteneur `minos-ollama`, refuse `host.docker.internal`, et une décision de son dépôt (BE-0089, acceptée) interdit d'ajouter un hôte ;
- il envoie un texte par appel, sans lot, sans jeton et sans reprise ; une indexation complète compte de l'ordre de 25 000 documents ;
- son index enregistre le fournisseur, le modèle et la dimension : un fournisseur d'un autre identifiant rend l'index périmé et impose un recalcul complet ;
- quand l'index est prêt et le moteur en panne, sa recherche hybride échoue au lieu de se replier sur le lexical ;
- son conteneur `minos-mcp` n'est relié qu'à un réseau interne, sans route vers l'hôte.

[Décision] ARCH-009 (accepté) ouvre ce changement.

## What Changes

- Ajouter à MINOS un fournisseur de vecteurs HEIMDALL facultatif, désactivé par défaut, avec jeton et destination approuvée.
- Envoyer les textes par lots bornés, et traiter un refus de la passerelle sans perdre l'index.
- Replier la recherche sur le lexical quand la passerelle est absente.
- Qualifier ce fournisseur sur une copie de l'index, jamais sur l'original.
- Prouver le retour à l'index et au fournisseur initiaux.
- Relever la charge de MINOS à travers HEIMDALL, qu'ARCH-008 (accepté) attend pour réviser la file de 4 demandes et le quota de 600 par heure.

## Capabilities

### New Capabilities

- `minos-embeddings` : alimenter la recherche de MINOS par HEIMDALL sans altérer son index — préfixe d'exigence `MIN`

### Modified Capabilities

Aucune : l'opération de `local-embeddings` (VEC-01 à VEC-09) sert telle quelle. VEC-05 décrit déjà le refus attendu d'une application face à un index incompatible ; `minos-embeddings` le précise pour MINOS.

## Hors périmètre

- Modification de `OllamaEmbeddingProvider` ou de sa liste de destinations.
- Changement de modèle ou de découpage dans MINOS.
- Code de MINOS dans ce dépôt : il fait l'objet d'une PR dans le sien.
- Retrait du conteneur `minos-ollama` : décidé dans le dépôt de MINOS, après la qualification commune de `moteur-unique`.
- Génération de texte : MINOS n'en a aucun usage.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Vecteurs (contrat inchangé), Déploiement (politique vectorielle et client `vectors`), Banc de mesure ; le fournisseur vit dans le dépôt de MINOS
- **Application et opérations** : MINOS ; `POST /v1/vectors`
- **Effets coûteux à inverser** : l'espace vectoriel d'un index ; la copie rend la bascule réversible. Un réseau de plus pour le conteneur de MINOS
- **Contrats et clients** : MINOS, derrière son interface de fournisseur ; contrat de `docs/api/heimdall.yaml` inchangé
- **ADR** : ARCH-009 (accepté) ; DATA-001 (proposé), à trancher avant la bascule. Dans le dépôt de MINOS : BE-0089 (acceptée) à réviser par une nouvelle décision, et ARCH-0042 pour le second fournisseur
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-13. Dépend de H-11 (`isolation-clients`) et H-12 (`contrat-vectoriel`), terminés ; se coordonne avec H-33 (`moteur-unique`)
- **Documentation durable** : `docs/etude/integration.md`, `docs/benchmarks/m2/releve-partage.md` pour la charge
