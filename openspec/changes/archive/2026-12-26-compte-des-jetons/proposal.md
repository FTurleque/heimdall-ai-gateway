# Proposal

## Why

[Existant vérifié] Pour un profil `EMBEDDED`, la passerelle compte un jeton par octet de l'instruction que porte le runtime (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/domain/GenerationRoute.java`, `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/ollama/OllamaAdapter.java`). Cette borne est sûre, mais très haute pour un long texte.

[Existant vérifié] Avec le contexte publié de Brainiac `0.1.0`, elle refuse toute demande : 8 066 octets d'instruction, 1 536 jetons de sortie et 64 de gabarit font 9 666, pour un contexte de 8 192. Le moteur compte de 1 720 à 1 761 jetons pour l'instruction et la demande (`docs/benchmarks/h39/rapport.md`).

[Décision] Le 26 décembre 2026, le propriétaire demande de cadrer un autre compte des jetons de l'instruction (R-18). Aucun code ne s'écrit avant son accord sur ce changement.

## What Changes

- Compter l'instruction d'un profil `EMBEDDED` avec le nombre de jetons que le moteur rapporte pour elle, mesuré une fois par la passerelle.
- Garder un jeton par octet pour le texte de la demande, et pour l'instruction tant que la mesure manque.
- Répondre 503 `UNAVAILABLE`, au lieu de 422, à une demande que seule l'absence de mesure empêche d'accepter.
- Ne rien changer pour un modèle `INJECTED` ni pour les vecteurs.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `prompt-strategy` : PRS-07 renvoie à la borne d'entrée de PRS-08 ; PRS-08 et PRS-09 s'ajoutent.

`local-generation` ne change pas : GNR-06 refuse ce qui peut dépasser le contexte, et la mesure précise ce qui le peut.

## Hors périmètre

- Compter autrement le texte d'une demande : il change à chaque appel, une mesure préalable coûterait une inférence.
- Le compte d'une instruction `INJECTED` : elle est courte et réglée par HEIMDALL.
- Le statut `design` de Brainiac `0.1.0`, qui arrête le démarrage (PID-01) : il relève de Watchtower.
- Un profil dont la sortie réservée est trop courte pour le préchauffage (R-12).
- Les bornes d'un usage réel de Brainiac (H-14, H-39).

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Identité et admission, Moteur et disponibilité, Assemblage et configuration
- **Application et opérations** : JARVIS, pour un usage servi par Brainiac ; génération, flux compris, et résumé quand un profil `EMBEDDED` les sert. Les vecteurs n'ont pas d'instruction
- **Effets coûteux à inverser** : aucun ; ni contrat, ni stockage, ni processus ne s'ajoute
- **Contrats et clients** : aucun champ ni code nouveau ; 503 `UNAVAILABLE` existe dans `docs/api/heimdall.yaml`
- **ADR** : aucun nouveau proposé. ARCH-005 (accepté) interdit d'envoyer une option à un profil `EMBEDDED` : la mesure n'en envoie pas. ARCH-008 (accepté) garde une inférence à la fois : la mesure prend la place active. ARCH-011 (accepté) lie le profil au condensé de son runtime
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-43. Dépend de H-35 et H-39 (livrés) ; utile avant un usage de H-14 sur Brainiac
- **Documentation durable** : `docs/architecture/diagrams/prompt-strategy.md`, `docs/etude/exploitation.md`, `docs/architecture/risks/register.md`
