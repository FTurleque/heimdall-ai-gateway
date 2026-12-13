# 4. Stratégie de solution

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-13  
> **But** : Exposer les principes, le style de décomposition et les mécanismes qui servent les objectifs qualité.

## 4.1 Principes architecturaux

| # | Principe | Conséquence concrète | Décision |
| --- | --- | --- | --- |
| 1 | Local par défaut | Aucun repli distant implicite | [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md), proposé |
| 2 | Contrat étroit | Le client n'envoie qu'un texte | [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md), proposé |
| 3 | Refus avant dépense | Identité et admission précèdent l'appel au moteur | [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md), proposé |
| 4 | Échec franc | Aucune répétition automatique | [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md), proposé |

## 4.2 Style de décomposition

Monolithe à un module Maven, en hexagonal léger : `domain` et `application` ignorent REST, Quarkus et Ollama. `ArchitectureTest` le contrôle. Un découpage en plusieurs modules attend un deuxième fournisseur ou une deuxième opération.

Ce style décrit le prototype M0. Il ne vaut pour M1 que si ARCH-001 retient la passerelle Quarkus.

## 4.3 Technologies structurantes

| Technologie | Version | Rôle architectural | Coût de sortie | Décision |
| --- | --- | --- | --- | --- |
| Ollama | 0.40.22 | Moteur d'inférence | Faible : isolé dans `OllamaAdapter` | [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md) |
| Quarkus, Java | 3.33.5, 21 | Serveur HTTP et assemblage du prototype | Moyen : limité au paquet `rest` | [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md) |

## 4.4 Mécanismes par objectif qualité

| Objectif qualité (§1.4) | Mécanisme retenu | Où c'est réalisé | Décision |
| --- | --- | --- | --- |
| Confidentialité | Adresse locale par défaut, ni proxy ni redirection, journal limité à l'alias et à l'issue | `OllamaAdapter`, `SummaryResource` | SEC-001 |
| Continuité métier | Dix codes d'erreur stables, aucune répétition | `FailureResponses`, contrat OpenAPI | ARCH-002 |
| Maîtrise de la charge | Une demande active, quatre en attente, attente et durée bornées | `AdmissionGate` | ARCH-001 |
| Simplicité d'exploitation | Un processus, aucune base | `prototypes/quarkus-gateway/` | ARCH-001 |

## 4.5 Alternatives comparées

Ollama direct, LiteLLM Proxy, Portkey Gateway et Quarkus : voir le [rapport M0](../../benchmarks/m0/rapport-m0.md).

### Traçabilité

| Élément | Preuve | Question ouverte | Risque |
| --- | --- | --- | --- |
| Décomposition | `prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ArchitectureTest.java` | — | — |
| Choix du produit | [Rapport M0](../../benchmarks/m0/rapport-m0.md) | Classement suspendu | [R-01](../risks/register.md#r-01) |
