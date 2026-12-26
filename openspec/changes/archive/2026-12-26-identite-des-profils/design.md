# Design

**Profil** : complet

## Context

[Existant vérifié] `ManifestReader.read` rend un `ModelProfile` : identifiant, version, modèle, stratégie, contexte, sortie réservée. `GatewayFactory` l'appelle pour le résumé et pour chaque usage de génération qui nomme un manifeste ; `GenerationRoute.of` n'en garde que le modèle, la stratégie et les bornes.

[Existant vérifié] `OllamaAdapter.describedInstructionBytes` lit `/api/show` pour un modèle donné, à chaque génération et à chaque contrôle de disponibilité du résumé. `OllamaEmbeddings.identity` lit déjà le condensé du manifeste d'un modèle et la version du moteur, sous la forme d'un `EngineIdentity`.

[Existant vérifié] Le manifeste d'Alfred `0.1.1` déclare `runtime.digest_prefix`, douze caractères hexadécimaux, et `runtime.minimum_version`. Celui de Brainiac `0.1.0` déclare aussi `runtime.full_digest`.

Exigences : `openspec/changes/identite-des-profils/specs/profile-identity/spec.md`. Décisions en vigueur : ARCH-005, ARCH-006, ARCH-007 et ARCH-009 (acceptés).

## Goals / Non-Goals

**Goals:**

- n'appeler qu'un runtime dont le condensé est celui du manifeste ;
- ne servir qu'un profil dont le statut est admis ;
- rendre le contrat des manifestes exécutable des deux côtés.

**Non-Goals:**

- charger un catalogue entier : chaque route nomme son manifeste ;
- vérifier un modèle de base, qui n'a pas de manifeste.

## Composants et contrats

| Bloc | Paquet | Responsabilité | Change |
| --- | --- | --- | --- |
| `ManifestReader` | `watchtower` | Lit aussi statut, condensé déclaré et version minimale | Étendu |
| `ModelProfile` | `domain` | Porte ces trois composants et la règle de comparaison | Étendu |
| `GenerationRoute` | `domain` | Garde le profil dont elle vient, quand il y en a un | Étendu |
| `GatewayConfig`, `GatewayFactory` | `rest` | Liste des statuts admis ; refus au démarrage | Modifié |
| `RuntimeCheck` | `ollama` | Compare condensé et version du moteur avant chaque appel, écrit les changements d'état | Nouveau |
| `EngineModels` | `ollama` | Lit `/api/tags` et `/api/version` pour les profils et pour les vecteurs | Nouveau |
| `OllamaAdapter` | `ollama` | Fait vérifier le runtime du profil avant de le décrire et de l'appeler | Modifié |
| `GenerationResource`, `SummaryResource` | `rest` | En-tête `Heimdall-Profile`, profil dans la ligne de journal | Modifié |

Clé : `heimdall.profiles.admitted-statuses`, lue au démarrage. Le contrat HTTP gagne l'en-tête de réponse `Heimdall-Profile` dans `docs/api/heimdall.yaml` ; aucun corps ne change.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs portent l'identité d'un profil ? | Profils et instruction ; Moteur et disponibilité ; Assemblage et configuration | PID-01 à PID-03, PID-05 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Comment une route vers un profil est-elle vérifiée puis servie ? | Profils et instruction ; Moteur et disponibilité ; Réception HTTP | PID-02, PID-03, PID-05 | `docs/architecture/diagrams/prompt-strategy.md` |
| Classes | UML | Quels types portent l'identité ? | Profils et instruction | PID-01 à PID-03 | `docs/architecture/arc42/05-vue-blocs.md` |
| États | UML | Par quels états passe une route vers un profil ? | Moteur et disponibilité | PID-02, PID-03 | `docs/architecture/diagrams/prompt-strategy.md` |
| Activité | flowchart, adaptation UML | Le service peut-il démarrer ? | Assemblage et configuration | PID-01, PID-02 | `docs/architecture/diagrams/prompt-strategy.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune classe ne change de paquet et aucune dépendance ne s'ajoute ; `watchtower` ne dépend toujours que de `domain` (ARCH-007) | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : aucun acteur ni aucune opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port, conteneur ni secret ne s'ajoute ; les manifestes sont déjà des fichiers désignés par le serveur | — | — | — |
| Contexte | C4 | Non applicable : Watchtower figure déjà dans la vue de contexte de `docs/architecture/diagrams/prompt-strategy.md`, avec la même relation | — | — | — |
| Stockage | entité-relation | Non applicable : la passerelle ne stocke rien | — | — | — |

### Quels blocs portent l'identité d'un profil ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : PID-01 à PID-03, PID-05

```mermaid
C4Component
    title Identité des profils — blocs touchés

    System_Ext(watchtower, "Watchtower", "Publie les manifestes des profils")
    System_Ext(ollama, "Ollama", "Exécute les runtimes des profils")

    Container_Boundary(passerelle, "Passerelle") {
        Component(factory, "GatewayFactory", "Quarkus CDI", "Modifié : refuse un statut non admis")
        Component(reader, "ManifestReader", "Jackson YAML", "Étendu : statut, condensé, version minimale")
        Component(profile, "ModelProfile", "Java, paquet domain", "Étendu : identité du runtime qualifié")
        Component(route, "GenerationRoute", "Java, paquet domain", "Étendu : garde son profil")
        Component(adapter, "OllamaAdapter", "Java, paquet ollama", "Modifié : fait vérifier le runtime du profil")
        Component(check, "RuntimeCheck", "Java, paquet ollama", "Nouveau : compare le runtime au profil")
        Component(resource, "GenerationResource", "Jakarta REST", "Modifié : nomme le profil servi")
    }

    Rel(watchtower, reader, "Fournit un manifeste", "Fichier YAML")
    Rel(factory, reader, "Lit chaque manifeste nommé")
    Rel(reader, profile, "Construit")
    Rel(route, profile, "Vient de")
    Rel(adapter, route, "Lit modèle, bornes et identité")
    Rel(adapter, check, "Fait vérifier le runtime")
    Rel(check, ollama, "Lit condensé et version", "HTTP/JSON")
    Rel(adapter, ollama, "Décrit et appelle le runtime", "HTTP/JSON")
    Rel(resource, route, "Lit profil et version")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

La lecture du YAML reste dans `watchtower` (ARCH-006). La règle de comparaison vit dans `domain`, où elle se teste sans moteur.

### Comment une route vers un profil est-elle vérifiée puis servie ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : PID-02, PID-03, PID-05

```mermaid
sequenceDiagram
    autonumber
    participant client as Application
    participant resource as GenerationResource
    participant useCase as GenerateUseCase
    participant adapter as OllamaAdapter
    participant ollama as Ollama

    client->>resource: POST /v1/generations, usage et texte
    resource->>useCase: Autorise, lit la route, valide, admet
    useCase->>adapter: generate(route, demande, temps restant)
    adapter->>ollama: GET /api/tags, puis /api/version si une version minimale est déclarée
    alt Moteur injoignable ou runtime absent
        ollama--xadapter: Échec
        resource-->>client: 503 UNAVAILABLE, sans répétition
    else Condensé différent ou moteur trop ancien
        ollama-->>adapter: Condensé, version
        adapter-->>useCase: UNAVAILABLE, sans appel d'inférence
        resource-->>client: 503 UNAVAILABLE
    else Runtime identique au runtime qualifié
        ollama-->>adapter: Condensé, version
        adapter->>ollama: POST /api/show, instruction portée
        adapter->>ollama: POST /api/chat, modèle de la route
        alt Réponse complète
            ollama-->>adapter: Sortie
            resource-->>client: 200 et en-tête Heimdall-Profile
        else Panne ou échéance
            ollama--xadapter: Échec
            resource-->>client: 502, 503 ou 504, sans répétition
        end
    end
    useCase->>useCase: Rend la place d'admission
```

`/api/show` ne rend pas le condensé : la comparaison lit `/api/tags`, un appel de plus par demande vers un profil, deux quand une version minimale est déclarée. Ces appels tiennent dans l'échéance de la demande, et dans les 3 s du relevé de `/health/ready`. Une route vers un modèle de base n'en fait aucun. Le condensé se compare avant la description, pour qu'un autre runtime reçoive `UNAVAILABLE` et non un `CONTEXT_LIMIT` calculé sur son instruction.

### Quels types portent l'identité ?

**Type** : `classDiagram` (UML) · **Portée** : existant et cible · **Exigences** : PID-01 à PID-03

```mermaid
classDiagram
    class ManifestReader {
        <<adapter>>
        +read(manifest) ModelProfile
        +readServed(manifest) ModelProfile
    }
    class ModelProfile {
        <<record>>
        id
        version
        model
        strategy
        qualification
        +requireAdmitted(admittedStatuses)
        +label() String
    }
    class Qualification {
        <<record>>
        status
        runtimeDigest
        minimumEngineVersion
        +runsDigest(digest) boolean
        +runsEngine(version) boolean
    }
    class ProfileStatus {
        <<enumeration>>
        DESIGN
        EXPERIMENTAL
        CANDIDATE
        STABLE
        DEPRECATED
        RETIRED
        +admitted(labels) Set~ProfileStatus~
    }
    class EngineVersion {
        <<record>>
        +parse(text) EngineVersion
        +atLeast(minimum) boolean
    }
    class GenerationRoute {
        <<record>>
        model
        strategy
        contextTokens
        outputTokens
        profile
        +of(profile) GenerationRoute
        +base(model, contextTokens, outputTokens) GenerationRoute
    }
    class RuntimeCheck {
        <<adapter>>
        +require(profile, deadline)
    }
    ManifestReader ..> ModelProfile : construit
    GenerationRoute --> ModelProfile : vient de, ou aucun
    ModelProfile --> Qualification : porte, ou aucune
    Qualification --> ProfileStatus : déclare
    Qualification --> EngineVersion : exige
    RuntimeCheck ..> Qualification : applique
```

`EngineIdentity`, propre aux vecteurs, exige un condensé et une version lisibles : la comparaison d'un profil lit les deux valeurs séparément, car la version ne se lit que si le manifeste en exige une. Aucun port ne s'ajoute ; `GenerationPort` et `InferencePort` gardent leurs signatures.

### Par quels états passe une route vers un profil ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : PID-02, PID-03

```mermaid
stateDiagram-v2
    state "Admise au démarrage" as Admise
    state "Runtime conforme" as Conforme
    state "Runtime refusé" as Refuse
    [*] --> Admise: statut admis, condensé déclaré
    Admise --> Conforme: condensé égal et version suffisante
    Admise --> Refuse: condensé différent ou moteur trop ancien
    Conforme --> Refuse: runtime remplacé sous le même nom
    Refuse --> Conforme: runtime rétabli
    Conforme --> Admise: moteur injoignable
    Refuse --> Admise: moteur injoignable
```

Un runtime reconstruit sous le même nom fait passer la route à « Runtime refusé » à la demande suivante : c'est le cas que le nom seul ne détecte pas.

### Le service peut-il démarrer ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : PID-01, PID-02

```mermaid
flowchart TD
    debut(["Démarrage"]) --> liste{"Liste des statuts sans design ni retired ?"}
    liste -->|Non| arret(["Arrêt : clé nommée"])
    liste -->|Oui| routes["Pour chaque route qui nomme un manifeste"]
    routes --> lu{"Manifeste accepté par PRS-01 ?"}
    lu -->|Non| arret
    lu -->|Oui| statut{"Statut admis ?"}
    statut -->|Non| arret
    statut -->|Oui| condense{"Condensé de runtime déclaré ?"}
    condense -->|Non| arret
    condense -->|Oui| pret(["Route admise"])
```

Une route vers un modèle de base ne passe par aucun de ces contrôles : elle n'a pas de manifeste.

## Decisions

- **D1 — Trois champs de plus, par un ADR qui étend ARCH-006.** ARCH-006 (accepté) énumère les champs lus « et eux seuls ». Écarté : les lire sans le dire. ARCH-011 (accepté) porte cette extension.
- **D2 — Condensé comparé par préfixe déclaré.** Le manifeste d'Alfred ne déclare que douze caractères. La passerelle exige que le condensé lu commence par la valeur déclarée, `runtime.full_digest` d'abord, `runtime.digest_prefix` à défaut. Écarté : exiger le condensé complet, ce qui refuserait le seul profil qualifié ; le changement `contrat-de-service` de Watchtower propose de le rendre obligatoire.
- **D3 — Statuts admis réglés par le serveur.** L'exploitant décide s'il sert un profil `experimental`. Écarté : une liste fixe dans le code, qui ne servirait aucun profil existant si elle se réduisait à `stable`.
- **D4 — Copie du jeu de contrat, avec son commit d'origine.** Écarté : lire le dépôt de Watchtower pendant le build, qui est privé et hors du poste de CI. La copie vit sous `prototypes/quarkus-gateway/src/test/resources/contract/` avec un fichier qui nomme le commit.
- **D5 — Un en-tête plutôt qu'un champ.** Les corps de réponse sont fermés : un champ ajouté casserait un client strict.
- **D6 — Refus par 503, comme un modèle absent.** Un runtime différent n'est pas une faute de la demande ; l'application le traite comme une indisponibilité, sans répétition (MOT-04).
- **D7 — `read` suit le contrat, `readServed` exige le condensé.** Le jeu de Watchtower accepte un manifeste sans condensé ; PID-02-S3 le refuse pour une route. `read` rend le verdict du contrat, `readServed` ajoute l'exigence du serveur. Écarté : refuser dans `read`, qui contredirait trois cas communs acceptés.
- **D8 — Forme du condensé.** Entier : 64 chiffres hexadécimaux en minuscules. Préfixe : 12 à 64. Douze est la longueur de l'identifiant court d'Ollama et celle que déclare Alfred, soit 48 bits : assez pour distinguer les runtimes d'un poste. Un champ présent et mal formé est refusé, même quand l'autre suffit. Le condensé lu dans le moteur doit être entier : une valeur vide ou courte n'est jamais conforme.
- **D9 — Versions comparées nombre à nombre.** Trois nombres, puis un suffixe facultatif (`-rc1`, `+build`). `0.31.10` dépasse `0.31.9`. À nombres égaux, un suffixe ne rend jamais la version supérieure à celle sans suffixe : `0.31.2-rc1` n'atteint pas `0.31.2`. Deux suffixes différents n'ont pas d'ordre connu : refus. Une version illisible n'est pas une conformité. Écarté : l'ordre lexical, qui placerait `0.31.10` avant `0.31.9`.
- **D10 — Le résumé est vérifié à chaque demande.** Même règle que la génération. S'en tenir au rafraîchissement de `ModelKeeper` laisserait 30 s d'appels à un runtime remplacé.
- **D11 — Le banc refuse avant de mesurer.** `h35.mjs`, `h39.mjs` et `h41.mjs` s'arrêtent, avant tout moteur et toute écriture, sur un manifeste que la passerelle refuse pour son statut, pour son condensé (absent, ou `full_digest` ou `digest_prefix` mal formé) ou pour la forme de sa version minimale. Le banc lit ces champs par les règles de D8 et de D9, condensé entier d'abord. Il contrôle aussi la présence du modèle et la stratégie `EMBEDDED`, que ses séries exigent. Les autres champs, une clé en double et une ancre restent à la passerelle, qui ne démarre alors pas. Le condensé et la version du moteur présent se comparent dans la passerelle seule. Un manifeste d'essai garde le statut, le condensé et la version minimale du profil publié. Conséquence : la série réelle de Brainiac `0.1.0`, au statut `design`, n'est pas rejouable ; ses mesures publiées restent celles d'une passerelle sans ce contrôle.

## Sécurité et confidentialité

Un manifeste reste une entrée extérieure, lue dans les bornes d'ARCH-006. Les messages de refus nomment une clé, un profil, une version, un statut ou un champ, jamais une valeur lue. L'en-tête ne révèle ni le nom du runtime ni son condensé. Un refus de démarrage ne nomme pas l'usage d'une autre application dans une réponse HTTP : il s'écrit dans le journal du serveur.

## Concurrence et admission

Aucune file ni aucun quota ne change. Pour une génération, la comparaison se fait après l'admission, là où le runtime est déjà décrit : un refus rend la place (PID-02-S2). Pour le résumé, elle se fait à chaque demande, au chargement par `ModelKeeper` et à chaque sonde de disponibilité.

## Observabilité

La ligne de journal d'une génération gagne le profil et sa version, à côté de l'usage ; celle du résumé les porte déjà (PRS-05). Un passage à « Runtime refusé » s'écrit une fois, au changement d'état, avec le profil et la cause, sans condensé ; le retour au runtime conforme s'écrit aussi.

## Vérification

| Exigence | Preuve |
| --- | --- |
| PID-01 | Tests de `ManifestReader`, de `ModelProfile` et de démarrage, de même nature que `GenerationStartupTest` |
| PID-02, PID-03 | Tests de contrat sur moteur simulé, runtime remplacé sous le même nom, de même nature que `GenerationContractTest` ; lectures retardées au-delà de l'échéance (`RuntimeDeadlineTest`) ; essai sur Ollama réel avec `jarvis-alfred:0.1.1` |
| PID-04 | Test paramétré sur la copie du jeu ; défaut volontaire consigné |
| PID-05 | `GenerationContractTest`, `SummaryContractTest`, `RequestLogTest` et exemples du contrat |

Non prouvable sur moteur simulé : la forme réelle du condensé que rend Ollama pour un runtime construit par `ollama create`. L'essai sur moteur réel le relève : 64 chiffres hexadécimaux, sans préfixe `sha256:` ([rapport H-35](../../../../docs/benchmarks/h35/rapport.md)).

## Migration Plan

Activation : régler la liste des statuts admis. Sans elle, une route vers un manifeste arrête le démarrage en nommant la clé à régler ; une configuration sans aucun manifeste démarre comme avant. Retour au fournisseur direct : remplacer le manifeste d'une route par son modèle de base, ou rétablir l'adaptateur Ollama de l'application par configuration (MOT-05).

## Risks / Trade-offs

- [Préfixe de condensé de douze caractères] → suffisant contre un remplacement accidentel, pas contre un remplacement voulu ; D2 renvoie au condensé complet.
- [Copie du jeu de contrat périmée] → le fichier de commit rend l'écart visible ; aucune alerte automatique.
- [Runtime remplacé entre la vérification et l'inférence] → limite acceptée : Ollama appelle un modèle par son nom, jamais par son condensé. La fenêtre va de la lecture de `/api/tags` à l'envoi de `/api/chat`, qui se suivent ; la demande suivante est refusée.
- [Modèle nommé sans étiquette] → cherché sous `:latest`, comme le fait Ollama, dans `/api/tags` et `/api/ps`, pour un profil, un modèle de base et un modèle vectoriel ; aucune autre étiquette ne convient (`EngineModelsTest`).
- [R-12, profil `EMBEDDED` jamais prêt] → l'essai réel de la tâche 5.1 relève le `done_reason` de l'échauffement.
- [Un ou deux appels de plus au moteur par demande vers un profil] → lectures sur la boucle locale, sans inférence ; aucun pour un modèle de base.

## Open Questions

- [Question] Quelle liste de statuts admis par défaut dans le profil de référence de `moteur-unique` ? Au propriétaire : la passerelle n'en règle aucune.
