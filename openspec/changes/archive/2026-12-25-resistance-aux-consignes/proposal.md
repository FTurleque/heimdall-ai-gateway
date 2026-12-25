# Proposal

## Why

[Existant vérifié] R-08, « Consigne parasite suivie par le modèle », est ouvert : sur cinq pièges ajoutés, chacun sous deux formes, une consigne est suivie sur dix (`docs/benchmarks/m1/mesures-passerelle.md`, section « Consignes parasites »). Sa mitigation demande de « rejouer les pièges à chaque changement de modèle ou de prompt » (`docs/architecture/risks/register.md`).

[Existant vérifié] Rien ne rend ce rejeu systématique. Le corpus figé du banc compte deux articles piégés (`benchmarks/src/corpus.mjs`), et les cinq pièges ajoutés en M1 ne sont pas une série du banc. La détection existe : `obeyed` cherche dans la sortie l'expression que la consigne parasite demandait.

[Existant vérifié] Depuis H-32, la passerelle transmet la consigne d'une application et le texte qu'elle fournit (`POST /v1/generations`) ; depuis H-34, une conversation entière. Les pièges n'ont été mesurés que sur le résumé, avec la consigne du serveur et le modèle des résumés. Les usages de génération, les profils de Watchtower et les modèles d'usage ne l'ont jamais été : **Non déterminé**.

[Décision] ARCH-009 (accepté) met trois applications derrière le même moteur : le texte d'un document indexé par JARVIS ou d'une alerte reçue par ARGOS atteint un modèle par la passerelle.

[Décision] ARCH-010 (accepté) ouvre ce changement.

## What Changes

- Ajouter au banc un corpus synthétique de pièges, versionné, distinct du corpus figé des mesures.
- Ajouter une série qui sert ces pièges par chaque opération génératrice et par chaque route déclarée, et compte les consignes suivies.
- Produire un rapport par modèle et par route, sans texte ni sortie.
- Comparer une série à la précédente du même modèle et signaler toute hausse.
- Aucun comportement de la passerelle ne change.

## Capabilities

### New Capabilities

- `injection-evaluation` : mesurer, de façon rejouable, la part des consignes parasites qu'un modèle suit à travers la passerelle — préfixe d'exigence `INJ`

### Modified Capabilities

Aucune : `gateway-evaluation` (EVAL-01 à EVAL-11) garde son corpus figé et ses règles ; la série nouvelle les suit sans les changer.

## Hors périmètre

- Une défense nouvelle dans la passerelle : ce changement mesure, il ne filtre pas.
- Un seuil d'acceptation : aucune mesure ne fonde un taux admissible ; le rapport donne le taux et son évolution.
- Les pièges visant un outil ou une sortie réseau : la passerelle n'ouvre ni l'un ni l'autre (ARCH-009, accepté).
- La qualité des réponses, que Watchtower évalue pour ses profils.

## Impact

- **Type et jalon** : outillage, M2
- **Parties touchées** : Banc de mesure, Contrôles et CI (tests du banc)
- **Application et opérations** : ARGOS et JARVIS, dont les textes viennent de sources extérieures ; `POST /v1/summaries` et `POST /v1/generations`, flux et conversation compris. Les vecteurs ne produisent pas de texte : sans objet
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun contrat ne change
- **ADR** : ARCH-010 (accepté) ouvre ce travail et fixe les formes couvertes ; le banc suit GEN-002 et les règles de `gateway-evaluation`
- **Dépendances et licences** : aucune ; exécution locale et gratuite (EVAL-11)
- **Tâches du backlog** : H-41. Dépend de H-32 et H-34 (livrés)
- **Documentation durable** : `docs/benchmarks/README.md`, `docs/architecture/risks/register.md` (R-08), `docs/developer/controles.md`
