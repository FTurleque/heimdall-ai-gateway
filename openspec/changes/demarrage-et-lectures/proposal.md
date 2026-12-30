# Proposal

## Why

[Existant vérifié] Deux relevés laissent une question ouverte.

| Relevé | Valeurs | Source |
| --- | --- | --- |
| Démarrage sous Compose, volumes neufs, H-49 | 374,7 s puis 358,3 s | `docs/benchmarks/h49/rapport.md` |
| Même démarrage, H-29 puis H-44 | 192,2 s puis 149,1 s | `docs/benchmarks/h29/`, `docs/benchmarks/h44/` |
| Démarrage à chaud, H-49 | 26,5 s | `docs/benchmarks/h49/rapport.md` |
| Lectures avant une génération, sans profil | trois, 57 ms en médiane | `docs/benchmarks/h50/rapport.md` |
| Lectures avant une génération, avec profil | cinq, 196 ms en médiane | `docs/benchmarks/h50/rapport.md` |

La cause du démarrage lent est non déterminée. Un chargement ou un échauffement qui dépasse `heimdall.engine.load-timeout` (5 min) échoue ; H-49 en a relevé jusqu'à 190 s.

Les lectures se font une par une, place active tenue. Presque toutes protègent une exigence : le design dit laquelle.

## What Changes

- Départager les causes possibles du démarrage lent par des essais croisés, puis proposer une suite au propriétaire.
- Grouper les lectures indépendantes d'une même demande au lieu de les enchaîner.
- Garder la longueur de l'instruction d'un runtime tant que son condensé, relu à chaque demande, reste égal : une lecture de moins par génération avec profil.
- Laisser à chaque demande la lecture du cloud, du condensé, de la version et des modèles en mémoire.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `shared-engine` : ajoute MOT-09, vérifications du moteur conclues avant l'envoi.

## Hors périmètre

- Une durée de validité pour le condensé, la version ou l'état du cloud : elle affaiblit une exigence acceptée (design, D3).
- Corriger la cause du démarrage : la correction dépend de l'étude et de la réponse du propriétaire.
- Changer la version d'Ollama, le modèle, les limites de mémoire ou les volumes de l'exploitant.

## Impact

- **Type et jalon** : étude et performance, M2
- **Parties touchées** : Moteur et disponibilité, Génération, Vecteurs, Résumé, Banc de mesure
- **Application et opérations** : ARGOS, MINOS et JARVIS ; résumé, vecteurs et génération. Le gain le plus attendu porte sur une génération avec profil
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun changement du contrat HTTP ; corps envoyés au moteur identiques
- **ADR** : aucun nouveau. SEC-001, ARCH-010, ARCH-011 et ARCH-015 (acceptés) restent respectés. DATA-001 est proposé
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-56. Dépend de H-49, H-50 et H-57
- **Documentation durable** : `docs/benchmarks/h56/`, arc42 §5, §6 et §8, `docs/architecture/diagrams/local-generation.md`, `docs/architecture/diagrams/prompt-strategy.md`
