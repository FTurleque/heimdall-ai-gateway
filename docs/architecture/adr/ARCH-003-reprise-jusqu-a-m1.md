---
id: ARCH-003
title: Reprise du projet jusqu'à M1
domain: architecture
rules: false
---

# Reprise du projet jusqu'à M1

## Context

[ARCH-001](ARCH-001-choix-du-moteur-de-routage.md) garde Ollama direct et demande un nouvel ADR avant M1.

Le propriétaire reprend le projet par choix assumé. Le [relevé d'usage](../../benchmarks/m1/releve-usage.md) du 14 décembre 2026 montre que seule ARGOS appelle son moteur et qu'aucun moteur ne sert deux applications : le partage n'est pas un besoin démontré.

### Critères de décision

Les critères sont ceux d'[ARCH-001](ARCH-001-choix-du-moteur-de-routage.md#critères-de-décision). La maintenance, la compatibilité avec ARGOS, la latence et la réversibilité ne sont pas notées ([rapport M0](../../benchmarks/m0/rapport-m0.md#grille-de-décision)) : le choix du propriétaire départage les options, pas un classement.

### Alternatives

Options étudiées en M0 ([rapport](../../benchmarks/m0/rapport-m0.md)).

- **Ne rien faire : garder ARCH-001** — ni identité ni attente bornée.
- **LiteLLM Proxy** — réussit les contrôles obligatoires après configuration ; 120 paquets Python, moteur non interrompu si le client abandonne.
- **Portkey Gateway** — échoue aux contrôles obligatoires : ni identité ni attente bornée dans l'édition testée.

La passerelle Quarkus étroite réussit les contrôles obligatoires. Sa limite est son coût : développement et maintenance complets.

## Decision

**Statut : Accepté (2026-12-14).** Décideur : propriétaire du projet.

Construire une passerelle Quarkus étroite jusqu'à la fin de M1 : H-04 à H-08 et H-10 du [backlog](../../etude/backlog.md). ARCH-003 remplace ARCH-001.

- **Contrat** : la demande de résumé accepte un schéma JSON facultatif, celui qu'ARGOS transmet au paramètre `format` d'Ollama. OpenAPI, standard ouvert sous licence Apache 2.0, le décrit sans coût. H-04 fixe la forme de la demande et de la réponse.
- **M2** : seul le cadrage du contrat vectoriel et de sa signature (H-12) avance en parallèle de M1, sans code de passerelle avant H-10. Le préalable du relevé de partage, inscrit dans H-11 et H-12, reste ouvert et ne bloque pas ce cadrage.

Périmètre : `prototypes/quarkus-gateway/`, le contrat `docs/api/heimdall.yaml` et l'adaptateur livré dans le dépôt d'ARGOS. Hors périmètre : M3.

## Do's and Don'ts

### Do

- Borner la taille et la profondeur du schéma JSON reçu et refuser toute référence externe : c'est une entrée non fiable.
- Mesurer une attente maximale proche de 10 s dans le total de 30 s.
- Déclarer le service prêt quand le modèle est chargé.
- Renforcer le prompt, puis rejouer les deux articles piégés.
- Livrer l'adaptateur ARGOS dans son dépôt, par une PR distincte, désactivé par défaut.

### Don't

- Accepter dans la demande un modèle, une URL, un fournisseur ou une identité.
- Écrire du code de passerelle M2 avant la fin de H-10.
- Envoyer une donnée hors de la boucle locale ou engager un appel payant.

## Consequences

### Positive

- Identité, attente bornée et attribution par client sont contrôlées au même endroit.
- ARGOS garde son schéma de tâche.

### Negative

- Un service à maintenir, sans besoin de partage démontré.
- Le schéma JSON élargit le contrat et la surface à contrôler.

### Neutral

- Ollama reste le moteur.
- [ARCH-002](ARCH-002-frontiere-entre-metier-et-inference.md), [SEC-001](SEC-001-traitement-local-et-acces-distant.md) et [DATA-001](DATA-001-compatibilite-vectorielle.md) se tranchent séparément ; l'[index](../arc42/09-decisions.md) porte leur statut.

### Risks

- **Service inutile** ([R-01](../risks/register.md#r-01)) — accepté par choix du propriétaire.
- **Réévaluation** : à H-10, aucune deuxième application ne prévoit d'utiliser la passerelle.

### Réversibilité

ARGOS garde son fournisseur direct : désactiver l'adaptateur par configuration rétablit l'appel à Ollama (T10). Le coût est l'abandon du service construit.

## Compliance and Enforcement

### Automated Enforcement

- Aucun propre à cette décision. Les règles Archgate d'ARCH-002 et de SEC-001 et les tests de la passerelle (`mvn -f prototypes/quarkus-gateway/pom.xml verify`) s'appliquent.

### Manual Enforcement

- Vérifier en revue qu'aucune tâche de code M2 ou M3 ne commence hors de ce que permet la décision.
- Preuve de réussite : T01 à T06 et T10 à H-10 ([synthèse](../../benchmarks/m1/qualification.md), avec ses points indéterminés).

## References

- Changements OpenSpec : [`resume-local`](../../../openspec/changes/archive/2026-12-18-resume-local/proposal.md), archivé · [`contrat-vectoriel`](../../../openspec/changes/archive/2026-12-23-contrat-vectoriel/proposal.md)
- Vues arc42 : [§4 Stratégie de solution](../arc42/04-strategie-solution.md) · Risque : [R-01](../risks/register.md#r-01)
- Études : [relevé d'usage](../../benchmarks/m1/releve-usage.md) · [résultats M0](../../benchmarks/m0/rapport-m0.md) · [intégration des clients](../../etude/integration.md)
- Remplace : [ARCH-001](ARCH-001-choix-du-moteur-de-routage.md) · Remplacé par : —
