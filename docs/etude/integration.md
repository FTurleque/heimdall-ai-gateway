# Intégration des applications

## Parcours d'intégrateur

Chaque étape renvoie à la page qui porte la règle.

1. **Choisir l'opération.** Résumé, vecteurs ou génération : le [contrat](../api/heimdall.yaml) décrit les demandes, les réponses et les refus. Relever sa version : c'est [le numéro à citer](../developer/versions.md#règle-de-version).
2. **Obtenir un jeton.** L'exploitant déclare l'application, ses droits et son quota dans le [fichier des clients](exploitation.md#fichier-des-clients). Le jeton se range dans la configuration protégée de l'application ; l'exploitant peut le [remplacer sans coupure](exploitation.md#remplacer-le-jeton-dune-application).
3. **Faire déclarer un usage**, pour une génération seulement. L'application donne à l'exploitant le nom de l'[usage](exploitation.md#usages-de-génération), la longueur de sortie et l'échéance dont elle a besoin ; il les règle comme [bornes de l'usage](exploitation.md#bornes-dun-usage). Un usage servi par un profil publié demande aussi que l'exploitant admette son statut, par la clé `heimdall.profiles.admitted-statuses` ([servir un profil publié](exploitation.md#servir-un-profil-publié)).
4. **Essayer l'adaptateur sans GPU**, contre la vraie passerelle et un [moteur simulé](../benchmarks/essai-application.md).
5. **Appeler.** En Java, [reprendre le client](#reprendre-le-client-java) ; sinon, suivre [Génération sur consigne](#génération-sur-consigne), [Vecteurs](#vecteurs--invariant-de-lecture-et-décriture) et le [délai par usage](#délai-du-client-par-usage). Pour savoir quel profil a répondu, lire l'en-tête `Heimdall-Profile` ([génération](#génération-sur-consigne)).
6. **Traiter les refus.** Toute absence de réponse laisse l'application continuer sans IA. [Refus passagers](#refus-passagers-et-état-des-opérations) dit quoi faire de `BUSY`, de `QUOTA_EXHAUSTED` et de son `Retry-After`.
7. **Prévoir le retour.** Un choix par configuration rétablit le fournisseur précédent ; pour des vecteurs, il rétablit aussi l'index ([adaptations minimales](#adaptations-minimales)).

## Reprendre le client Java

Le [client de référence](../developer/versions.md#client-de-référence) porte les règles d'appel de cette page : délai, demande unique, refus, fin d'un flux et espace vectoriel. Il demande Java 21 et Jackson. Il n'est publié dans aucun dépôt Maven, et aucune [version](../developer/versions.md#publier-une-version) ne porte encore son jar : l'installer depuis ce dépôt, à la version qualifiée.

```powershell
mvn -f prototypes/java-client/pom.xml install
```

```xml
<dependency>
  <groupId>io.heimdall</groupId>
  <artifactId>heimdall-client</artifactId>
  <version><!-- version du contrat qualifié --></version>
</dependency>
```

```java
HeimdallClient client = HeimdallClient.builder(token)
        .usageDeadline("fiche-reglementaire", Duration.ofSeconds(60))
        .build();
try {
    TextAnswer answer = client.generate(GenerationRequest.ofText("fiche-reglementaire", text).withInstruction(instruction));
    use(answer.text());
} catch (HeimdallRefusal refusal) {
    // The code is stable; retryAfter() says how long to send nothing.
    withoutAi(refusal.code());
} catch (HeimdallException absent) {
    // Unreachable, unknown outcome, unexpected answer: never sent again.
    withoutAi();
}
```

| Sujet | Réglage |
| --- | --- |
| Adresse | `http://127.0.0.1:8085` par défaut. Un hôte hors de la boucle locale se nomme par `allowHost` : le jeton et le texte partent alors en clair sur `http`, à réserver à un réseau interne ([SEC-001](../architecture/adr/SEC-001-traitement-local-et-acces-distant.md)) |
| Délai | `deadline` et `usageDeadline` reçoivent l'échéance de la passerelle ; le client y ajoute `margin`, 10 s par défaut |
| Vecteurs | `embed` exige l'espace attendu : `ExpectedSpace.known(...)` avec l'identifiant rangé dans l'index, ou `firstReading()` pour un index à créer |
| Flux | `stream` remet les fragments au fil de l'eau et ne rend la sortie qu'une fois complète |
| Remplacement du jeton | Construire un nouveau client : il ne garde ni connexion ni ressource à fermer |

**Revenir à son propre adaptateur** : garder les deux derrière l'interface de l'application, choisis par configuration, puis retirer la dépendance. Le client n'écrit rien et ne garde aucun état ; l'index vectoriel reste valide tant que son identifiant de signature est conservé.

## Contrats observés et ordre de migration

Lecture du code des clients aux [révisions relevées](../project/pratiques-de-reference.md). Aucun de ces dépôts n'est modifié. Les délais et limites sont leurs valeurs par défaut.

| Client | Appel actuel | Délais et limites | Authentification, quotas | Si l'IA est absente |
| --- | --- | --- | --- | --- |
| [ARGOS — FournisseurOllama](https://github.com/FTurleque/argos-tech-platform/blob/18b65104b59bdedf4548b6590df90fab8aeccaaf/argos-server/src/main/java/io/argos/aigateway/ollama/FournisseurOllama.java) | `POST /api/chat`, `stream=false`, `format` = schéma JSON de la tâche, température 0 | 60 s au total, connexion 5 s, entrée 8 000 caractères, sortie 400 jetons, réponse 1 Mio | Aucun jeton. Par jour : 1 000 demandes pour l'instance, 100 par espace, 20 par compte, dont 50 résumés | IA désactivée par défaut ; la collecte continue, le résumé est retenté après 15 min |
| [MINOS — OllamaEmbeddingProvider](https://github.com/FTurleque/minos-code-intelligence/blob/062da0d95ee884e2b87b33801e125a8023b0bb41/minos-application/src/main/java/com/minos/application/semantic/OllamaEmbeddingProvider.java) | `POST /api/embed`, `truncate=true`, un vecteur attendu | 30 s (5 min au plus), réponse 16 Mio | Aucun jeton. Boucle locale, ou `minos-ollama` dans son runtime Docker ; ni proxy ni redirection | Erreur explicite du fournisseur |
| [JARVIS — EmbeddingService](https://github.com/FTurleque/jarvis/blob/1bf2612e616f3323814caf60e76525b4808cd400/jarvis-worker/src/main/java/com/jarvis/worker/service/EmbeddingService.java) | `POST /api/embed`, un texte par appel, `truncate` absent, `nomic-embed-text` en 768 dimensions | 60 s, lots de 32 | Aucun jeton ni quota | Vecteur manquant ignoré en silence |
| [JARVIS — OllamaClient](https://github.com/FTurleque/jarvis/blob/1bf2612e616f3323814caf60e76525b4808cd400/jarvis-core/src/main/java/com/jarvis/core/infrastructure/ollama/OllamaClient.java) | `POST /api/generate`, `mistral:7b` | 30 s, 120 s dans Docker | Aucun jeton ni quota | Disponibilité lue dans `/api/tags` |
| [NEXUS — OllamaEmbeddingProvider](https://github.com/FTurleque/nexus-context-engine/blob/6e0a5aaf4f521765982aa0daf4bd279cfd1caed4/core/src/main/java/com/nexus/search/semantic/ollama/OllamaEmbeddingProvider.java) | Fournisseur d'embeddings Ollama facultatif, destinations contrôlées par `OllamaEndpointResolver` | 60 s, réponse 1 Mio (16 Mio pour un appel interne) | Aucun jeton | Contexte déterministe |
| [ARIANE — LangChain4jAnswerGenerator](https://github.com/FTurleque/ariane-chatbot/blob/9b632142aeb1bd630bad588a5b23c47a7342e7df/src/main/java/fr/ariane/chatbot/ai/LangChain4jAnswerGenerator.java) | Conversation et vecteurs par Quarkus LangChain4j, `qwen3:1.7b` et `bge-m3` en 1 024 dimensions ; tous deux facultatifs | 60 s | Aucun jeton vers Ollama | Réponse produite par le générateur local |
| [MORPHEUS](https://github.com/FTurleque/morpheus-engine/tree/f7e34812bf81bcd80b4a0999e6052e668be8c3de) | Aucun : la règle `no-llm-client-dependency` l'interdit | Sans objet | Sans objet | Fonctionnement normal |

## Usages du moteur par application

Lecture du code du 25 décembre 2026, sans modification ni exécution : ARGOS à la révision `011e4700`, MINOS sur sa branche de travail du jour, JARVIS et Watchtower sur leur branche courante. Les valeurs réellement configurées sur le poste ne sont pas lues : **Non déterminé**.

| Application | Usage | Appel au moteur | Actif par défaut | Opération de HEIMDALL | Changement |
| --- | --- | --- | --- | --- | --- |
| ARGOS | `resume-alerte`, `resume-actualite`, `resume-avis` | `POST /api/chat`, schéma de sortie | Non : IA désactivée | `POST /v1/summaries`, adaptateur livré, désactivé par défaut | — |
| ARGOS | `analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire`, `suggestion-standard` | `POST /api/chat`, consigne propre et schéma de sortie | Non | `POST /v1/generations`, sans adaptateur dans ARGOS | `moteur-unique`, `generation-locale` |
| MINOS | Vecteurs d'indexation et de requête | `POST /api/embed`, un texte par appel, `truncate=true` | Non : fournisseur désactivé | `POST /v1/vectors` | `qualification-minos` |
| JARVIS | Vecteurs d'indexation | `POST /api/embed`, une page entière par appel | Oui | `POST /v1/vectors` | `qualification-jarvis` |
| JARVIS | Vecteur de requête de la recherche hybride | `POST /api/embed`, un texte par appel | Avec « Approfondir » ou le mode hybride | `POST /v1/vectors` | `qualification-jarvis` |
| JARVIS | Génération « Approfondir » | `POST /api/generate`, texte libre, précédée de `GET /api/tags` | Oui | `POST /v1/generations`, sans adaptateur dans JARVIS | `qualification-jarvis`, `generation-locale` |

Aucun appel avec flux continu, conversation à plusieurs tours, image ou outil n'est relevé dans les trois applications. ARGOS règle un modèle et une borne de sortie par tâche ; JARVIS choisit entre un profil par défaut et un profil de raisonnement, ce dernier sans modèle dans le catalogue de Watchtower. L'OCR de JARVIS emploie Tesseract, sans modèle de langage. Les scripts de Watchtower créent, évaluent et déchargent des modèles par un accès direct au moteur : c'est de l'administration, hors des opérations de HEIMDALL.

Ce que chaque application embarque comme moteur :

| Application | Service | Publication | Ce qui en dépend |
| --- | --- | --- | --- |
| ARGOS | `ollama`, profil Compose `ia`, réseau interne ; un service ponctuel de téléchargement de modèles lance un second processus | Aucun port | Les sept tâches, selon l'option de l'adaptateur |
| MINOS | `minos-ollama`, profil Compose `ollama`, réseau interne | Aucun port | Les vecteurs ; le fournisseur refuse tout autre hôte que la boucle locale et ce conteneur |
| JARVIS | `ollama`, dans son Compose | Port 11434 de l'hôte | Vecteurs et génération ; ses services en dépendent au démarrage |

[ARCH-009](../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md) (accepté) vise un seul moteur pour ces trois applications. Trois faits pèsent sur la bascule :

- **Volume de MINOS** : une indexation complète compte de l'ordre de 25 000 documents, un appel par document. En lots de 32, elle dépasse le quota de 600 demandes par heure ; le quota se règle par application.
- **Refus passagers** : MINOS et JARVIS traitent tout échec de vecteur comme une erreur, sans distinguer `BUSY` ou `QUOTA_EXHAUSTED`. JARVIS met alors le document en erreur ; MINOS perd les vecteurs de la passe en cours.
- **Port de l'hôte** : le Compose de JARVIS publie le port 11434, celui qu'un Ollama natif écoute.

## Consignes et textes des usages de génération

Compteurs relevés le 25 décembre 2026 dans le code d'ARGOS (révision `9fbeadb0`) et de JARVIS (révision `1bf2612`), sans exécution ni modification. Le contenu d'une consigne n'est pas reproduit. `POST /v1/generations` accepte 12 000 points de code pour la consigne et le texte réunis (GNR-01).

| Application | Usage | Consigne, en points de code | Entrées du texte | Borne du texte dans le code | Tient dans GNR-01 |
| --- | --- | --- | --- | --- | --- |
| ARGOS | `analyse-correlation` | 976 | 3 | 8 000 caractères par entrée, message non borné | Non prouvé |
| ARGOS | `fiche-reglementaire` | 774 | 5, dont un extrait de 6 000 caractères au plus et une date | 8 000 caractères par entrée, message non borné | Non prouvé |
| ARGOS | `domaine-reglementaire` | 1 067 | 6, dont le même extrait et la même date | 8 000 caractères par entrée, message non borné | Non prouvé |
| ARGOS | `suggestion-standard` | 1 028 | 4, dont une date | 8 000 caractères par entrée, message non borné | Non prouvé |
| JARVIS | « Approfondir » | 547, placés dans le texte : JARVIS n'envoie aucun message système | Question, contexte additionnel et 5 extraits au plus | Question : 2 000 caractères sur l'API REST ; extrait : 300 caractères ; titre de document et contexte additionnel : aucune borne | Non prouvé |

La plus longue consigne compte 1 067 points de code : aucune consigne ne dépasse seule la borne. La borne du plus long texte est **Non déterminée** : ARGOS borne chaque entrée (`argos.ia.taille-max-entree`), jamais le message entier, et JARVIS ne borne ni le titre d'un document ni le contexte additionnel. Preuve nécessaire : une borne du message dans le code de chaque application, ou un relevé des longueurs sur ses données réelles.

**Borne maintenue** (décision du propriétaire, 25 décembre 2026) : la génération accepte 12 000 points de code, comme les résumés. Avec trois entrées à leur borne, un message d'ARGOS atteint 24 000 caractères, le double de ce que GNR-01 accepte, et celui de JARVIS n'a pas de borne. Une demande au-delà reçoit 400 `INVALID_INPUT`, sans inférence ni troncature. L'adaptateur de chaque application borne ou découpe donc son message à 12 000 points de code, consigne comprise, et traite ce refus comme une absence de réponse IA.

## Génération sur consigne

`POST /v1/generations` sert la consigne d'une application sur un modèle local ([contrat](../api/heimdall.yaml), schémas `GenerationInput` et `GenerationResult`). La passerelle l'expose ; aucune application ne l'appelle à ce jour. Mesures : [rapport H-32](../benchmarks/h32/rapport.md), [rapport H-34](../benchmarks/h34/rapport.md) pour la conversation et le flux.

| Propriété | Règle |
| --- | --- |
| `usage` | Obligatoire. Nom d'un usage que l'exploitant a déclaré pour cette application : minuscules, chiffres et tirets, 64 caractères au plus |
| `instruction` | Consigne de l'application. Obligatoire quand l'usage mène à un modèle de base ; refusée quand il mène à un profil qui porte déjà son instruction |
| `text` | Texte unique, non blanc. La demande porte `text` ou `messages`, jamais les deux. Consigne et texte tiennent ensemble dans 12 000 points de code |
| `messages` | Conversation entière, à la place de `text` : des objets `role` et `content`, de rôle `user` ou `assistant`, le dernier de rôle `user`. Consigne et messages tiennent ensemble dans 12 000 points de code |
| `responseSchema` | Facultatif. Mêmes limites que pour un résumé : 4 096 octets, 5 niveaux, mots-clés du contrat |

La réponse porte `text`, ou `output` quand la demande porte `responseSchema`. Une réponse 200 servie par un profil publié porte l'en-tête `Heimdall-Profile: <identifiant>@<version>`, flux et résumés compris ; il est absent pour un modèle de base et sur tout refus. Une application peut le journaliser pour savoir quel profil a répondu. La demande ne nomme ni modèle, ni réglage, ni fournisseur, ni échéance, ni longueur : toute autre propriété est refusée par 400. Le serveur déduit le modèle, le contexte, la sortie maximale et l'échéance de l'application authentifiée et de l'usage ([déclaration d'un usage](exploitation.md#usages-de-génération)).

| Réponse | Sens pour l'application |
| --- | --- |
| 400 `INVALID_INPUT` | Demande mal formée, hors borne, ou consigne contraire à l'usage : corriger la demande, ne pas la renvoyer telle quelle |
| 403 `FORBIDDEN` | L'application n'a pas le droit `generation` ou n'a pas cet usage ; la réponse ne dit pas si l'usage existe pour une autre |
| 422 `CONTEXT_LIMIT` | Consigne, texte ou conversation, et sortie maximale dépassent le contexte de l'usage ; aucun tour n'est retiré |
| 429 `BUSY` ou `QUOTA_EXHAUSTED` | File de l'application pleine, attente dépassée ou quota horaire épuisé : traiter comme une absence ; pour le quota, [attendre `Retry-After`](#refus-passagers-et-état-des-opérations) |
| 502 `BAD_RESPONSE` | Sortie coupée, vide, plus longue que la longueur réglée pour l'usage (4 000 points de code à défaut) ou non conforme au schéma ; aucune sortie partielle n'est rendue |
| 503 `UNAVAILABLE`, 504 `TIMEOUT` | Moteur ou modèle absent, runtime différent de celui que le profil a qualifié, moteur trop ancien pour lui, instruction du profil pas encore comptée après un démarrage, échéance de l'usage atteinte ; la passerelle ne répète pas l'appel. Le 503 de ce compte est passager, sauf si l'instruction du profil dépasse son contexte : traiter la demande comme une absence, sans boucle de reprise |

Le texte part au modèle tel quel, sans balisage : séparer la consigne des données dans `instruction` et `text` est à la charge de l'application. Une application qui place sa consigne dans `text`, comme l'« Approfondir » de JARVIS, envoie quand même une `instruction` sur un modèle de base.

### Délai du client par usage

L'exploitant règle l'échéance de chaque usage ([bornes d'un usage](exploitation.md#bornes-dun-usage)) : 30 s à défaut, attente en file comprise. L'application :

- règle son délai de lecture **par usage**, au-dessus de l'échéance de cet usage, avec une marge pour la connexion et la réponse : un délai plus court fait annuler une demande que la passerelle sert encore, et qui reste comptée dans le quota ;
- demande cette échéance à l'exploitant : ni une réponse ni le contrat ne la publient ;
- pour un flux, applique ce délai à la demande entière, pas à l'intervalle entre deux fragments : le premier fragment peut venir tard ;
- prévoit la longueur de sortie réglée pour l'usage, qui peut dépasser 4 000 points de code.

### Conversation

La passerelle ne garde aucune conversation. L'application :

- conserve elle-même les tours et les renvoie tous à chaque demande, dans l'ordre, sa nouvelle question en dernier ;
- place sa consigne dans `instruction`, jamais dans un message : le rôle `system` est refusé par 400, comme tout rôle autre que `user` et `assistant` et toute propriété autre que `role` et `content` ;
- raccourcit elle-même une conversation qui reçoit 400 pour sa longueur ou 422 pour le contexte : la passerelle ne retire ni ne résume aucun tour ;
- répond de ses messages `assistant` : la passerelle ne vérifie pas qu'ils reprennent une sortie qu'elle a rendue.

### Réponse au fil de l'eau

Une demande qui porte l'en-tête `Accept: text/event-stream` reçoit la sortie par fragments. Sans cet en-tête, la réponse est entière ; une propriété `stream` dans la demande est refusée par 400, et une demande de flux ne porte pas `responseSchema`.

| Événement | Donnée | Sens pour l'application |
| --- | --- | --- |
| `fragment` | `text` | Morceau suivant de la sortie, à lire bout à bout |
| `done` | `requestId` | La sortie est complète : elle peut être utilisée |
| `error` | `requestId`, `code` | La sortie est incomplète : `BAD_RESPONSE` (coupée à la borne, vide ou trop longue), `UNAVAILABLE` ou `TIMEOUT` |

L'application qui lit un flux :

- lit d'abord le statut : un refus ou une panne antérieurs au premier fragment arrivent en JSON, avec les statuts du tableau précédent, et sans flux ;
- attend l'événement final avant d'agir : le statut 200 dit qu'un fragment est parti, pas que la sortie est entière ;
- tient pour incomplet un flux clos sans `done`, et n'enregistre, n'exécute ni ne cite une sortie incomplète ; elle peut l'afficher comme telle ;
- ne renvoie pas une sortie incomplète comme message `assistant` de la demande suivante ;
- ferme la connexion pour abandonner : la passerelle arrête la génération et libère sa place ;
- compte sur une seule demande active : un flux tient la place de l'application jusqu'à sa fin, dans l'échéance de l'usage, et la passerelle ne répète aucun appel.

## Adaptations minimales

| Client | Changement | Risques | Tests | Retour arrière |
| --- | --- | --- | --- | --- |
| ARGOS | Nouveau fournisseur derrière son interface, choisi par configuration. Garder sa passerelle et ses quotas par espace | Le **schéma JSON** de la tâche passe dans `responseSchema`. 12 000 caractères acceptés contre 8 000 envoyés. 429 (`BUSY` ou `QUOTA_EXHAUSTED`) à traiter comme une absence, sans consommer le quota d'ARGOS | T01 à T06 et T10 ; collecte complète avec HEIMDALL arrêté | Rétablir le fournisseur Ollama dans la configuration |
| MINOS | Fournisseur dédié avec destination approuvée et jeton. Ne pas élargir `OllamaEmbeddingProvider` | Contournement de la liste de destinations ; troncature différente | T08, T10 ; nombre, ordre, dimension et finitude des vecteurs | Configuration et index initiaux |
| JARVIS, vecteurs | Option propre à `/api/embed`, vers une collection Qdrant parallèle | Un vecteur ignoré peut décaler textes et métadonnées ; `embedding_version` est constante et ne distingue pas les modèles | T08, T10 ; un vecteur manquant fait échouer le lot | Ancienne collection, jamais réécrite |
| JARVIS, texte | Option séparée, second adaptateur de son port `LanguageModelClient` vers `POST /v1/generations` | Une conversation renvoyée en entier dans `messages` remplace l'état que tient son moteur ; sources documentaires perdues ; format de citation du profil Alfred différent de celui de JARVIS | T05, T10 ; mêmes sources citées | Option désactivée |
| NEXUS | Compression facultative, après H-18 | Références perdues | Références avant et après | Contexte non compressé |
| ARIANE | Aucun jalon : à arbitrer après M2 | Espace vectoriel incompatible si le modèle change | Sans objet | Générateur local et vecteurs `hash`, déjà par défaut |
| MORPHEUS | Aucun pour M1 et M2 ; aide facultative à la rédaction à arbitrer en M3 (H-18) | Dépendance IA dans un contrôle déterministe | Sa règle existante reste verte | Sans objet |

**Décidé** ([ARCH-003](../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md)) : HEIMDALL transmet le schéma JSON d'ARGOS, champ facultatif `responseSchema` du [contrat](../api/heimdall.yaml).

## Index vectoriels : ce que le code permet de savoir

Lecture du code et de la configuration : MINOS à la révision `0b82967`, JARVIS à la révision `1bf2612`. Le contenu des index n'est pas lu.

| Élément de signature | MINOS, pgvector | JARVIS, Qdrant |
| --- | --- | --- |
| Modèle | Nom enregistré avec l'index ; fournisseur désactivé par défaut | `nomic-embed-text` ; documents et requêtes réglés par deux sources différentes |
| Digest du modèle | Non enregistré | Non enregistré |
| Dimension | Enregistrée avec l'index | 768 |
| Distance | Cosinus, fixée par le code | Cosinus, fixée à la création de la collection |
| Préparation | `truncate=true` | `truncate` absent ; une page entière par vecteur |
| Découpage | Constantes du code, non enregistrées | `embedding_version` constante |

Aucune des deux signatures ne se reconstitue en entier : selon l'invariant ci-dessus, toute bascule se qualifie sur une copie. Non lus : l'index réel de MINOS, qu'aucun projet inscrit connu ne désigne, et les collections de JARVIS, service arrêté.

## Adaptateur pilote

ARGOS vérifie d'abord ses droits et son quota d'espace. L'adaptateur envoie le texte autorisé et un identifiant de corrélation opaque. HEIMDALL applique un plafond distinct à l'application authentifiée : 600 demandes admises par heure par défaut, toutes opérations confondues, et 4 demandes en attente ([ARCH-008](../architecture/adr/ARCH-008-isolation-des-applications.md)). Une opération refusée avant inférence doit être distinguée d'une consommation engagée. Ne jamais rejouer automatiquement une demande dont l'issue est inconnue. Le délai total de HEIMDALL doit rester inférieur aux 60 s d'ARGOS.

Ce que l'adaptateur de H-08 doit faire, d'après le code d'ARGOS à la révision `9d2c222f` :

| Sujet | Attendu de l'adaptateur |
| --- | --- |
| Tâches routées | `resume-alerte`, `resume-actualite`, `resume-avis`. `analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire` et `suggestion-standard` ont leurs propres consignes, que `POST /v1/summaries` n'accepte pas : elles appellent Ollama directement, décision du propriétaire pour M1. `POST /v1/generations` peut les servir ; ARGOS ne l'appelle pas |
| Reconnaître la tâche | `FournisseurModele.Requete` ne porte pas son nom : ARGOS doit l'y ajouter |
| Demande | `text` = message de la demande, `responseSchema` = son schéma, jeton porteur tiré de la configuration |
| Réponse | Lire `output` et le resérialiser pour `ValidationSortie` |
| Consignes d'ARGOS | Remplacées par l'instruction du serveur, trois phrases au plus : les deux phrases et 600 caractères de `resume-alerte` ne sont pas garantis |
| Délais | Attendre plus que les 30 s de HEIMDALL |
| Refus | 429 : absence sans consommer le quota d'ARGOS. `BUSY` signale une saturation passagère ; `QUOTA_EXHAUSTED` dure en général jusqu'à la fin de l'heure ouverte par la première demande admise, que donne [`Retry-After`](#refus-passagers-et-état-des-opérations) : ne rien envoyer avant. Un redémarrage de la passerelle ou une demande rendue par une file pleine peut libérer le quota plus tôt. Rembourser le quota pour les seuls refus antérieurs à l'inférence (400, 401, 403, 413, 415, 422, 429). Aucune répétition automatique |
| Activation | Désactivé par défaut ; retour par configuration (T10) |
| Moteur | Le conteneur Ollama d'ARGOS démarre avec `OLLAMA_NO_CLOUD=1` et, en réseau Docker, son nom figure dans `heimdall.engine.allowed-hosts` |

Adresse d'écoute, qualifiée en H-10 ([synthèse](../benchmarks/m1/qualification.md#adresse-découte-face-à-un-argos-en-conteneur)) : sous Docker Desktop, un conteneur atteint par `host.docker.internal` une passerelle native qui écoute sur `127.0.0.1` de l'hôte, qui répond 400 à un nom hors de ses [hôtes acceptés](../benchmarks/h24/rapport.md#hôtes-acceptés) ; une passerelle en conteneur est atteinte par le réseau `clients`. L'adaptateur d'ARGOS accepte `http` vers la boucle locale et vers les hôtes déclarés dans `ARGOS_IA_HEIMDALL_HOTES_HTTP` ; un ARGOS en conteneur face à la passerelle n'est pas essayé.

## Refus passagers et état des opérations

Valable pour les trois opérations.

| Signal | Usage par l'application |
| --- | --- |
| 429 `QUOTA_EXHAUSTED` avec `Retry-After` | Nombre de secondes avant la fin de l'heure de cette application, de 1 à 3 600. Suspendre ses envois jusque-là et traiter l'intervalle comme une absence. Ce délai ne promet pas une place dans la file |
| 429 `BUSY`, sans `Retry-After` | Saturation dont la durée n'est pas connue. Traiter comme une absence ; aucune répétition immédiate. Après un 504, elle peut durer le temps d'un chargement de modèle, 5 min au plus |
| `GET /health/ready`, sans jeton | Le corps donne `ready` ou `unavailable` pour `summary`, `vectors` et `generation`. Lire l'état de l'opération utilisée, pas le statut HTTP, qui ne porte que sur le résumé |

`ready` décrit le service, pas les droits d'une application : une opération prête peut lui répondre 403. Le modèle d'une opération prête peut rester à charger : la demande qui l'exige peut dépasser l'échéance, et une demande envoyée après le chargement est servie ([R-15](../architecture/risks/register.md#r-15), [R-16](../architecture/risks/register.md#r-16)). La réponse vient en 3 s environ au plus. Un état lu ne remplace pas le traitement d'un 503.

Aucune application n'emploie encore ces deux signaux : H-13 et H-14 les reprendront dans leurs adaptateurs.

## Vecteurs — invariant de lecture et d'écriture

Associer à l'index la signature du modèle (digest immuable), la dimension, la normalisation, la préparation des entrées, la version de référence du moteur, la version de découpage et la distance utilisée ([DATA-001](../architecture/adr/DATA-001-compatibilite-vectorielle.md), proposé). Les requêtes et documents d'un index doivent rester compatibles. Ni une dimension ni un condensé de modèle identiques ne suffisent : deux versions d'Ollama peuvent produire des espaces différents ([mesure](../benchmarks/m2/signature-vectorielle.md)). Une version du moteur se qualifie à la main sur des textes témoins avant d'être tenue pour équivalente.

Une application prépare ses documents et ses requêtes de la même façon : sur certains modèles, la forme Unicode, les espaces ou les fins de ligne changent le vecteur. L'opération vectorielle, `POST /v1/vectors`, est décrite dans le [contrat](../api/heimdall.yaml) et réalisée dans la passerelle. Elle est essayée sur un Ollama réel, avec deux modèles ([essai](../benchmarks/m2/essai-reel-vecteurs.md)), et n'est appelée par aucune application. Elle répond 401 à un jeton inconnu, 403 à un client sans l'opération `vectors`, puis 503 à un lot valide tant qu'aucune politique vectorielle n'est réglée (`heimdall.vectors.reference-version`, avec `heimdall.vectors.model` ou `heimdall.vectors.profile-manifest`) ; Compose et le déploiement ne les configurent pas.

**Profil qualifié** : un moteur sur GPU, avec 32 textes au plus par lot et une échéance de 30 s ([décision du 18 décembre 2026](../benchmarks/m2/essai-reel-vecteurs.md#décisions-du-propriétaire)). Modèle chargé, un lot maximal y dure au plus 6,6 s ; la première demande d'un moteur neuf peut dépasser l'échéance et recevoir 504 ([durées](../benchmarks/m2/essai-reel-vecteurs.md#durées-dun-lot)). Le processeur seul n'est pas qualifié : un lot maximal y demande de 61 s à 233 s et reçoit 504. Une application prévoit deux cas :

- un lot qui contient un texte trop long peut recevoir 504 sans position, au lieu de 422, quand l'échéance tombe pendant la recherche : réduire le lot avant de conclure à une panne ;
- un corps dépasse 262 144 octets avant 32 textes de 12 000 caractères : borner aussi le lot en octets.

1. Relever les signatures sur les index pgvector et Qdrant. Si une signature manque, bloquer la bascule et qualifier sur une copie.
2. Rejouer un corpus synthétique ordonné contenant accents, doublons, texte long et cas limites. Vérifier le nombre, l'ordre, la dimension et la finitude des valeurs. Demander [truncate=false](https://docs.ollama.com/api/embed) pour détecter les entrées trop longues.
3. À signature inchangée, comparer les dix premiers résultats sur des requêtes de référence, expliquer chaque différence. À signature différente, créer un index parallèle, réindexer et mesurer la pertinence sur les mêmes questions annotées.
4. Geler brièvement les écritures ou rattraper leur journal avant bascule atomique du couple lecteur/index. Conserver l'ancien couple et rejouer les écritures intervenues avant tout retour. Ne jamais mélanger deux espaces vectoriels dans une même recherche.

### Profil d'embeddings

La politique vectorielle peut nommer un manifeste de Watchtower à la place d'un modèle ([ARCH-013](../architecture/adr/ARCH-013-profil-de-vecteurs.md)). L'application ne voit aucune différence : même contrat, même signature pour le même modèle ([essai](../benchmarks/h36/rapport.md)), et pas d'en-tête `Heimdall-Profile`.

| Point | Relevé du 27 décembre 2026 |
| --- | --- |
| Champ de la dimension | `vector_dimension`, entier positif à la racine du manifeste, avec `type: embedding` |
| Source | Cas `valid/embedding-sans-generation.yaml` du [jeu de contrat](../../prototypes/quarkus-gateway/src/test/resources/contract/ORIGINE.md) copié de Watchtower |
| Condensé dans ce cas | Absent : la lecture commune accepte le cas, la passerelle refuse de le servir |
| Cerebro, profil prévu | Statut `design`, aucun manifeste publié (Watchtower, commit `1302b00`) |
| Préparation des textes | `Non déterminé` : aucun champ ne la déclare. L'application ajoute elle-même le préfixe qu'un modèle attend |

Pour l'application, un écart entre le moteur et le profil est un refus ordinaire : 503 `UNAVAILABLE` pour le condensé ou la version, 502 `BAD_RESPONSE` pour la dimension. Réglage : [exploitation](exploitation.md#profil-dembeddings). À la publication de Cerebro, relire le nom du champ et comparer `signature.id` avant toute bascule.

### Avant de servir un index réel

Reste à faire :

- Configurer la politique vectorielle, par un modèle ou un manifeste, et un client portant l'opération `vectors` dans le déploiement, puis qualifier la version d'Ollama déployée.
- Adapter MINOS et JARVIS (H-13, H-14, non lancés) : ils comparent `signature.id` à celui de leur index avant toute lecture ou écriture.
