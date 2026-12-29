# 4. Stratégie de solution

> **Version** : 1.10.0  
> **LastUpdate** : 2026-12-29  
> **But** : Exposer les principes, le style de décomposition et les mécanismes qui servent les objectifs qualité.

[ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) retient une passerelle Quarkus étroite jusqu'à M1 ; [ARCH-007](../adr/ARCH-007-passerelle-a-deux-operations.md) et [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md) y ajoutent les vecteurs et la génération. Ce chapitre décrit la passerelle de `prototypes/quarkus-gateway/`.

## 4.1 Principes architecturaux

| # | Principe | Conséquence concrète | Décision |
| --- | --- | --- | --- |
| 1 | Local par défaut | Aucun repli distant implicite | [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) |
| 2 | Contrat étroit | Le client envoie des contenus bornés : un texte, un lot de textes, ou une consigne avec un texte ou une conversation, et au plus un schéma JSON. Il nomme son usage, jamais un modèle, un réglage ou un fournisseur | [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md) ; [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md) |
| 3 | Refus avant dépense | Identité, validation et admission précèdent l'appel au moteur | [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) |
| 4 | Échec franc | Aucune répétition automatique | [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md) |

## 4.2 Style de décomposition

Monolithe à un module Maven, en hexagonal léger : `domain` et `application` ignorent REST, Quarkus et Ollama. `ArchitectureTest` le contrôle. Un découpage en plusieurs modules attend un deuxième fournisseur ou une opération à livrer séparément ([ARCH-007](../adr/ARCH-007-passerelle-a-deux-operations.md)). Le client de référence est un second artefact, hors de ce découpage : les deux modules ne se rejoignent que par le contrat ([ARCH-012](../adr/ARCH-012-version-et-client-de-reference.md)).

## 4.3 Technologies structurantes

| Technologie | Version | Rôle architectural | Coût de sortie | Décision |
| --- | --- | --- | --- | --- |
| Ollama | 0.40.21 dans le Compose ; [versions essayées sur le poste](../../project/STATUS.md#versions) | Moteur d'inférence | Faible : isolé dans le paquet `ollama` | [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) |
| Quarkus, Java | 3.40.2.1, 21 | Serveur HTTP et assemblage | Moyen : limité au paquet `rest` | [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) |
| Jackson YAML, SnakeYAML | 2.21.8, 2.6 | Lecture des manifestes de JARVIS Watchtower | Faible : limité au paquet `watchtower` | [ARCH-006](../adr/ARCH-006-lecture-des-manifestes-de-watchtower.md) |

## 4.4 Mécanismes par objectif qualité

| Objectif qualité (§1.4) | Mécanisme retenu | Où c'est réalisé | Décision |
| --- | --- | --- | --- |
| Confidentialité | Destination en boucle locale ou hôte nommé, cloud du moteur exigé désactivé, ni proxy ni redirection, journal limité à l'alias et à l'issue | `EngineAddress`, `EngineHttp`, `EngineModels`, `RequestIntake` | SEC-001 |
| Continuité métier | Onze codes d'erreur stables, aucune répétition | `FailureResponses`, contrat OpenAPI | ARCH-002 |
| Maîtrise de la charge | Une demande active, une file de quatre et un quota horaire par application, communs à toutes les opérations, servies à tour de rôle ; attente, durée, corps et réponse bornés ; modèle des résumés chargé à l'avance, les autres à la demande, sans annuler un chargement | `AdmissionGate`, `ClientQuota`, `ModelKeeper`, `ModelLoads` | ARCH-003, ARCH-008, ARCH-015 |
| Simplicité d'exploitation | Un processus, aucune base | `prototypes/quarkus-gateway/` | ARCH-003 |

## 4.5 Alternatives comparées

Ollama direct, LiteLLM Proxy, Portkey Gateway et Quarkus : voir le [rapport M0](../../benchmarks/m0/rapport-m0.md).

### Traçabilité

| Élément | Preuve | Question ouverte | Risque |
| --- | --- | --- | --- |
| Décomposition | `prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ArchitectureTest.java` | — | — |
| Choix du produit | [Rapport M0](../../benchmarks/m0/rapport-m0.md) | Classement suspendu, sans effet sur la décision | [R-01](../risks/register.md#r-01) |
