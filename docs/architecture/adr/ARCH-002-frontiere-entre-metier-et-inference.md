---
id: ARCH-002
title: Frontière entre métier et inférence
domain: architecture
rules: true
---

# Frontière entre métier et inférence

## Context

Les applications ont déjà leurs quotas et leurs règles de continuité. Les déplacer dans HEIMDALL créerait deux sources de vérité.

### Critères de décision

| Critère | Pourquoi il compte |
| --- | --- |
| Une seule source pour les règles métier | Évite deux quotas divergents |
| Étroitesse du contrat | Chaque choix offert au client est à contrôler |
| Effort côté client | Chaque application garde un adaptateur |

Toutes les options laissent les règles métier chez le client : l'étroitesse du contrat départage les passerelles, au prix d'un adaptateur par client.

### Alternatives

Options étudiées pour la décision.

- **Relais transparent du protocole fournisseur** — effort client faible, mais contrat non étroit.
- **Façade OpenAI générique** — effort client faible à moyen, mais contrat non étroit. Reste à évaluer pour les clients qui en ont réellement besoin.
- **Ne rien faire : appel direct** — aucun effort client, mais aucun contrat commun.

## Decision

**Statut : Accepté (2026-12-17).** Décideur : propriétaire du projet.

Conserver les quotas par espace chez ARGOS. Exposer des opérations étroites et versionnées, avec identité serveur et erreurs stables. Ne pas exposer une URL libre ni relayer arbitrairement le protocole fournisseur.

L'opération exposée est le résumé. Le calcul de vecteurs est proposé séparément ([DATA-001](DATA-001-compatibilite-vectorielle.md), H-12) et ne devient une opération exposée qu'avec sa propre décision.

Périmètre : le contrat [`docs/api/heimdall.yaml`](../../api/heimdall.yaml), la passerelle `prototypes/quarkus-gateway/` et l'adaptateur de chaque client. Hors périmètre : les règles métier et les quotas des applications.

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

### Risks

- **Contrat qui s'élargit à chaque besoin** — réduit par le refus des propriétés inconnues et par la relecture de toute évolution avec l'équipe cliente.
- **Réévaluation** : plusieurs clients dont le contrat étroit ne couvre pas le besoin.

### Réversibilité

Restaurer le fournisseur existant du client avec une option de configuration. Coût : aucun changement de code chez le client tant qu'il garde son fournisseur direct.

## Compliance and Enforcement

### Automated Enforcement

- Règle Archgate `contract-exposes-no-routing-choice`, bloquante : les schémas d'entrée d'OpenAPI refusent les propriétés inconnues et ne déclarent aucun choix de routage. Commande : `archgate check --verbose`.
- `ArchitectureTest` (ArchUnit) : direction des dépendances Java de la passerelle.
- `SummaryContractTest` : corps invalides et schémas hors bornes refusés sans inférence.

Les deux tests Java s'exécutent avec `mvn -f prototypes/quarkus-gateway/pom.xml verify`.

### Manual Enforcement

- Relire toute évolution du contrat avec l'équipe cliente concernée.
- Preuve de réussite : tests de contrat et mode dégradé ARGOS (T01, T03, T05, T10). T05 se prouve avec une ARGOS d'essai ([recette](../../benchmarks/m1/recette-argos.md)) ; l'installation d'ARGOS du porteur n'est pas essayée.

## References

- Changements OpenSpec : [`resume-local`](../../../openspec/changes/archive/2026-12-18-resume-local/proposal.md), archivé · [`contrat-vectoriel`](../../../openspec/changes/archive/2026-12-23-contrat-vectoriel/proposal.md)
- Vues arc42 : [§3](../arc42/03-contexte-perimetre.md) · Scénarios : [QS-06](../quality/scenarios.md#qs-06), [QS-08](../quality/scenarios.md#qs-08)
- Études : [intégration des clients](../../etude/integration.md) · [revue à la fin de M1](../../benchmarks/m1/revue-adr.md)
- Remplace : — · Remplacé par : —
