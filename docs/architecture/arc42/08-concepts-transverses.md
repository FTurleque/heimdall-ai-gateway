# 8. Concepts transverses

> **Version** : 1.10.0  
> **LastUpdate** : 2026-12-24  
> **But** : Documenter les mécanismes qui traversent tous les blocs.

Chemins relatifs à `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`. **Réalisé** : présent dans la passerelle. **Réalisé sur moteur simulé** : présent dans la passerelle, sans preuve sur un Ollama réel. L'opération vectorielle est [essayée sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md). L'essai du 18 décembre 2026 qualifie le profil avec GPU, pas le processeur seul. **Cible** : proposé, sans code.

Vues associées : [états d'une place d'admission](../diagrams/local-summary.md#états--place-dadmission), [ordre des refus](../diagrams/request-intake.md#activité--ordre-des-refus), [états de la disponibilité](../diagrams/local-summary.md#états--disponibilité).

## 8.1 Identité et accès

- **Réalisé** : un jeton porteur par application. `domain/ClientPolicy.java` compare son empreinte SHA-256 et vérifie l'opération permise.
- **Limite** : aucune rotation ni révocation à chaud.
- **Décision** : [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md).

## 8.2 Sécurité

- **Réalisé** : écoute sur la boucle locale, noms d'hôte acceptés limités à la boucle locale et à `host.docker.internal` hors conteneur ([détail](../../benchmarks/h24/rapport.md#hôtes-acceptés)), client HTTP sans proxy ni redirection, propriétés inconnues refusées. `ollama/EngineAddress.java` n'accepte qu'une destination en boucle locale ou un hôte nommé par l'exploitant, et aucun modèle cloud. Aucun texte ne part vers un moteur qui ne déclare pas son cloud désactivé.
- **Réalisé** : ce qu'un processus fait lire avant d'être reconnu est borné. Une longueur annoncée au-delà de 262 144 octets, la plus grande borne du contrat, reçoit 413 sans lecture du jeton, et au plus 4 Mio de ce corps sont lus, sans être conservés, avant la fermeture de la connexion (`rest/OversizedBody.java`) ; un corps incomplet après 10 s ferme la connexion (`rest/BodyDeadline.java`). La borne propre à chaque opération est une constante de `rest`, comparée au contrat par `ContractBoundsTest`.
- **Réalisé** : le schéma de réponse est une entrée non fiable, limitée à une liste fermée de mots-clés, 4 096 octets et 5 niveaux (`domain/OutputSchema.java`, taille en octets dans `rest/SummaryResource.java`). Le texte est balisé, ses balises sont neutralisées, et le modèle n'a accès à aucun outil.
- **Cible** : une route associe client, tâche, catégorie de données, modèle et budget. Une politique absente ou illisible refuse.
- **Réalisé** : chaque appel porte une seule instruction système, dont le propriétaire est déclaré ([ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md)). Sans manifeste, le résumé appelle un modèle de base (`INJECTED`) : son instruction part dans un message `system`, et un runtime qui porte déjà une instruction rend le service non prêt. Avec un manifeste de JARVIS Watchtower (`heimdall.engine.profile-manifest`, [ARCH-006](../adr/ARCH-006-lecture-des-manifestes-de-watchtower.md)), un profil `EMBEDDED` reçoit le seul texte, sans option de génération, borné par `num_ctx` et `num_predict` du manifeste et par la longueur de l'instruction intégrée, mesurée par `/api/show` sans être conservée. Une stratégie absente ou inconnue, ou une instruction configurée pour un profil `EMBEDDED`, arrête le démarrage. Code : `domain/ModelProfile.java`, `watchtower/ManifestReader.java`, `ollama/OllamaAdapter.java`.
- **Réalisé** : sur `/api/chat` d'Ollama 0.40.22, un message `system` de l'appelant remplace le `SYSTEM` intégré au runtime ; il ne s'y ajoute pas ([essai sur moteur réel](../../benchmarks/h20/rapport.md)). Une instruction envoyée à un profil `EMBEDDED` effacerait donc le comportement qualifié : la passerelle n'en envoie pas, et refuse un runtime `INJECTED` qui porte une instruction.
- **Limites** : ni le débit des demandes ni les échecs d'authentification ne sont limités ([R-14](../risks/register.md#r-14)). Le modèle peut suivre une consigne parasite ([R-08](../risks/register.md#r-08)). Le cloud désactivé est la déclaration du moteur, pas une barrière réseau.
- **Décision** : [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) ; son engagement pour M3 reste proposé.

## 8.3 Données

- **Réalisé** : aucun texte, jeton ou résumé n'est conservé. Les tests et les mesures utilisent un corpus synthétique.
- **Réalisé** : chaque réponse vectorielle porte une signature versionnée, calculée par `domain/VectorSignature.java` ; la version de référence du moteur en fait partie (`domain/VectorPolicy.java`) : deux versions d'Ollama peuvent produire des espaces différents pour les mêmes poids ([mesure](../../benchmarks/m2/signature-vectorielle.md)). Preuve : `VectorSignatureTest`, `T08_twoManifestsOfTheSameDimensionGiveTwoSignatures` de `VectorContractTest`, [essai](../../benchmarks/m2/essai-reel-vecteurs.md) sur deux modèles.
- **Cible M2** : chaque index d'une application porte cette signature, comparée avant toute lecture et toute écriture ; l'index appartient à l'application cliente. Zéro écriture dans un index incompatible (T08) : `Non déterminé`, à prouver chez l'application. Décision : [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé.
- **Réalisé sur moteur simulé** : un vecteur est traité comme le texte dont il vient ; il n'entre ni dans un journal ni dans un rapport. Preuve : `logsNeitherTextNorVectorNorTokenNorSignatureFields` de `VectorContractTest`.

## 8.4 Interfaces et versionnement

- **Réalisé** : contrat [OpenAPI](../../api/heimdall.yaml), version dans le chemin `/v1`. La réponse porte `summary`, ou `output` quand la demande porte `responseSchema`.
- **Réalisé** : `POST /v1/vectors`, décrite dans le même contrat et exposée par `rest/VectorResource.java`. Ses schémas portent le préfixe `Vector` ; les codes d'erreur sont communs aux deux opérations. Sans politique vectorielle (`heimdall.vectors.model`, `heimdall.vectors.reference-version`) ni client portant l'opération `vectors`, elle répond 503 `UNAVAILABLE` ; Compose et le déploiement ne les configurent pas.
- **Limite** : règle de dépréciation `Non déterminé`.

## 8.5 Erreurs

- **Réalisé** : corps `{requestId, code}`, dix codes publiés, portés par `domain/GatewayFailure.java` pour toute opération, statuts traduits dans `rest/FailureResponses.java`. Aucun message brut du moteur.
- **Réalisé** : mêmes codes pour les vecteurs ; `CONTEXT_LIMIT` ajoute `textIndex`, la position du texte trop long, cherchée en soumettant les textes un à un après l'erreur du lot (`application/EmbedUseCase.java`). Une échéance atteinte pendant cette recherche donne 504 sans `textIndex` (VEC-06). Un modèle imposé par le client donne 400 sans appel au moteur.
- **Réalisé sur moteur simulé** : un résultat vectoriel incomplet donne 502 `BAD_RESPONSE` ; non provoqué à l'essai sur Ollama réel : `Non déterminé` ([essai](../../benchmarks/m2/essai-reel-vecteurs.md)).
- **Limite** : un envoi fragmenté de plus de 262 144 octets reçoit 413 sans corps, et la coupure peut faire perdre cette réponse ([D-06](../risks/register.md#d-06)).

## 8.6 Résilience

- **Réalisé** : connexion au moteur 2 s, attente 10 s, durée totale 30 s. Aucune répétition ni disjoncteur. Une issue inconnue n'est pas rejouée. Le chargement du modèle, hors demande, accorde 5 min et se répète toutes les 30 s.
- **Réalisé** : corps d'une demande reçu en 10 s au plus (`heimdall.admission.body-timeout`), avec une fermeture journalisée ; le délai de Quarkus entre deux octets, qui ferme sans journal, est de 15 s (`quarkus.http.read-timeout`) ; connexion sans trafic fermée après 5 min (`quarkus.http.idle-timeout`). Ce second délai court pendant l'inférence : la passerelle ne démarre pas si `heimdall.admission.max-total` l'atteint, ni si le délai du corps atteint celui de Quarkus (`rest/Lifecycle.java`, [mesure](../../benchmarks/h25/rapport.md)).

## 8.7 Configuration

- **Réalisé** : `application.properties`, surchargé par des variables `HEIMDALL_*`, lues au démarrage : moteur, hôtes permis, modèle, instruction, gabarit du message, contexte, maintien, attentes. Les clients et leurs jetons viennent d'une source protégée hors du dépôt, fichier ou environnement, jamais de Git.
- **Limite** : aucun rechargement à chaud.

## 8.8 Observabilité

- **Réalisé** : une ligne de journal par demande, avec alias, issue et durées ; en-tête `Server-Timing` ; une ligne quand le chargement du modèle change d'état ; une ligne `connection closed reason=…` quand une borne de lecture ferme une connexion, sans rien de ce que le client a envoyé (`rest/RequestCut.java`).
- **Cible** : compteurs par client, opération, issue et modèle approuvé. Ni texte ni identifiant de demande comme étiquette.

## 8.9 Persistance

`Non applicable` : la passerelle n'a ni base ni fichier de données. En M3, les budgets exigeront une réservation atomique avant envoi et une régularisation unique ; le stockage reste à choisir.

## 8.10 Messagerie

`Non applicable` : les échanges sont synchrones. La file d'attente vit en mémoire et disparaît avec le processus.

## 8.11 Performance

- **Réalisé** : un lot de vecteurs compte au plus 32 textes de 12 000 points de code et 262 144 octets de corps, atteints avant 32 textes de longueur maximale. Le profil qualifié a un GPU, où un lot maximal dure au plus 6,6 s une fois le modèle chargé ; la première demande d'un moteur neuf peut dépasser l'échéance ; le processeur seul n'est pas qualifié ([décision du 18 décembre 2026](../../benchmarks/m2/essai-reel-vecteurs.md#décisions-du-propriétaire)).
- **Réalisé** : entrée limitée à 12 000 caractères et 64 Kio, contexte à 16 384 jetons, sortie à 400, réponse du moteur à 1 Mio. Un texte de plus de 12 000 caractères est refusé par 400, un texte dont la borne en octets dépasse le contexte par 422 ; rien n'est tronqué en silence. Le modèle reste chargé tant que la passerelle tourne ([R-10](../risks/register.md#r-10)).
- Mesures : [mesures M1](../../benchmarks/m1/mesures-passerelle.md), [rapport M0](../../benchmarks/m0/rapport-m0.md). Aucun cache.

## 8.12 Concurrence

- **Réalisé** : `domain/AdmissionGate.java` admet une demande active et quatre en attente, servies dans l'ordre d'arrivée ; `application/Admitter.java` applique l'attente et l'échéance, communes aux résumés et aux lots de vecteurs, qui occupent la même place. Chaque demande occupe un thread virtuel, interrompu si le client part. `application/ModelKeeper.java` tient un thread virtuel distinct, hors de l'admission.
- **Cible M2** : une file par client, servies à tour de rôle.

## 8.13 Tests

- **Réalisé** : tests unitaires, de contrat sur faux moteur, ArchUnit, JaCoCo, SpotBugs et PIT. Détail : [contrôles](../../developer/controles.md).
- **Limite** : PIT ne modifie que `domain`, `application` et `watchtower` ; `rest` et `ollama` sont hors mutation.

## 8.14 Déploiement et retour arrière

Voir le [chapitre 7](07-vue-deploiement.md).

### Traçabilité

| Élément | Preuve |
| --- | --- |
| Limites et délais | `prototypes/quarkus-gateway/src/main/resources/application.properties`, `application/SummarizeUseCase.java`, `BodyLimitTest`, `SlowClientTest`, `ContractBoundsTest`, [rapport H-25](../../benchmarks/h25/rapport.md) |
| Destination et schéma | `EnginePolicyTest`, `OutputSchemaTest`, `SummaryContractTest` |
| Vecteurs | `VectorContractTest`, `EmbedUseCaseTest`, `VectorBatchTest`, `VectorSignatureTest`, `EmbeddingEnginePolicyTest`, `benchmarks/tests/simulator.test.mjs`, sur moteur simulé ; [essai sur Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) |
| Absence de contenu journalisé | `SummaryContractTest`, [mesures M1](../../benchmarks/m1/mesures-passerelle.md), [contrôles M0](../../benchmarks/m0/controls.json) |
