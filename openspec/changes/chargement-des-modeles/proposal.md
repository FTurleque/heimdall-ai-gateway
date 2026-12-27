# Proposal

## Why

[Existant vérifié] `ModelKeeper` redemande toutes les 30 s le chargement du modèle des résumés, sans prendre la place active (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/application/ModelKeeper.java`). Sur le poste, ce modèle et Alfred ne tiennent pas ensemble : le rechargement évince Alfred pendant ses propres demandes (`docs/benchmarks/h33/rapport.md`, R-17).

[Existant vérifié] Les modèles de vecteurs et de génération se chargent dans l'échéance de leur première demande. À 30 s, la passerelle coupe, le moteur abandonne et reprend au début : quatre 504 de suite pour Alfred (R-16), huit pour les vecteurs (R-15). L'exploitant doit charger chaque modèle hors de la passerelle.

[Existant vérifié] Sous charge commune, `/health/ready` rend 200 à 4 sondes sur 142 : elle exige le modèle des résumés en mémoire, alors que le service peut le recharger.

[Décision] Le propriétaire demande le 27 décembre 2026 de préparer ce changement, à régler avant la bascule d'une application.

[Décision] ARCH-015 (accepté) ouvre ce changement.

## What Changes

- Charger le modèle d'une demande admise sous une échéance propre au chargement, que la fin de la demande n'interrompt pas.
- Garder la place active jusqu'à la fin de ce chargement.
- Prolonger le modèle des résumés seulement s'il est déjà en mémoire et si la place est libre.
- Déclarer le service prêt quand il peut servir, même si le modèle des résumés est évincé.

## Capabilities

### New Capabilities

- `model-loading` : charger et garder les modèles d'un moteur partagé, sans gêner une demande en cours — préfixe d'exigence `CHM`

### Modified Capabilities

- `local-summary` : Disponibilité, qui n'exige plus le modèle en mémoire après l'échauffement
- `service-observability` : OBS-04, dont un scénario suppose ce modèle en mémoire
- `local-embeddings`, `local-generation`, `interactive-generation` : VEC-09, GNR-08 et DLG-07, qui rendent la place d'un client qui part, chargement excepté

## Hors périmètre

- Regrouper les demandes d'un même modèle, ou changer l'ordre de service : ISO-02 fixe le tour de rôle.
- Les valeurs 4 et 600 d'ARCH-008 (accepté) : le propriétaire les garde le 27 décembre 2026.
- Le choix des modèles, leur taille et le nombre que le moteur garde.
- La répétition d'une demande par la passerelle : interdite par ARCH-002 (accepté).
- La bascule des applications : `moteur-unique` (H-33).

## Impact

- **Type et jalon** : fonctionnel et architectural, M2
- **Parties touchées** : Moteur et disponibilité, Identité et admission, Résumé, Vecteurs, Assemblage et configuration, Banc de mesure
- **Application et opérations** : ARGOS, MINOS et JARVIS ; `summary`, `vectors` et `generation`, avec la même règle
- **Effets coûteux à inverser** : aucun. Une supervision qui lit 503 comme « modèle évincé » perd ce signal
- **Contrats et clients** : aucune route, aucun champ ni code ne change ; deux descriptions de `docs/api/heimdall.yaml` changent. Aucune PR chez un client
- **ADR** : ARCH-015 (accepté) fixe la décision. ARCH-002, ARCH-007, ARCH-008 et ARCH-009 (acceptés) s'appliquent
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-44. Dépend de H-37 et de la première part de H-33 (livrés) ; précède la bascule de H-33
- **Documentation durable** : `docs/architecture/arc42/05-vue-blocs.md`, `docs/architecture/arc42/06-vue-execution.md`, `docs/architecture/arc42/08-concepts-transverses.md`, `docs/architecture/diagrams/local-summary.md`, `docs/etude/exploitation.md`
