# Design

**Profil** : complet

## Context

[Existant vérifié] PIT n'exécute que les classes de `targetTests`, sans `@QuarkusTest` ; `MutationScopeTest` contrôle cette liste. Une classe de `rest` couverte par les seuls tests de contrat aurait donc tous ses mutants survivants. JaCoCo, lui, compte aussi les tests de contrat.

[Existant vérifié] Des tests sans Quarkus existent pour ces paquets : `RequestIntakeTest`, `ClientSettingsTest`, `GenerationSettingsTest`, `LifecycleTest`, `EngineModelsTest`, `EngineBytesTest`, `RuntimeDeadlineTest`.

## Goals / Non-Goals

**Goals:** qu'un refus retiré dans `rest` ou `ollama` fasse échouer un contrôle.

**Non-Goals:** obtenir un chiffre par des tests sans assertion utile.

## Composants et contrats

| Contrôle | Règle visée |
| --- | --- |
| JaCoCo, branches par paquet | `rest` et `ollama` ajoutés, seuil fixé sur la mesure, sans descendre sous le seuil global |
| PIT, `targetClasses` | Classes de `rest` et `ollama` que des tests sans Quarkus exercent ; les autres nommées avec leur raison |
| PIT, `mutationThreshold` | 90 % dans les deux modules, ou la valeur mesurée la plus proche avec sa raison |
| Quota des tests de contrat | Une application synthétique par classe de test |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels contrôles mesurent quels paquets ? | Contrôles et CI ; Réception HTTP ; Moteur et disponibilité | — | `docs/developer/controles.md` |
| Séquence | UML | Non applicable : la vue d'activité de la décision la remplace, comme pour tout contrôle ou script | — | — | — |
| Classes | UML | Non applicable : ni port, ni valeur du domaine, ni cas d'usage ne change | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Une classe entre-t-elle dans la mutation ? | Contrôles et CI | — | `docs/developer/controles.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port réseau, conteneur ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Quels contrôles mesurent quels paquets ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
C4Component
    title Mesure des tests — paquets et contrôles

    Container_Boundary(controles, "Contrôles et CI") {
        Component(pit, "PIT", "Maven, profil mutation", "Modifié : deux paquets de plus, seuil relevé")
        Component(jacoco, "JaCoCo", "Maven", "Modifié : seuil par paquet étendu")
        Component(scopeTest, "MutationScopeTest", "JUnit", "Modifié : exclusions nommées")
    }
    Container_Boundary(passerelle, "Passerelle") {
        Component(coeur, "domain, application, watchtower", "Java", "Existant : déjà mesurés")
        Component(rest, "rest", "Java", "Existant : ajouté à la mesure")
        Component(ollamaPackage, "ollama", "Java", "Existant : ajouté à la mesure")
    }

    Rel(pit, coeur, "Mute")
    Rel(pit, rest, "Mute les classes testées sans Quarkus")
    Rel(pit, ollamaPackage, "Mute les classes testées sans Quarkus")
    Rel(jacoco, rest, "Mesure les branches")
    Rel(jacoco, ollamaPackage, "Mesure les branches")
    Rel(scopeTest, pit, "Contrôle le périmètre")
```

JaCoCo couvre tout le paquet ; PIT, plus exigeant, n'en couvre que la part testable sans démarrer Quarkus.

### Une classe entre-t-elle dans la mutation ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
flowchart TD
    debut(["Classe de rest ou d'ollama"]) --> refus{"Porte-t-elle un refus<br/>ou une borne ?"}
    refus -->|Non| exclue(["Exclue, avec sa raison"])
    refus -->|Oui| test{"Un test sans Quarkus<br/>l'exerce-t-il ?"}
    test -->|Oui| mutee(["Mutée"])
    test -->|Non| possible{"Peut-il s'écrire ?"}
    possible -->|Oui| ecrire["Écrire le test"] --> mutee
    possible -->|Non| exclue
```

`MutationScopeTest` lit la liste des exclusions : une classe nouvelle absente des deux listes fait échouer le contrôle.

## Decisions

- **D1 — Mesurer avant de fixer un seuil.** Les paquets s'ajoutent d'abord sans exigence ; le relevé donne le seuil.
- **D2 — Exclure par une liste nommée.** Écarté : `targetClasses` réduit en silence, qui reproduirait AUD-TST-11.
- **D3 — Une application par classe de test.** Écarté : fixer l'ordre des classes, qui cache la dépendance.
- **D4 — Mécanisme.** Cherché dans PIT et JaCoCo, déjà déclarés : `excludedClasses` et les règles `PACKAGE` suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Les applications ajoutées portent des jetons fictifs, dans `prototypes/quarkus-gateway/src/test/resources/application.properties`.

## Concurrence et admission

Aucun changement. Les tests du quota gardent leurs deux demandes par heure.

## Observabilité

Le rapport de mutation publié par le job liste les paquets mesurés.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-TST-11 | Refus retiré volontairement dans une classe de `rest`, puis d'`ollama` : le contrôle échoue |
| AUD-TST-12 | `EngineLinesTest` : réponse à la borne lue, fins de ligne comprises ; un octet de plus, même réparti sur plusieurs lignes, refusé |
| AUD-TST-16 | Les deux classes passent dans les deux ordres ; aucune n'emploie `anyOf` sur un quota |
| AUD-TST-18 | `verify -Pmutation` des deux modules au seuil retenu |

## Migration Plan

Fusionner. Retour : annuler les commits. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Mutation trop longue] → H-45 la parallélise d'abord ; publier la durée du job, limitée à 40 min.
- [Seuil de 90 % hors d'atteinte avec deux paquets de plus] → garder la valeur mesurée, avec les mutants survivants lus un par un. Le seuil ne descend jamais sous 75 %.

## Open Questions

Aucune.
