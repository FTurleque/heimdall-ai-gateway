# 8. Concepts transverses

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-13  
> **But** : Documenter les mécanismes qui traversent tous les blocs.

Chemins relatifs à `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`. **M0** : réalisé dans le prototype. **Cible** : proposé, sans code.

## 8.1 Identité et accès

- **M0** : un jeton porteur par application. `domain/ClientPolicy.java` compare son empreinte SHA-256 et vérifie l'opération permise.
- **Limite** : aucune rotation ni révocation à chaud.
- **Décision** : [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md), proposé.

## 8.2 Sécurité

- **M0** : écoute sur la boucle locale, client HTTP sans proxy ni redirection, propriétés inconnues refusées. Le texte est une donnée : le modèle n'a accès à aucun outil.
- **Cible** : une route associe client, tâche, catégorie de données, modèle et budget. Une politique absente ou illisible refuse.
- **Limites** : le modèle suit certaines consignes parasites ([R-08](../risks/register.md#r-08)). La passerelle ne vérifie pas que le cloud d'Ollama est désactivé ([D-07](../risks/register.md#d-07)).
- **Décision** : [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md), proposé.

## 8.3 Données

- **M0** : aucun texte, jeton ou résumé n'est conservé. Les tests et les mesures utilisent un corpus synthétique.
- **Cible M2** : chaque index vectoriel porte une signature versionnée. Décision : [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé.

## 8.4 Interfaces et versionnement

- **M0** : contrat [OpenAPI](../../api/heimdall.yaml), version dans le chemin `/v1`.
- **Limite** : règle de dépréciation `Non déterminé`.

## 8.5 Erreurs

- **M0** : corps `{requestId, code}`, dix codes publiés, statuts traduits dans `rest/FailureResponses.java`. Aucun message brut du moteur.
- **Limite** : au-delà de 1 Mio, la réponse 413 n'a pas de corps ([D-06](../risks/register.md#d-06)).

## 8.6 Résilience

- **M0** : connexion au moteur 2 s, attente 2 s, durée totale 30 s. Aucune répétition ni disjoncteur. Une issue inconnue n'est pas rejouée.
- **Limite** : l'attente de 2 s est trop courte ([R-07](../risks/register.md#r-07)).

## 8.7 Configuration

- **M0** : `application.properties`, surchargé par des variables `HEIMDALL_*`, lues au démarrage. Les jetons viennent de l'environnement, jamais de Git.
- **Limite** : aucun rechargement à chaud.

## 8.8 Observabilité

- **M0** : une ligne de journal par demande, avec alias, issue et durées ; en-tête `Server-Timing`.
- **Cible** : compteurs par client, opération, issue et modèle approuvé. Ni texte ni identifiant de demande comme étiquette.

## 8.9 Persistance

`Non applicable` : la passerelle n'a ni base ni fichier de données. En M3, les budgets exigeront une réservation atomique avant envoi et une régularisation unique ; le stockage reste à choisir.

## 8.10 Messagerie

`Non applicable` : les échanges sont synchrones. La file d'attente vit en mémoire et disparaît avec le processus.

## 8.11 Performance

- **M0** : entrée limitée à 12 000 caractères et 64 Kio, contexte à 8 192 jetons, sortie à 400. Une entrée trop longue est refusée par 422, jamais tronquée en silence.
- Mesures : [rapport M0](../../benchmarks/m0/rapport-m0.md). Aucun cache.

## 8.12 Concurrence

- **M0** : `domain/AdmissionGate.java` admet une demande active et quatre en attente, servies dans l'ordre d'arrivée. Chaque demande occupe un thread virtuel, interrompu si le client part.
- **Cible M2** : une file par client, servies à tour de rôle.

## 8.13 Tests

- **M0** : tests unitaires, de contrat sur faux moteur, ArchUnit, JaCoCo, SpotBugs et PIT. Détail : [contrôles](../../developer/controles.md).
- **Limite** : aucune exécution en CI ([D-03](../risks/register.md#d-03)).

## 8.14 Déploiement et retour arrière

Voir le [chapitre 7](07-vue-deploiement.md).

### Traçabilité

| Élément | Preuve |
| --- | --- |
| Limites et délais | `prototypes/quarkus-gateway/src/main/resources/application.properties`, `application/SummarizeUseCase.java` |
| Absence de contenu journalisé | [Contrôles M0](../../benchmarks/m0/controls.json) |
