# Proposal

## Why

Le propriétaire veut que JARVIS partage le moteur unique du poste à travers HEIMDALL, pour ses vecteurs comme pour sa génération de texte (demande du 25 décembre 2026, changement `moteur-unique`).

[Existant vérifié] Lecture du code de JARVIS du 25 décembre 2026 (`docs/etude/integration.md`) :

- JARVIS ignore en silence un vecteur manquant, ce qui peut décaler textes et métadonnées ;
- son `embedding_version` est une constante, enregistrée dans PostgreSQL et absente de la collection Qdrant : elle ne distingue pas deux modèles ;
- le modèle de vecteurs se règle à deux endroits indépendants, l'un pour les requêtes, l'autre pour l'indexation ;
- son lot de 32 est fictif : chaque texte part dans un appel séparé, une page entière par texte, sans borne de taille ;
- un échec de vecteur met le document en erreur, sans reprise : un refus passager de la passerelle aurait le même effet ;
- la génération « Approfondir » appelle `POST /api/generate` derrière un port, `LanguageModelClient`, précédée d'une sonde `GET /api/tags` ;
- son Compose publie le port 11434 de l'hôte et fait dépendre ses services de son moteur.

Un changement de moteur rendrait ces défauts dangereux.

[Décision] ARCH-009 (accepté) ouvre ce changement.

## What Changes

- Brancher les vecteurs de JARVIS sur HEIMDALL par une option, vers une collection Qdrant parallèle.
- Faire échouer un lot incomplet au lieu de l'ignorer.
- Comparer la signature à celle de la collection avant toute lecture ou écriture.
- Envoyer de vrais lots, bornés en nombre et en octets, et laisser en attente un document refusé par un refus passager.
- Brancher la génération « Approfondir » sur `POST /v1/generations` par une seconde option, indépendante de la première.
- Relever la charge de JARVIS à travers HEIMDALL, qu'ARCH-008 (accepté) attend pour réviser la file de 4 demandes et le quota de 600 par heure.

## Capabilities

### New Capabilities

- `jarvis-embeddings` : alimenter la recherche et la génération de JARVIS par HEIMDALL, sans toucher à sa collection initiale — préfixe d'exigence `JAR`

### Modified Capabilities

Aucune : l'opération de `local-embeddings` (VEC-01 à VEC-09) sert telle quelle, et celle de `local-generation` (GNR-01 à GNR-10) est portée par `generation-locale`. VEC-05 décrit déjà le refus attendu d'une application face à un index incompatible ; `jarvis-embeddings` le précise pour JARVIS.

## Hors périmètre

- Réécriture de la collection actuelle.
- Modèles de vision présents dans le moteur de JARVIS : aucun usage par l'application n'est relevé dans son code ; l'OCR emploie Tesseract.
- Choix du format de citation entre JARVIS et le profil Alfred : arbitrage de JARVIS et de Watchtower.
- Retrait du conteneur Ollama de JARVIS : décidé dans son dépôt, après la qualification commune de `moteur-unique`.
- Code de JARVIS dans ce dépôt : il fait l'objet d'une PR dans le sien.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Vecteurs et Génération (contrats inchangés), Déploiement (politique vectorielle, client `vectors` et `generation`), Banc de mesure ; les options vivent dans le dépôt de JARVIS
- **Application et opérations** : JARVIS ; `POST /v1/vectors` et `POST /v1/generations`
- **Effets coûteux à inverser** : l'espace vectoriel d'une collection ; la collection parallèle rend la bascule réversible. Le port 11434 de l'hôte, que JARVIS cesse de publier
- **Contrats et clients** : JARVIS, une option par opération ; contrat de `docs/api/heimdall.yaml` inchangé par ce changement
- **ADR** : ARCH-009 (accepté) ; DATA-001 (proposé), à trancher avant la bascule ; ARCH-005 (accepté) pour la consigne de la génération
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-14. Dépend de H-11 (`isolation-clients`) et H-12 (`contrat-vectoriel`), terminés, et de H-32 (`generation-locale`) pour la génération ; se coordonne avec H-33 (`moteur-unique`)
- **Documentation durable** : `docs/etude/integration.md`, `docs/benchmarks/m2/releve-partage.md` pour la charge
