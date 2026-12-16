# 8. Concepts transverses

> **Version** : 1.4.0  
> **LastUpdate** : 2026-12-17  
> **But** : Documenter les mécanismes qui traversent tous les blocs.

Chemins relatifs à `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`. **Réalisé** : présent dans la passerelle. **Cible** : proposé, sans code.

## 8.1 Identité et accès

- **Réalisé** : un jeton porteur par application. `domain/ClientPolicy.java` compare son empreinte SHA-256 et vérifie l'opération permise.
- **Limite** : aucune rotation ni révocation à chaud.
- **Décision** : [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md).

## 8.2 Sécurité

- **Réalisé** : écoute sur la boucle locale, client HTTP sans proxy ni redirection, propriétés inconnues refusées. `ollama/EngineAddress.java` n'accepte qu'une destination en boucle locale ou un hôte nommé par l'exploitant, et aucun modèle cloud. Aucun texte ne part vers un moteur qui ne déclare pas son cloud désactivé.
- **Réalisé** : le schéma de réponse est une entrée non fiable, limitée à une liste fermée de mots-clés, 4 096 octets et 5 niveaux (`domain/OutputSchema.java`, taille en octets dans `rest/SummaryResource.java`). Le texte est balisé, ses balises sont neutralisées, et le modèle n'a accès à aucun outil.
- **Cible** : une route associe client, tâche, catégorie de données, modèle et budget. Une politique absente ou illisible refuse.
- **Réalisé** : l'instruction de l'opération de résumé part dans un message `system`, vers un modèle de base sans instruction intégrée.
- **Cible** : chaque profil de JARVIS Watchtower déclare `prompt_strategy`. Un profil `EMBEDDED` reçoit un appel sans instruction ni option de génération, borné par le contexte que déclare son manifeste. Un modèle de base reçoit la seule instruction de HEIMDALL ; un profil `INJECTED` publié, la seule instruction de référence de Watchtower. Une stratégie absente, ou leur cumul, est refusée avant inférence. Décision : [ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md), accepté.
- **Limites** : le modèle peut suivre une consigne parasite ([R-08](../risks/register.md#r-08)). Le cloud désactivé est la déclaration du moteur, pas une barrière réseau.
- **Décision** : [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) ; son engagement pour M3 reste proposé.

## 8.3 Données

- **Réalisé** : aucun texte, jeton ou résumé n'est conservé. Les tests et les mesures utilisent un corpus synthétique.
- **Cible M2** : chaque index vectoriel porte une signature versionnée, comparée avant toute lecture et toute écriture. La version de référence du moteur en fait partie : deux versions d'Ollama peuvent produire des espaces différents pour les mêmes poids ([mesure](../../benchmarks/m2/signature-vectorielle.md)). Décision : [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé.
- **Cible M2** : un vecteur est traité comme le texte dont il vient ; il n'entre ni dans un journal ni dans un rapport.

## 8.4 Interfaces et versionnement

- **Réalisé** : contrat [OpenAPI](../../api/heimdall.yaml), version dans le chemin `/v1`. La réponse porte `summary`, ou `output` quand la demande porte `responseSchema`.
- **Cible M2** : `POST /v1/vectors`, décrite dans le même contrat et non réalisée. Ses schémas portent le préfixe `Vector` ; les codes d'erreur sont communs aux deux opérations.
- **Limite** : règle de dépréciation `Non déterminé`.

## 8.5 Erreurs

- **Réalisé** : corps `{requestId, code}`, dix codes publiés, statuts traduits dans `rest/FailureResponses.java`. Aucun message brut du moteur.
- **Cible M2** : mêmes codes pour les vecteurs ; `CONTEXT_LIMIT` ajoute `textIndex`, la position du texte trop long.
- **Limite** : un envoi fragmenté de plus de 1 Mio reçoit 413 sans corps, et la coupure peut faire perdre cette réponse ([D-06](../risks/register.md#d-06)).

## 8.6 Résilience

- **Réalisé** : connexion au moteur 2 s, attente 10 s, durée totale 30 s. Aucune répétition ni disjoncteur. Une issue inconnue n'est pas rejouée. Le chargement du modèle, hors demande, accorde 5 min et se répète toutes les 30 s.

## 8.7 Configuration

- **Réalisé** : `application.properties`, surchargé par des variables `HEIMDALL_*`, lues au démarrage : moteur, hôtes permis, modèle, instruction, gabarit du message, contexte, maintien, attentes. Les clients et leurs jetons viennent d'une source protégée hors du dépôt, fichier ou environnement, jamais de Git.
- **Limite** : aucun rechargement à chaud.

## 8.8 Observabilité

- **Réalisé** : une ligne de journal par demande, avec alias, issue et durées ; en-tête `Server-Timing` ; une ligne quand le chargement du modèle change d'état.
- **Cible** : compteurs par client, opération, issue et modèle approuvé. Ni texte ni identifiant de demande comme étiquette.

## 8.9 Persistance

`Non applicable` : la passerelle n'a ni base ni fichier de données. En M3, les budgets exigeront une réservation atomique avant envoi et une régularisation unique ; le stockage reste à choisir.

## 8.10 Messagerie

`Non applicable` : les échanges sont synchrones. La file d'attente vit en mémoire et disparaît avec le processus.

## 8.11 Performance

- **Réalisé** : entrée limitée à 12 000 caractères et 64 Kio, contexte à 16 384 jetons, sortie à 400, réponse du moteur à 1 Mio. Un texte de plus de 12 000 caractères est refusé par 400, un texte dont la borne en octets dépasse le contexte par 422 ; rien n'est tronqué en silence. Le modèle reste chargé tant que la passerelle tourne ([R-10](../risks/register.md#r-10)).
- Mesures : [mesures M1](../../benchmarks/m1/mesures-passerelle.md), [rapport M0](../../benchmarks/m0/rapport-m0.md). Aucun cache.

## 8.12 Concurrence

- **Réalisé** : `domain/AdmissionGate.java` admet une demande active et quatre en attente, servies dans l'ordre d'arrivée. Chaque demande occupe un thread virtuel, interrompu si le client part. `application/ModelKeeper.java` tient un thread virtuel distinct, hors de l'admission.
- **Cible M2** : une file par client, servies à tour de rôle.

## 8.13 Tests

- **Réalisé** : tests unitaires, de contrat sur faux moteur, ArchUnit, JaCoCo, SpotBugs et PIT. Détail : [contrôles](../../developer/controles.md).
- **Limite** : PIT ne tourne que dans le contrôle planifié, pas à chaque pull request.

## 8.14 Déploiement et retour arrière

Voir le [chapitre 7](07-vue-deploiement.md).

### Traçabilité

| Élément | Preuve |
| --- | --- |
| Limites et délais | `prototypes/quarkus-gateway/src/main/resources/application.properties`, `application/SummarizeUseCase.java` |
| Destination et schéma | `EnginePolicyTest`, `OutputSchemaTest`, `SummaryContractTest` |
| Absence de contenu journalisé | `SummaryContractTest`, [mesures M1](../../benchmarks/m1/mesures-passerelle.md), [contrôles M0](../../benchmarks/m0/controls.json) |
