# Feuille de route de HEIMDALL

**[Étude de conception](etude/README.md)** · [Architecture](architecture/README.md) · [Backlog](etude/backlog.md) · [Recette](etude/validation.md)


**[État des jalons](project/STATUS.md)** — M1 : H-04 à H-08 et H-10 sont terminés, les quatre preuves du jalon sont réunies, avec des points indéterminés listés. M2 : H-12 est terminé ; H-11 est terminé, qualifié sur moteur simulé ; H-13 à H-15 ne sont pas lancés.

[ARCH-003](architecture/adr/ARCH-003-reprise-jusqu-a-m1.md) reprend le projet jusqu'à M1. M3 n'est pas lancé.

Les jalons sont proposés dans leur ordre de dépendance. Chaque case correspond à une preuve attendue avant de passer au jalon suivant.

## M0 — Choisir le périmètre

- [x] Comparer Ollama seul, LiteLLM, Portkey et une passerelle Quarkus sur le même scénario de résumé local. Relever dépendances, licences, coûts, mémoire au repos et latence. Preuve : [rapport M0](benchmarks/m0/rapport-m0.md) ; heures de travail et tarif d’électricité absents, non nécessaires à la décision (propriétaire, 14 décembre 2026).
- [x] Inventorier les contrats d’ARGOS, MINOS et JARVIS, notamment les modèles et dimensions des vecteurs existants. Contrats et signatures relevés dans le code ([analyse d’intégration](etude/integration.md#index-vectoriels--ce-que-le-code-permet-de-savoir)) ; le contenu des index n’est pas lu, toute bascule se qualifie sur copie.
- [x] Consigner dans un ADR le choix entre intégration, extension et développement spécifique. Aucun des trois : Ollama direct.

## M1 — Résumer un article avec Ollama

- [x] Définir le contrat OpenAPI de résumé, les erreurs, les délais et une sonde de disponibilité. Preuve : [contrat](api/heimdall.yaml) et [mesures M1](benchmarks/m1/mesures-passerelle.md).
- [x] Tester sur Windows un moteur Ollama sur le corpus synthétique. Mesurer la mémoire et le temps de réponse avec deux clients simultanés. Preuve : [mesures M1](benchmarks/m1/mesures-passerelle.md#attente-et-charge).
- [x] Simuler une panne et une saturation. Vérifier que la file est bornée, que le client reçoit une erreur explicite et qu’aucun appel externe ne part. Preuve : [qualification](benchmarks/m1/qualification.md) sur Windows et Compose ; la non-sortie réseau sous Compose reste indéterminée.
- [x] Valider avec ARGOS que la veille continue lorsque le résumé est indisponible. Preuve : [recette avec ARGOS](benchmarks/m1/recette-argos.md), ARGOS d'essai construite depuis `main` ; l'installation du porteur n'est pas essayée.

## M2 — Partager le service

- [x] Authentifier chaque application et déduire ses droits de son identité vérifiée. Tester l’isolation des quotas entre deux clients. Preuve : [`ClientPolicyTest`](../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientPolicyTest.java), [`ClientIsolationContractTest`](../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java) et [charge mixte](benchmarks/h11/rapport.md) sur moteur simulé ; charge sur moteur réel indéterminée.
- [ ] Ajouter les embeddings. Vérifier le modèle, sa révision, la dimension et la compatibilité des index avant toute bascule de MINOS ou JARVIS.
- [x] Mesurer délais, erreurs et consommation sans enregistrer le contenu des requêtes. Tester les journaux avec des secrets factices. Preuve : [compteurs comparés au banc et au journal](benchmarks/h37/rapport.md), [`MetricsContractTest`](../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MetricsContractTest.java) et [`RequestLogTest`](../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestLogTest.java) ; la consommation se lit en temps de moteur, pas en jetons.
- [ ] Servir ARGOS, MINOS et JARVIS par un seul Ollama, à travers la passerelle, avec une opération de génération pour les tâches à consigne propre. Ouvert par [ARCH-009](architecture/adr/ARCH-009-moteur-mutualise-et-generation.md).

## M3 — Autoriser des fournisseurs distants

- [ ] Commencer par un seul adaptateur distant. Exiger une autorisation explicite par client, tâche et catégorie de données.
- [ ] Tester les refus pour données confidentielles, politique absente et budget épuisé, y compris pendant une panne locale.
- [ ] Documenter le déploiement Docker Compose et le retour au fonctionnement local. Évaluer l’interface d’administration à partir des besoins observés.
