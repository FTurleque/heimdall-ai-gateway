# Proposal

## Why

[Existant vérifié] Chaque application a un seul jeton, `heimdall.clients.<alias>.token`, lu au démarrage (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/rest/GatewayConfig.java`). `ClientPolicy` exige un jeton distinct par client et n'en garde que le condensé (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/domain/ClientPolicy.java`).

[Existant vérifié] Changer un jeton demande donc d'arrêter la passerelle, puis de régler l'application et la passerelle au même instant. Entre les deux, l'application reçoit 401 `UNAUTHENTICATED`. `docs/etude/exploitation.md` ne décrit aucune procédure de remplacement.

[Décision] ARCH-009 (accepté) place trois applications derrière une seule passerelle. Un arrêt pour changer le jeton de l'une interrompt les deux autres, et l'occasion de le faire se multiplie par trois.

[Décision] ARCH-010 (accepté) ouvre ce changement.

## What Changes

- Admettre, pour une application, un second jeton valide en même temps que le premier.
- Refuser un jeton que deux applications partageraient, quel que soit son rang.
- Décrire la procédure de remplacement en trois temps : ajouter, basculer, retirer.
- La configuration reste lue au démarrage : l'ajout et le retrait demandent chacun un redémarrage de la passerelle, pendant lequel elle est absente, mais aucun ne produit de 401.
- Le contrat HTTP ne change pas.

## Capabilities

### New Capabilities

- `token-rotation` : remplacer le jeton d'une application sans la couper du service — préfixe d'exigence `JET`

### Modified Capabilities

Aucune : « Autorisation » de `local-summary` garde ses codes 401 et 403 ; `token-rotation` décrit combien de jetons désignent une même application.

## Hors périmètre

- Le rechargement de la configuration sans arrêt : il poserait la question des demandes en cours et d'une politique à moitié lue ; à décider à part.
- Une date d'expiration des jetons, une révocation à distance, un jeton à usage unique.
- La façon dont l'application garde son jeton.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Identité et admission, Assemblage et configuration, Déploiement
- **Application et opérations** : ARGOS, MINOS et JARVIS ; les trois opérations, sans écart, puisque l'autorisation précède chacune
- **Effets coûteux à inverser** : aucun ; une clé facultative s'ajoute
- **Contrats et clients** : `docs/api/heimdall.yaml` inchangé
- **ADR** : ARCH-010 (accepté) ouvre ce travail. SEC-001 (accepté pour M1) et ARCH-008 (accepté) sont respectés : un jeton désigne toujours une seule application
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-40. Dépend de H-05 (livré) ; utile avant la mise en service du moteur unique (H-33)
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/architecture/arc42/08-concepts-transverses.md`
