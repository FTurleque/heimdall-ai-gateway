---
id: ARCH-002
title: Frontière entre métier et inférence
domain: architecture
rules: true
---

# Frontière entre métier et inférence

## Context

Les applications ont déjà leurs quotas et leurs règles de continuité. Les déplacer dans HEIMDALL créerait deux sources de vérité.

**Critères de décision**

| Critère | Pourquoi il compte |
| --- | --- |
| Une seule source pour les règles métier | Évite deux quotas divergents |
| Étroitesse du contrat | Chaque choix offert au client est à contrôler |
| Effort côté client | Chaque application garde un adaptateur |

**Options envisagées**

| Option | Règles métier chez le client | Contrat étroit | Effort client |
| --- | --- | --- | --- |
| Relais transparent du protocole fournisseur | oui | non | faible |
| Façade OpenAI générique | oui | non | faible à moyen |
| Opération métier étroite et versionnée | oui | oui | un adaptateur |
| Ne rien faire : appel direct | oui | sans objet | aucun |

## Decision

**Statut : Proposé (2026-12-13).** Décideur : propriétaire du projet.

Conserver les quotas par espace chez ARGOS. Exposer des opérations étroites et versionnées, avec identité serveur et erreurs stables. L'opération exposée est le résumé ; le calcul de vecteurs est proposé séparément ([DATA-001](DATA-001-compatibilite-vectorielle.md), H-12) et ne devient une opération exposée qu'avec sa propre décision. Ne pas exposer une URL libre ni relayer arbitrairement le protocole fournisseur.

## Do's and Don'ts

### Do

- Déduire le client du jeton et la route de la politique serveur.
- Refuser toute propriété inconnue du corps.
- Accepter un schéma de sortie du client seulement dans le sous-ensemble fermé et borné du contrat : aucune référence, 4 096 octets, cinq niveaux.

### Don't

- Accepter dans la demande un modèle, une URL, un fournisseur ou une identité.
- Faire dépendre le domaine du protocole ou du SDK d'un fournisseur.

## Consequences

### Positive

- Le moteur ou le modèle change sans modifier les clients.

### Negative

- Chaque client maintient un adaptateur.
- Le schéma JSON facultatif d'ARGOS élargit le contrat ([ARCH-003](ARCH-003-reprise-jusqu-a-m1.md)).
- Une application dont certaines tâches ont leurs propres consignes garde un chemin direct pour elles : quatre tâches sur sept pour ARGOS.

### Neutral

- Une façade OpenAI générique reste à évaluer pour les clients qui en ont réellement besoin.
- Retour arrière : restaurer le fournisseur existant du client avec une option de configuration.

## Compliance and Enforcement

### Automated Enforcement

- Règle `contract-exposes-no-routing-choice` (avertissement) : les schémas d'entrée d'OpenAPI refusent les propriétés inconnues et ne déclarent aucun choix de routage.
- `ArchitectureTest` (ArchUnit) contrôle la direction des dépendances Java du prototype.

### Manual Enforcement

- Relire toute évolution du contrat avec l'équipe cliente concernée.

### Validation de la décision

- Acceptation : tests de contrat et mode dégradé ARGOS (T01, T03, T05, T10). T05 se prouve avec une ARGOS d'essai ([recette](../../benchmarks/m1/recette-argos.md)) ; l'installation d'ARGOS du porteur n'est pas essayée.
- Remise en cause : plusieurs clients dont le contrat étroit ne couvre pas le besoin.

## References

- [Contrat proposé](../../api/heimdall.yaml) · [Intégration des clients](../../etude/integration.md) · Changement OpenSpec `contrat-vectoriel`
- Vue : [§3](../arc42/03-contexte-perimetre.md) · Scénarios : [QS-06](../quality/scenarios.md#qs-06), [QS-08](../quality/scenarios.md#qs-08)
- Remplace : — · Remplacé par : —
