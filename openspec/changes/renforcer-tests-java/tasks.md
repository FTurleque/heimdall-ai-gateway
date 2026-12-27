# Tasks

## 1. Tests manquants

- [ ] 1.1 H-47 — Écrire `EngineLinesTest` (AUD-TST-12). Parties : Moteur et disponibilité. Fin : ligne à la borne exacte lue, ligne plus longue d'un octet refusée ; la classe figure dans `targetTests`. Preuve : le test et `MutationScopeTest`
- [ ] 1.2 H-47 — Donner une application synthétique à `InteractiveGenerationContractTest` et remplacer son `anyOf` par un code exact (AUD-TST-16). Parties : Réception HTTP. Fin : les deux classes passent dans les deux ordres. Preuve : deux exécutions, avec l'ordre des classes inversé

## 2. Périmètre et seuils

- [ ] 2.1 H-47 — Relever la mutation et la couverture de `rest` et `ollama`, sans seuil (AUD-TST-11). Parties : Contrôles et CI. Dépend de : H-45. Fin : mutants survivants lus, classes exclues nommées. Preuve : rapport du job « Mutation »
- [ ] 2.2 H-47 — Écrire les tests sans Quarkus des refus non couverts (AUD-TST-11). Parties : Réception HTTP, Moteur et disponibilité. Dépend de : 2.1. Fin : aucun mutant survivant ne supprime un refus. Preuve : rapport du job
- [ ] 2.3 H-47 — Ajouter les deux paquets à `targetClasses` et aux règles par paquet de JaCoCo, et faire contrôler les exclusions par `MutationScopeTest`. Parties : Contrôles et CI. Dépend de : 2.2. Fin : une classe absente des deux listes échoue. Preuve : `MutationScopeTest` et défaut volontaire
- [ ] 2.4 H-47 — Relever `mutationThreshold` à 90 % dans les deux modules (AUD-TST-18). Parties : Contrôles et CI, Client de référence. Dépend de : 2.3. Fin : les deux profils passent, ou la valeur retenue porte sa raison. Preuve : job « Mutation »

## 3. Clôture

- [ ] 3.1 H-47 — Mettre à jour « Périmètre de la mutation » de `docs/developer/controles.md`, avec les deux vues du design. Preuve : `verify --only=links,mermaid`
- [ ] 3.2 H-47 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=links`
- [ ] 3.3 H-47 — Exécuter `mvnw verify -Pmutation` des deux modules avec un JDK 21 et `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.
