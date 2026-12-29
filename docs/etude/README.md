# HEIMDALL — Étude de conception du 13 décembre 2026

**Décision à prendre** — faut-il maintenir un service supplémentaire pour partager Ollama entre plusieurs applications ? Le partage seul est possible directement. Le premier bénéfice à démontrer est de pouvoir refuser une demande, limiter l’attente et attribuer la consommation par client sans modifier les règles métier des applications.

**Recommandation** — réaliser un essai local sur PC avec ARGOS, puis un deuxième client simulé. Mesurer Ollama direct, LiteLLM et un adaptateur Quarkus minimal sur le même poste. Qualifier Portkey sur les mêmes critères avant de l’écarter. Garder la solution la plus simple qui réussit tous les contrôles obligatoires. Suspendre le service supplémentaire si seul le partage est demandé.

| Question | Livrable |
| --- | --- |
| Que peut-on réutiliser ? | [Comparatif et preuves à réunir](comparatif.md) |
| Quels contrats changent ? | [Inventaire et migration](integration.md) |
| Comment circulent les données ? | [Dossier arc42, C4 et UML](architecture.md) |
| Quelles décisions restent ouvertes ? | [Registre ADR](../architecture/arc42/09-decisions.md) |
| Que doit implémenter le premier lot ? | [Proposition OpenSpec](../../openspec/changes/archive/2026-12-18-resume-local/proposal.md), [contrat OpenAPI](../api/heimdall.yaml) |
| Comment accepter ou refuser une solution ? | [Protocole, qualité et mesures](validation.md) |
| Où l’exécuter et comment revenir en arrière ? | [Exploitation](exploitation.md) |
| Qu'ont montré les mesures ? | [Rapport M0](../benchmarks/m0/rapport-m0.md) |
| Dans quel ordre développer ? | [Roadmap](../ROADMAP.md), [backlog](backlog.md) |

## Périmètre et niveau de preuve

Étude documentaire et lecture ciblée de code. Le [registre](../architecture/arc42/09-decisions.md) donne le statut de chaque ADR : ARCH-009 à ARCH-015 sont acceptés, DATA-001 et l'engagement de SEC-001 pour M3 restent proposés. L'[état du projet](../project/STATUS.md) dit ce qui est livré ; le reste de l'étude est proposé. Les performances sont mesurées à part, sur un seul poste, par le [banc M0](../benchmarks/README.md). Aucun essai sur NAS, audit complet des consommateurs ou engagement de coût ne découle de cette étude.

La passerelle ne possède ni documents, ni index vectoriels, ni règles de pertinence. Les opérations sur les dépôts, la recherche documentaire, la construction du contexte et les décisions métier restent dans leurs applications. Aucun fournisseur payant, déploiement réseau ou transfert de contenu réel n’est nécessaire au premier lot.
