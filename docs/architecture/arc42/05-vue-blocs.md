# 5. Vue des blocs de construction

> **Version** : 1.25.0  
> **LastUpdate** : 2026-12-30  
> **But** : Décrire la structure statique du système, de ses conteneurs à ses composants critiques.

Les vues décrivent la passerelle de `prototypes/quarkus-gateway/`, qui sert trois opérations : le résumé de M1 ([ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md)), les vecteurs, [essayés sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md), et la génération, [mesurée sur moteur simulé et sur Ollama](../../benchmarks/h32/rapport.md) ([ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md)). L'essai des vecteurs du 18 décembre 2026 qualifie le profil avec GPU, pas le processeur seul.

Le détail UML de chaque capacité (cas d'utilisation, activité, états, classes) est dans les pages [réception](../diagrams/request-intake.md), [résumé](../diagrams/local-summary.md), [vecteurs](../diagrams/local-embeddings.md), [génération](../diagrams/local-generation.md), [stratégie de prompt](../diagrams/prompt-strategy.md), [mesures](../diagrams/service-observability.md), [déploiement](../diagrams/gateway-deployment.md).

## 5.1 Niveau 1 — Conteneurs

**Type** : `C4Container` · **Portée** : HEIMDALL. Seule ARGOS a un adaptateur, pour ses résumés ; les autres relations sont servies par la passerelle et attendent leurs applications.

```mermaid
C4Container
    title Diagramme de conteneurs — HEIMDALL

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")
    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")
    System_Ext(minos, "MINOS", "Recherche sémantique dans le code")
    System_Ext(jarvis, "JARVIS", "Recherche documentaire et conversation")

    Container_Boundary(heimdall, "HEIMDALL") {
        Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
    }

    Boundary(moteur, "Moteur local", "Processus voisin") {
        System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    }

    Rel(argos, passerelle, "Demande un résumé ou un texte", "HTTP/JSON")
    Rel(minos, passerelle, "Demande des vecteurs", "HTTP/JSON")
    Rel(jarvis, passerelle, "Demande des vecteurs ou un texte", "HTTP/JSON")
    Rel(exploitant, passerelle, "Interroge sondes et compteurs", "HTTP")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP/JSON")

    UpdateRelStyle(exploitant, passerelle, $offsetX="-60", $offsetY="-25")
    UpdateRelStyle(passerelle, ollama, $offsetY="-15")
    UpdateLayoutConfig($c4ShapeInRow="4", $c4BoundaryInRow="1")
```

### Passerelle

| | |
| --- | --- |
| **Responsabilité** | Décider si une application peut utiliser le moteur, et quand |
| **Interfaces exposées** | `POST /v1/summaries`, `POST /v1/vectors` ([essayée sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) ; sans politique vectorielle configurée, 503 après les refus 401 et 403), `POST /v1/generations`, en une réponse ou au fil de l'eau, `GET /v1/metrics` pour le droit `metrics`, `GET /health/live`, `GET /health/ready` avec l'état de chaque opération |
| **Interfaces consommées** | Ollama : pour toute opération, `GET /api/status`, `GET /api/ps` ; pour les textes, `POST /api/show`, `POST /api/generate`, `POST /api/chat` ; pour les vecteurs, `POST /api/embed` ; pour les vecteurs et les profils publiés, `GET /api/tags`, `GET /api/version` |
| **Dépendances** | Configuration locale ; aucune base |
| **Code source** | `prototypes/quarkus-gateway/` |

### Client de référence

Le client de référence est une bibliothèque Java, pas un conteneur : il s'exécute dans l'application qui le reprend. `prototypes/java-client/` en porte le code, dans le seul paquet `io.heimdall.client`. Il ne dépend d'aucun paquet de la passerelle, et la passerelle ne dépend pas de lui ([ARCH-012](../adr/ARCH-012-version-et-client-de-reference.md)). Aucune application ne l'emploie à ce jour. Types, paquets et version : [version et client de référence](../../developer/versions.md).

## 5.2 Niveau 2 — Composants

### Réception d'une demande

**Type** : `C4Component` · **Portée** : conteneur Passerelle, de la connexion à l'autorisation, pour toute opération. ARGOS figure comme client actuel ; un client des vecteurs, de la génération ou des compteurs suit le même chemin jusqu'à la ressource de son opération.

```mermaid
C4Component
    title Diagramme de composants — Passerelle, réception d'une demande

    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")

    Container_Boundary(passerelle, "Passerelle") {
        Component(bodyDeadline, "BodyDeadline", "Filtre HTTP Quarkus", "Ferme la connexion d'un corps qui n'arrive pas en entier à temps")
        Component(oversizedBody, "OversizedBody", "Filtre HTTP Quarkus", "Refuse un corps annoncé au-delà de la limite du serveur et borne ce qui en est lu")
        Component(summaryResource, "SummaryResource", "Jakarta REST", "Lit la demande et traduit la réponse")
        Component(vectorResource, "VectorResource", "Jakarta REST", "Lit le lot et publie la signature")
        Component(generationResource, "GenerationResource", "Jakarta REST", "Lit l'usage, la consigne, le texte ou la conversation et le schéma ; choisit la réponse entière ou le flux")
        Component(metricsResource, "MetricsResource", "Jakarta REST", "Rend les compteurs à une application qui porte le droit metrics")
        Component(requestIntake, "RequestIntake", "Java", "Reçoit une demande de toute opération : identifiant, annulation, droit, refus et journal")
        Component(clientPolicy, "ClientPolicy", "Java", "Reconnaît le client par son jeton, courant ou suivant, et son droit")
        Component(clientSettings, "ClientSettings", "Java", "Lit les jetons de chaque application et refuse au démarrage un jeton répété, court, vide, irrésolu ou au caractère non admis")
    }

    Rel(argos, bodyDeadline, "Envoie une demande", "HTTP/JSON")
    Rel(bodyDeadline, oversizedBody, "Transmet, échéance armée")
    Rel(oversizedBody, summaryResource, "Transmet un résumé")
    Rel(oversizedBody, vectorResource, "Transmet un lot")
    Rel(oversizedBody, generationResource, "Transmet une génération")
    Rel(oversizedBody, metricsResource, "Transmet une lecture")
    Rel(summaryResource, requestIntake, "Confie la réception")
    Rel(vectorResource, requestIntake, "Confie la réception")
    Rel(generationResource, requestIntake, "Confie la réception")
    Rel(metricsResource, requestIntake, "Confie la réception")
    Rel(requestIntake, clientPolicy, "Vérifie le droit sur l'opération")
    Rel(clientSettings, clientPolicy, "Construit au démarrage")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

Trois blocs connaissent le second jeton d'une application (JET-01 à JET-04) : `ClientSettings` le lit, `ClientPolicy` le reconnaît, `RequestIntake` écrit son rang au journal. Les cas d'usage n'en savent rien : il vaut pour toutes les opérations.

### Résumés, disponibilité et transport

**Type** : `C4Component` · **Portée** : conteneur Passerelle, opération de résumé et sondes

```mermaid
C4Component
    title Diagramme de composants — Passerelle

    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")
    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")

    Container_Boundary(passerelle, "Passerelle") {
        Component(summaryResource, "SummaryResource", "Jakarta REST", "Lit la demande et traduit la réponse")
        Component(requestIntake, "RequestIntake", "Java", "Reçoit une demande de toute opération : identifiant, annulation, droit, refus et journal")
        Component(healthResource, "HealthResource", "Jakarta REST", "Expose la vivacité, la disponibilité et l'état de chaque opération")
        Component(availability, "Availability", "Java", "Établit l'état de chaque opération, sans inférence")
        Component(ollamaAdapter, "«adapter» OllamaAdapter", "Client HTTP du JDK", "Traduit vers le protocole Ollama")
        Component(clientQuota, "ClientQuota", "Java", "Compte les demandes admises par application et par heure")
        Component(admissionGate, "AdmissionGate", "Java", "Sert à tour de rôle une file bornée par application")
        Component(admitter, "Admitter", "Java", "Applique quota, attente et échéance à une application, pour toute opération")
        Component(engineHttp, "EngineHttp", "Client HTTP du JDK", "Appelle le moteur sans proxy, redirection ni répétition")
        Component(summarizeUseCase, "SummarizeUseCase", "Java", "Enchaîne droit, validation, admission et appel")
        Component(inferencePort, "«interface» InferencePort", "Java", "Contrat d'inférence du domaine")
        Component(clientPolicy, "ClientPolicy", "Java", "Reconnaît le client par son jeton, courant ou suivant, et son droit")
        Component(outputSchema, "OutputSchema", "Java", "Borne le schéma de réponse et vérifie la sortie")
        Component(modelKeeper, "ModelKeeper", "Java", "Charge et échauffe le modèle, puis prolonge son maintien")
        Component(modelProfile, "ModelProfile", "Java", "Désigne le modèle appelé, le propriétaire de son instruction et le runtime qualifié")
        Component(runtimeCheck, "RuntimeCheck", "Java", "Compare le runtime du moteur à celui du profil avant chaque appel")
        Component(manifestReader, "«adapter» ManifestReader", "Jackson YAML", "Lit le manifeste d'un profil de Watchtower")
        Component(inputBound, "InputBound", "Java", "Décide si une demande tient dans le contexte")
        Component(instructionMeter, "InstructionMeter", "Java", "Fait compter une fois l'instruction d'un profil, garde ce compte et espace les mesures échouées")
        Component(ollamaInstructionProbe, "«adapter» OllamaInstructionProbe", "Client HTTP du JDK", "Mesure une instruction par un texte fixe")
    }

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(argos, summaryResource, "Demande un résumé", "HTTP/JSON")
    Rel(exploitant, healthResource, "Interroge", "HTTP")
    Rel(summaryResource, requestIntake, "Confie la réception")
    Rel(requestIntake, summarizeUseCase, "Autorise")
    Rel(summaryResource, summarizeUseCase, "Exécute")
    Rel(summarizeUseCase, clientPolicy, "Vérifie le droit")
    Rel(summarizeUseCase, admitter, "Demande une place")
    Rel(admitter, clientQuota, "Réserve ou rend une demande")
    Rel(admitter, admissionGate, "Prend une place")
    Rel(summarizeUseCase, inferencePort, "Demande un résumé")
    Rel(healthResource, availability, "Demande les états")
    Rel(availability, modelKeeper, "Demande la disponibilité du résumé")
    Rel(availability, inferencePort, "Demande si le moteur est joignable")
    Rel(summaryResource, outputSchema, "Construit le schéma")
    Rel(ollamaAdapter, outputSchema, "Vérifie la sortie")
    Rel(modelKeeper, inferencePort, "Charge, échauffe et vérifie")
    Rel(modelKeeper, admissionGate, "Occupe la place active")
    Rel(ollamaAdapter, inferencePort, "Implémente")
    Rel(ollamaAdapter, engineHttp, "Transmet les appels")
    Rel(engineHttp, ollama, "Appelle", "HTTP/JSON")
    Rel(ollamaAdapter, runtimeCheck, "Fait vérifier le runtime d'un profil")
    Rel(runtimeCheck, modelProfile, "Compare condensé et version")
    Rel(runtimeCheck, engineHttp, "Lit condensé et version")
    Rel(ollamaAdapter, modelProfile, "Construit les messages selon la stratégie")
    Rel(manifestReader, modelProfile, "Produit")
    Rel(summaryResource, modelProfile, "Journalise profil, version et stratégie")
    Rel(ollamaAdapter, inputBound, "Demande si le texte tient")
    Rel(ollamaAdapter, instructionMeter, "Lit un compte ou demande sa mesure")
    Rel(modelKeeper, instructionMeter, "Attend le compte qui manque à l'échauffement")
    Rel(instructionMeter, admissionGate, "Occupe la place active")
    Rel(instructionMeter, ollamaInstructionProbe, "Lance une mesure")
    Rel(ollamaInstructionProbe, engineHttp, "Transmet l'appel")

    UpdateRelStyle(summarizeUseCase, admitter, $offsetX="-50", $offsetY="45")
    UpdateRelStyle(summarizeUseCase, inferencePort, $offsetX="-50", $offsetY="45")
    UpdateRelStyle(engineHttp, ollama, $offsetY="-20")
    UpdateRelStyle(exploitant, healthResource, $offsetY="-20")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

### Vecteurs

**Type** : `C4Component` · **Portée** : conteneur Passerelle, opération vectorielle, [essayée sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md). MINOS figure comme client visé par H-13 ; aucune application n'est adaptée à ce jour.

```mermaid
C4Component
    title Diagramme de composants — Passerelle, vecteurs

    System_Ext(minos, "MINOS", "Recherche sémantique dans le code")

    Container_Boundary(passerelle, "Passerelle") {
        Component(vectorResource, "VectorResource", "Jakarta REST", "Lit le lot et publie la signature")
        Component(requestIntake, "RequestIntake", "Java", "Reçoit une demande de toute opération : identifiant, annulation, droit, refus et journal")
        Component(embedUseCase, "EmbedUseCase", "Java", "Enchaîne droit, validation, admission, contrôle du profil, calcul, contrôle du lot et signature")
        Component(clientPolicy, "ClientPolicy", "Java", "Reconnaît le client par son jeton, courant ou suivant, et son droit")
        Component(admitter, "Admitter", "Java", "Applique quota, attente et échéance à une application, pour toute opération")
        Component(clientQuota, "ClientQuota", "Java", "Compte les demandes admises par application et par heure")
        Component(admissionGate, "AdmissionGate", "Java", "Sert à tour de rôle une file bornée par application")
        Component(embeddingPort, "«interface» EmbeddingPort", "Java", "Contrat vectoriel du domaine : identité du moteur et vecteurs")
        Component(vectorPolicy, "VectorPolicy", "Java", "Fixe le modèle, le profil dont il vient s'il en a un, et les versions du moteur équivalentes")
        Component(vectorBatch, "VectorBatch", "Java", "Contrôle nombre, dimension, déclarée ou commune au lot, finitude et norme")
        Component(vectorSignature, "VectorSignature", "Java", "Compose la signature de l'espace et son identifiant")
        Component(ollamaEmbeddings, "«adapter» OllamaEmbeddings", "Client HTTP du JDK", "Traduit vers /api/embed, /api/tags et /api/version")
        Component(engineHttp, "EngineHttp", "Client HTTP du JDK", "Appelle le moteur sans proxy, redirection ni répétition")
    }

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(minos, vectorResource, "Demande des vecteurs", "HTTP/JSON")
    Rel(vectorResource, requestIntake, "Confie la réception")
    Rel(requestIntake, embedUseCase, "Autorise")
    Rel(vectorResource, embedUseCase, "Exécute")
    Rel(embedUseCase, clientPolicy, "Vérifie le droit")
    Rel(embedUseCase, admitter, "Demande une place")
    Rel(admitter, clientQuota, "Réserve ou rend une demande")
    Rel(admitter, admissionGate, "Prend une place")
    Rel(embedUseCase, embeddingPort, "Lit l'identité et demande les vecteurs")
    Rel(embedUseCase, vectorPolicy, "Lit le modèle et les versions équivalentes")
    Rel(embedUseCase, vectorBatch, "Contrôle les vecteurs")
    Rel(embedUseCase, vectorSignature, "Calcule la signature")
    Rel(ollamaEmbeddings, embeddingPort, "Implémente")
    Rel(ollamaEmbeddings, engineHttp, "Transmet les appels")
    Rel(engineHttp, ollama, "Appelle", "HTTP/JSON")

    UpdateRelStyle(embedUseCase, embeddingPort, $offsetX="-50", $offsetY="45")
    UpdateRelStyle(engineHttp, ollama, $offsetY="-20")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

**Type** : `C4Component` · **Portée** : conteneur Passerelle, assemblage de la politique vectorielle au démarrage ([ARCH-013](../adr/ARCH-013-profil-de-vecteurs.md)). Watchtower ne publie aucun manifeste d'embeddings : un manifeste synthétique prouve ce chemin.

```mermaid
C4Component
    title Diagramme de composants — Passerelle, origine de la politique vectorielle

    System_Ext(watchtower, "JARVIS Watchtower", "Publie les manifestes de profil")

    Container_Boundary(passerelle, "Passerelle") {
        Component(gatewayFactory, "GatewayFactory", "Quarkus CDI", "Assemble les blocs au démarrage")
        Component(profileSettings, "ProfileSettings", "Java", "Prend un modèle ou un manifeste, jamais les deux")
        Component(manifestReader, "ManifestReader", "Jackson YAML", "Lit pour les vecteurs un manifeste de type embedding, et refuse un autre type")
        Component(vectorProfile, "VectorProfile", "Java", "Porte modèle, dimension et qualification ; juge le runtime")
        Component(vectorPolicy, "VectorPolicy", "Java", "Fixe le modèle, le profil dont il vient s'il en a un, et les versions du moteur équivalentes")
        Component(embedUseCase, "EmbedUseCase", "Java", "Enchaîne droit, validation, admission, contrôle du profil, calcul, contrôle du lot et signature")
    }

    Rel(watchtower, manifestReader, "Fournit un manifeste", "Fichier YAML")
    Rel(gatewayFactory, profileSettings, "Demande la politique")
    Rel(profileSettings, manifestReader, "Fait lire le manifeste nommé")
    Rel(manifestReader, vectorProfile, "Construit")
    Rel(profileSettings, vectorPolicy, "Construit")
    Rel(vectorPolicy, vectorProfile, "Porte, ou aucun")
    Rel(gatewayFactory, embedUseCase, "Assemble")
    Rel(embedUseCase, vectorPolicy, "Applique")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Le manifeste se lit une fois, au démarrage ; le chemin d'une demande est le même avec un modèle ou un manifeste. Contrôle du lot et recevabilité : [vues des vecteurs](../diagrams/local-embeddings.md).

### Chargement des modèles

**Type** : `C4Component` · **Portée** : conteneur Passerelle, chargement du modèle d'une demande et maintien du modèle des résumés ([ARCH-015](../adr/ARCH-015-chargement-des-modeles.md))

```mermaid
C4Component
    title Diagramme de composants — Passerelle, chargement des modèles

    Container_Boundary(passerelle, "Passerelle") {
        Component(useCases, "Cas d'usage", "Java", "Résumé, vecteurs et génération : demandent le modèle avant l'inférence")
        Component(admission, "Admission", "Java", "Attend le modèle dans l'échéance de la demande et garde la place jusqu'à la fin du chargement")
        Component(modelLoads, "ModelLoads", "Java", "Conduit chaque chargement dans son propre fil et le journalise")
        Component(modelKeeper, "ModelKeeper", "Java", "Charge et échauffe au démarrage, puis prolonge sans recharger")
        Component(admissionGate, "AdmissionGate", "Java", "Sert à tour de rôle une file bornée par application")
        Component(modelLoad, "«interface» ModelLoad", "Java", "Dit si un modèle est en mémoire, et le charge")
        Component(engineLoad, "«adapter» EngineLoad", "Client HTTP du JDK", "Charge par un appel sans texte, au contexte de l'inférence")
    }

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(useCases, admission, "Confient l'attente du modèle")
    Rel(admission, modelLoads, "Lance un chargement")
    Rel(admission, admissionGate, "Rend la place, une fois le chargement fini")
    Rel(modelLoads, modelLoad, "Exécute")
    Rel(modelKeeper, modelLoad, "Charge, puis prolonge")
    Rel(modelKeeper, admissionGate, "Occupe la place active")
    Rel(engineLoad, modelLoad, "Implémente")
    Rel(engineLoad, ollama, "Lit et charge", "HTTP/JSON")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Un modèle ne se charge que sous la place active. Les contrôles que fait la passerelle précèdent le chargement : une demande refusée n'évince aucun modèle. Ordre des appels : [scénario 6.4](06-vue-execution.md#64-scénario-dexploitation--démarrer-et-vérifier).

### Générations

**Type** : `C4Component` · **Portée** : conteneur Passerelle, opération de génération, réponse entière ou au fil de l'eau, [mesurée sur moteur simulé et sur Ollama](../../benchmarks/h32/rapport.md) ; [flux mesuré à part](../../benchmarks/h34/rapport.md). ARGOS et JARVIS figurent comme clients visés ; aucune application n'est adaptée à ce jour.

```mermaid
C4Component
    title Diagramme de composants — Passerelle, générations

    System_Ext(application, "Application cliente", "ARGOS ou JARVIS")

    Container_Boundary(passerelle, "Passerelle") {
        Component(generationResource, "GenerationResource", "Jakarta REST", "Lit l'usage, la consigne, le texte ou la conversation et le schéma ; choisit la réponse entière ou le flux")
        Component(generationStream, "GenerationStream", "Jakarta REST, Mutiny", "Ouvre le flux au premier fragment, écrit les événements et l'issue finale")
        Component(requestIntake, "RequestIntake", "Java", "Reçoit une demande de toute opération : identifiant, annulation, droit, refus et journal")
        Component(generateUseCase, "GenerateUseCase", "Java", "Enchaîne droit, route de l'usage, contrôle de la demande, admission et génération, entière ou par fragments")
        Component(clientPolicy, "ClientPolicy", "Java", "Reconnaît le client par son jeton, courant ou suivant, et son droit")
        Component(generationRoutes, "GenerationRoutes", "Java", "Associe un usage d'une application à sa route")
        Component(generationRoute, "GenerationRoute", "Java", "Porte modèle, stratégie, échéance, bornes et profil de l'usage ; refuse la demande qui les contredit")
        Component(admitter, "Admitter", "Java", "Applique quota, attente et échéance à une application, pour toute opération")
        Component(generationPort, "«interface» GenerationPort", "Java", "Contrat de génération du domaine : une sortie pour une route, entière ou poussée par fragments")
        Component(fragmentSink, "«interface» FragmentSink", "Java", "Reçoit chaque fragment de la sortie, dans l'ordre")
        Component(ollamaAdapter, "«adapter» OllamaAdapter", "Client HTTP du JDK", "Traduit vers /api/chat et /api/show ; lit une réponse en flux ligne à ligne")
        Component(runtimeCheck, "RuntimeCheck", "Java", "Compare le runtime du moteur à celui du profil avant chaque appel")
        Component(engineHttp, "EngineHttp", "Client HTTP du JDK", "Appelle le moteur sans proxy, redirection ni répétition")
    }

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(application, generationResource, "Demande une génération", "HTTP/JSON")
    Rel(generationStream, application, "Envoie les événements", "HTTP/SSE")
    Rel(generationResource, generationStream, "Ouvre un flux")
    Rel(generationStream, generateUseCase, "Exécute en flux")
    Rel(generationStream, fragmentSink, "Implémente")
    Rel(ollamaAdapter, fragmentSink, "Pousse les fragments")
    Rel(generationResource, requestIntake, "Confie la réception")
    Rel(requestIntake, generateUseCase, "Autorise")
    Rel(generationResource, generateUseCase, "Exécute")
    Rel(generateUseCase, clientPolicy, "Vérifie le droit")
    Rel(generateUseCase, generationRoutes, "Lit la route de l'usage")
    Rel(generateUseCase, generationRoute, "Fait contrôler la demande")
    Rel(generateUseCase, admitter, "Demande une place, dans l'échéance de la route")
    Rel(generateUseCase, generationPort, "Demande la sortie")
    Rel(ollamaAdapter, generationPort, "Implémente")
    Rel(ollamaAdapter, runtimeCheck, "Fait vérifier le runtime d'un profil")
    Rel(runtimeCheck, engineHttp, "Lit condensé et version")
    Rel(ollamaAdapter, engineHttp, "Transmet les appels")
    Rel(engineHttp, ollama, "Appelle", "HTTP/JSON")

    UpdateRelStyle(engineHttp, ollama, $offsetY="-20")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

La génération partage la réception, l'identité, l'admission et le transport des autres opérations. Une réponse au fil de l'eau suit les mêmes contrôles : le domaine pousse ses fragments vers `FragmentSink`, que `GenerationStream` réalise dans `rest` ; ni `domain` ni `application` ne connaissent le format des événements ([ARCH-007](../adr/ARCH-007-passerelle-a-deux-operations.md)). L'échéance et la longueur de sortie d'un usage (BRN-01, BRN-02) voyagent avec sa route : `GenerateUseCase` passe l'échéance à `Admitter`, `OllamaAdapter` compare la sortie à la longueur. Types, ordre des refus et acteurs : [vues de la génération](../diagrams/local-generation.md).

### Appel du moteur et règles communes

**Type** : `C4Component` · **Portée** : conteneur Passerelle, ce que le résumé et la génération partagent pour appeler le moteur · **Exigences** : Consignes parasites, PRS-07

```mermaid
C4Component
    title Diagramme de composants — Passerelle, appel du moteur et règles communes

    Container_Boundary(passerelle, "Passerelle") {
        Component(gatewayFactory, "GatewayFactory", "Quarkus CDI", "Assemble les blocs au démarrage")
        Component(summaryPrompt, "SummaryPrompt", "Java", "Place le texte d'un résumé entre ses balises et neutralise celles qu'il contient ; refuse un gabarit sans balises")
        Component(ollamaAdapter, "«adapter» OllamaAdapter", "Client HTTP du JDK", "Enchaîne les contrôles, l'appel et la lecture de la réponse")
        Component(chatBody, "ChatBody", "Java", "Construit le corps de /api/chat, pour le résumé comme pour la génération")
        Component(runtimeRule, "RuntimeRule", "Java", "Porte stratégie et bornes en jetons ; dit si le runtime prend des options et s'il est accepté")
        Component(outputCheck, "OutputCheck", "Java", "Refuse une sortie trop longue ou blanche, entière ou par fragments")
        Component(engineHttp, "EngineHttp", "Client HTTP du JDK", "Appelle le moteur sans proxy, redirection ni répétition")
    }

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(gatewayFactory, summaryPrompt, "Construit, ou refuse le gabarit")
    Rel(gatewayFactory, ollamaAdapter, "Assemble")
    Rel(ollamaAdapter, summaryPrompt, "Demande le message d'un texte")
    Rel(ollamaAdapter, chatBody, "Fait construire la demande")
    Rel(chatBody, runtimeRule, "Lit les options permises")
    Rel(ollamaAdapter, runtimeRule, "Compare au runtime décrit par le moteur")
    Rel(ollamaAdapter, outputCheck, "Fait contrôler la sortie")
    Rel(ollamaAdapter, engineHttp, "Transmet les appels")
    Rel(engineHttp, ollama, "Appelle", "HTTP/JSON")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Une règle commune a un seul bloc : la borne commune d'une sortie, 4 000 points de code, est la constante d'`OutputCheck`, que `ContractBoundsTest` compare au contrat. Types : [règles communes](#règles-communes-des-opérations). Refus d'un gabarit : [activité](../diagrams/local-summary.md#activité--gabarit-refusé-au-démarrage). Lectures du moteur qui précèdent l'inférence : [séquence](../diagrams/local-generation.md#séquence--lectures-avant-une-inférence).

### Mesures

**Type** : `C4Component` · **Portée** : conteneur Passerelle, compteurs d'usage de toutes les opérations. GenerationResource suit le même chemin que SummaryResource et VectorResource.

```mermaid
C4Component
    title Diagramme de composants — Passerelle, mesures

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")

    Container_Boundary(passerelle, "Passerelle") {
        Component(metricsResource, "MetricsResource", "Jakarta REST", "Rend les compteurs à une application qui porte le droit metrics")
        Component(requestIntake, "RequestIntake", "Java", "Reçoit une demande de toute opération : identifiant, annulation, droit, refus, journal et compteur")
        Component(clientPolicy, "ClientPolicy", "Java", "Reconnaît le client par son jeton, courant ou suivant, et son droit")
        Component(requestMetrics, "RequestMetrics", "Java", "Compte les issues et cumule les durées, en mémoire")
        Component(generationStream, "GenerationStream", "Jakarta REST, Mutiny", "Ouvre le flux au premier fragment, écrit les événements et l'issue finale")
        Component(admission, "Admission", "Java", "Tient la place d'une demande admise et mesure son attente et son temps de moteur")
        Component(admitter, "Admitter", "Java", "Applique quota, attente et échéance à une application, pour toute opération")
    }

    Rel(exploitant, metricsResource, "Lit les compteurs", "HTTP/JSON")
    Rel(metricsResource, requestIntake, "Confie la réception")
    Rel(metricsResource, clientPolicy, "Vérifie le droit metrics")
    Rel(metricsResource, requestMetrics, "Copie les compteurs")
    Rel(requestIntake, requestMetrics, "Compte l'issue avec sa ligne de journal")
    Rel(generationStream, requestIntake, "Signale l'issue à la fin du flux")
    Rel(admitter, admission, "Délivre")
    Rel(admission, requestMetrics, "Cumule les durées à la fermeture")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Une demande n'est comptée qu'une fois, à l'endroit qui écrit sa ligne de journal. Les compteurs s'écrivent avec le JDK, sans bibliothèque de mesures ([ARCH-010](../adr/ARCH-010-exploitation-de-la-passerelle-partagee.md)), et repartent de zéro au redémarrage. Séquence, ordre et classes : [vues des mesures](../diagrams/service-observability.md).

### Refus d'une configuration au démarrage

**Type** : `C4Component` · **Portée** : conteneur Passerelle, blocs qui refusent une configuration fausse · **Exigences** : CFG-01, CFG-02, JET-05, JET-06, PID-06, BRN-03, INJ-05

```mermaid
C4Component
    title Diagramme de composants — Passerelle, refus au démarrage

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")

    Container_Boundary(passerelle, "Passerelle") {
        Component(lifecycle, "Lifecycle", "Quarkus CDI", "Exige des durées strictement positives et sous leur borne haute")
        Component(gatewayFactory, "GatewayFactory", "Quarkus CDI", "Assemble les blocs au démarrage")
        Component(clientSettings, "ClientSettings", "Java", "Lit les applications : jetons, droits et part")
        Component(usageSettings, "UsageSettings", "Java", "Lit les usages de génération, leurs bornes et les plafonds")
        Component(profileSettings, "ProfileSettings", "Java", "Lit le modèle ou le profil de chaque opération et les statuts admis")
        Component(summaryPrompt, "SummaryPrompt", "Java", "Refuse un gabarit qui ne place pas le texte entre ses balises")
        Component(operations, "Operations", "Java", "Donne l'ensemble des opérations offertes")
        Component(clientPolicy, "ClientPolicy", "Java", "Refuse un jeton vide, court, déclaré deux fois ou hors de l'ASCII visible")
        Component(manifestReader, "ManifestReader", "Jackson YAML", "Refuse un manifeste invalide et garde la version telle qu'écrite")
    }

    Rel(exploitant, lifecycle, "Démarre avec sa configuration")
    Rel(lifecycle, gatewayFactory, "Reçoit les blocs assemblés")
    Rel(gatewayFactory, clientSettings, "Fait lire les applications")
    Rel(gatewayFactory, usageSettings, "Fait lire les usages")
    Rel(gatewayFactory, profileSettings, "Fait lire les profils du résumé et des vecteurs")
    Rel(gatewayFactory, summaryPrompt, "Construit le gabarit")
    Rel(clientSettings, operations, "Compare les droits déclarés")
    Rel(clientSettings, clientPolicy, "Déclare les jetons")
    Rel(usageSettings, profileSettings, "Demande le profil d'un usage")
    Rel(profileSettings, manifestReader, "Fait lire un manifeste")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Chaque règle reste avec la donnée qu'elle protège ; `rest` ajoute le nom de la clé. Un message de refus ne porte jamais un jeton. Ordre des refus : [configuration](08-concepts-transverses.md#87-configuration).

### Correspondance avec le code

| Composant | Dépendances | Code source (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`) |
| --- | --- | --- |
| BodyDeadline | Configuration `heimdall.admission.body-timeout` | `rest/BodyDeadline.java`, fermeture journalisée dans `rest/RequestCut.java` |
| OversizedBody | Configuration `quarkus.http.limits.max-body-size` | `rest/OversizedBody.java`, fermeture partagée avec BodyDeadline |
| RequestIntake | Cas d'usage de l'opération, pour le droit ; RequestMetrics | `rest/RequestIntake.java`, erreurs dans `rest/FailureResponses.java`, abandon du client dans `rest/Cancellation.java`, lecture du jeton, d'un objet JSON borné, du schéma de réponse et des durées dans `rest/HttpSupport.java` |
| SummaryResource | RequestIntake, SummarizeUseCase, OutputSchema | `rest/SummaryResource.java` |
| VectorResource | RequestIntake, EmbedUseCase | `rest/VectorResource.java` |
| GenerationResource | RequestIntake, GenerateUseCase, OutputSchema, GenerationStream | `rest/GenerationResource.java` |
| GenerationStream | GenerateUseCase, FragmentSink, Mutiny | `rest/GenerationStream.java`, départ du client dans `rest/Cancellation.java` |
| HealthResource | Availability | `rest/HealthResource.java` |
| MetricsResource | RequestIntake, ClientPolicy, RequestMetrics | `rest/MetricsResource.java` |
| SummarizeUseCase | ClientPolicy, InputText, Admitter, InferencePort | `application/SummarizeUseCase.java` |
| EmbedUseCase | ClientPolicy, InputText, Admitter, EmbeddingPort, VectorPolicy, VectorProfile, RuntimeStates, VectorBatch, VectorSignature | `application/EmbedUseCase.java` ; noms des opérations dans `domain/Operations.java` |
| GenerateUseCase | ClientPolicy, GenerationRoutes, GenerationRoute, Admitter, GenerationPort | `application/GenerateUseCase.java` |
| Admitter | ClientQuota, AdmissionGate, Admission | `application/Admitter.java`, échéance d'une demande dans `application/Deadline.java` |
| Admission | AdmissionGate, RequestMetrics, ModelLoads, ModelLoad | `application/Admission.java` |
| ModelLoads | ModelLoad | `application/ModelLoads.java` |
| RequestMetrics | JDK | `application/RequestMetrics.java` |
| Availability | ModelKeeper, EmbedUseCase, GenerationRoutes, InferencePort | `application/Availability.java` |
| Lifecycle | Configuration, ModelKeeper et blocs assemblés par GatewayFactory | `rest/Lifecycle.java` |
| GatewayFactory | ClientSettings, UsageSettings, ProfileSettings, configuration `rest/GatewayConfig.java`, tous les blocs assemblés | `rest/GatewayFactory.java` |
| ClientSettings | ClientPolicy, Client, Operations | `rest/ClientSettings.java` |
| UsageSettings | GenerationRoutes, GenerationRoute, ProfileSettings | `rest/UsageSettings.java` |
| ProfileSettings | ModelProfile, VectorPolicy, VectorProfile, ManifestReader | `rest/ProfileSettings.java` |
| Operations | JDK | `domain/Operations.java` |
| ClientPolicy | JDK | `domain/ClientPolicy.java`, client et part dans `domain/Client.java` et `domain/ClientLimits.java`, jeton déclaré, rang et client reconnu dans `domain/DeclaredToken.java`, `domain/TokenRank.java` et `domain/Recognised.java` ; refus communs aux opérations dans `domain/GatewayFailure.java` |
| InputText | Blank | `domain/InputText.java`, bornes d'un texte communes aux opérations |
| Blank | JDK | `domain/Blank.java`, ce que le contrat tient pour blanc, en demande comme en réponse |
| ClientQuota | Client | `domain/ClientQuota.java` |
| AdmissionGate | Client | `domain/AdmissionGate.java` |
| InferencePort | ModelLoad | `domain/InferencePort.java`, réponse typée dans `domain/Answer.java` |
| ModelLoad | JDK | `domain/ModelLoad.java` ; moment où un adaptateur demande le modèle, après ses contrôles, dans `domain/ModelLoading.java` |
| GenerationRoutes | Client, GenerationRoute | `domain/GenerationRoutes.java`, forme d'un nom d'usage |
| RuntimeRule | PromptStrategy | `domain/RuntimeRule.java` |
| SummaryPrompt | JDK | `domain/SummaryPrompt.java` |
| OutputCheck | Blank | `domain/OutputCheck.java` |
| GenerationRoute | RuntimeRule, ModelProfile, ChatMessage, InputBound | `domain/GenerationRoute.java`, demande dans `domain/GenerationRequest.java` |
| GenerationPort | FragmentSink | `domain/GenerationPort.java`, réponse typée dans `domain/Answer.java`, fin d'une sortie en flux dans `domain/StreamEnd.java` |
| FragmentSink | JDK | `domain/FragmentSink.java` |
| EmbeddingPort | JDK | `domain/EmbeddingPort.java`, identité lue dans `domain/EngineIdentity.java` |
| VectorPolicy | EngineIdentity, VectorProfile | `domain/VectorPolicy.java` |
| VectorProfile | EngineIdentity, qualification de ModelProfile | `domain/VectorProfile.java` |
| RuntimeStates | JDK | `domain/RuntimeStates.java`, dernier état du runtime de chaque profil et ligne de journal au changement, communs à RuntimeCheck et EmbedUseCase |
| VectorBatch | JDK | `domain/VectorBatch.java` |
| VectorSignature | JDK | `domain/VectorSignature.java` |
| OutputSchema | JDK | `domain/OutputSchema.java` |
| ModelKeeper | InferencePort, AdmissionGate, InstructionMeter par une étape de reprise | `application/ModelKeeper.java` |
| InputBound | JDK | `domain/InputBound.java` |
| InstructionMeter | InstructionCounts, InstructionProbe, AdmissionGate | `application/InstructionMeter.java`, dernier échec de chaque profil et attente d'une période de rafraîchissement avant une nouvelle mesure ; ports dans `domain/InstructionCounts.java` et `domain/InstructionProbe.java` |
| OllamaInstructionProbe | InstructionProbe, RuntimeCheck, EngineHttp | `ollama/OllamaInstructionProbe.java` |
| OllamaAdapter | InferencePort, GenerationPort, FragmentSink, ModelProfile, SummaryPrompt, ChatBody, OutputCheck, InputBound, InstructionCounts, RuntimeCheck, EngineHttp, EngineLoad | `ollama/OllamaAdapter.java`, destination dans `ollama/EngineAddress.java`, borne de réponse dans `ollama/BoundedBody.java`, lignes d'une réponse en flux dans `ollama/EngineLines.java` |
| ChatBody | RuntimeRule, ChatMessage, OutputSchema | `ollama/ChatBody.java` |
| RuntimeCheck | ModelProfile, RuntimeStates, EngineHttp | `ollama/RuntimeCheck.java`, lecture des condensés et de la version dans `ollama/EngineModels.java`, commune aux vecteurs : un modèle nommé sans étiquette y est cherché sous `:latest` ; temps restant dans `ollama/Deadlines.java` |
| OllamaEmbeddings | EmbeddingPort, EngineHttp, EngineLoad | `ollama/OllamaEmbeddings.java` |
| EngineLoad | ModelLoad, EngineHttp | `ollama/EngineLoad.java` ; présence en mémoire lue par `ollama/EngineModels.java` |
| EngineHttp | Ollama | `ollama/EngineHttp.java` |
| ModelProfile | RuntimeRule | `domain/ModelProfile.java`, stratégie dans `domain/PromptStrategy.java`, messages dans `domain/ChatMessage.java`, statuts dans `domain/ProfileStatus.java`, versions du moteur dans `domain/EngineVersion.java` |
| ManifestReader | ModelProfile, VectorProfile, Jackson YAML, SnakeYAML | `watchtower/ManifestReader.java` |

`rest/GatewayFactory.java` assemble ces objets à partir de `rest/GatewayConfig.java`, que lisent `ClientSettings`, `UsageSettings` et `ProfileSettings`, avec le profil lu par `ManifestReader` ou le modèle de base. Chaque `Client` y reçoit sa part, `ClientLimits` : les valeurs communes, ou les siennes. Une valeur sans sens arrête le démarrage. Le jeton d'une application et son jeton suivant (`heimdall.clients.<alias>.next-token`, facultatif) y désignent le même `Client` : une file et un quota pour les deux. Un jeton répété, vide, de moins de 32 caractères, porteur d'un caractère hors de l'ASCII visible ou dont la valeur ne se résout pas arrête le démarrage en nommant ses clés (JET-03, JET-05, JET-06) ; une opération absente de `Operations` aussi (CFG-02). La politique vectorielle nomme `heimdall.vectors.reference-version` et soit un modèle, `heimdall.vectors.model`, soit un manifeste d'embeddings, `heimdall.vectors.profile-manifest` ; les deux, ou aucun des deux, arrêtent le démarrage (VEC-11). `heimdall.vectors.equivalent-versions` est facultative. Sans politique, `EmbedUseCase` n'a pas de moteur approuvé et refuse par 503 `UNAVAILABLE` chaque lot valide d'un client qui a le droit `vectors` ; un jeton inconnu reçoit 401 et un client sans ce droit 403. Chaque usage de génération d'un client (`heimdall.clients.<alias>.generation.<usage>.*`) y devient une `GenerationRoute`, à partir d'un modèle de base ou d'un manifeste lu par `ManifestReader` ; une route incomplète, contradictoire ou vers un modèle cloud arrête le démarrage. Un manifeste, du résumé, d'un usage ou des vecteurs, n'est admis que si son statut figure dans `heimdall.profiles.admitted-statuses` et s'il déclare le condensé de son runtime (PID-01, PID-02, [ARCH-011](../adr/ARCH-011-identite-du-profil-servi.md)). L'échéance (`max-total`) et la longueur de sortie (`max-output-length`) d'un usage restent sous deux plafonds, `heimdall.generation.max-total-ceiling` et `heimdall.generation.max-output-length-ceiling`, égaux par défaut aux valeurs communes ; une valeur nulle, négative ou au-delà arrête le démarrage en nommant la clé de l'usage et celle du plafond (BRN-03). `rest/Lifecycle.java` demande ces objets au démarrage, ce qui refuse une destination interdite avant la première demande, refuse une échéance totale ou un plafond d'échéance qui atteint le délai d'inactivité, et lance `ModelKeeper`.

### Accès au moteur sous Compose

**Type** : `C4Component` · **Portée** : profil Docker Compose · **Exigences** : MOT-08 · [ARCH-016](../adr/ARCH-016-moteur-hors-de-portee-des-applications.md)

```mermaid
C4Component
    title Accès au moteur — profil Compose

    System_Ext(applications, "ARGOS, MINOS et JARVIS", "Applications en conteneur")
    Person(exploitant, "Exploitant", "Installe et qualifie les modèles")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    Container(relais, "Relais", "Node.js", "Publie la passerelle, destination fixe")
    Container_Boundary(passerelle, "Passerelle") {
        Component(resources, "Ressources HTTP", "Jakarta REST", "Authentifient et valident")
        Component(adapter, "OllamaAdapter", "Java, paquet ollama", "Seul appelant du moteur")
    }

    Rel(applications, relais, "Demandent une opération", "HTTP/JSON, jeton")
    Rel(relais, resources, "Porte la demande", "TCP")
    Rel(resources, adapter, "Transmettent une demande admise")
    Rel(adapter, ollama, "Demande une inférence", "HTTP/JSON, réseau interne")
    Rel(exploitant, ollama, "Administre", "ligne de commande dans le conteneur")
```

Aucune relation ne va des applications au moteur : le réseau la rend impossible, pas une consigne. Le relais n'est pas un bloc du code Java ; il appartient au déploiement ([chapitre 7](07-vue-deploiement.md#73-profil-docker-compose)).

## 5.3 Niveau 3 — Code

**Type** : UML `classDiagram` · **Portée** : admission, schéma de réponse, ports d'inférence et vectoriel, signature et stratégie de prompt

```mermaid
classDiagram
    class SummarizeUseCase {
        +authorize(token) Recognised
        +execute(client, text, schema, receivedAtNanos) Summary
    }
    class EmbedUseCase {
        +authorize(token) Recognised
        +execute(client, texts, receivedAtNanos) Embedding
    }
    class Operations {
        +SUMMARY String
        +VECTORS String
        +GENERATION String
        +METRICS String
        +OFFERED Set~String~
    }
    class ClientPolicy {
        +MIN_TOKEN_LENGTH int
        +authorize(token, operation) Recognised
    }
    class DeclaredToken {
        <<record>>
        key
        value
        client
        rank
    }
    class Recognised {
        <<record>>
        client
        rank
    }
    class TokenRank {
        <<enumeration>>
        CURRENT
        NEXT
    }
    class InputText {
        +accepts(text) boolean
    }
    class Blank {
        +matches(text) boolean
    }
    class Admitter {
        +admit(client, operation, receivedAtNanos) Admission
        +admit(client, operation, receivedAtNanos, maxTotal) Admission
    }
    class Deadline {
        <<record>>
        receivedAtNanos
        maxTotal
        +remaining() Duration
    }
    class Admission {
        +remaining() Duration
        +queued() Duration
        +engine() Duration
        +close() void
    }
    class RequestMetrics {
        +record(client, operation, outcome) void
        +recordAdmitted(client, operation, queued, engine) void
        +snapshot() Snapshot
    }
    class Client {
        <<record>>
        +alias() String
        +limits() ClientLimits
    }
    class ClientLimits {
        <<record>>
        +queued() int
        +hourlyQuota() int
    }
    class ClientQuota {
        +reserve(client) Reservation
    }
    class Reservation {
        +giveBack() void
    }
    class AdmissionGate {
        +enter(client) Place
        +acquire(maxWait) Permit
        +active() int
        +queued() int
    }
    class Place {
        +await(maxWait) Permit
    }
    class Permit {
        +close() void
    }
    class InferencePort {
        <<interface>>
        +summarize(text, schema, remaining, loading) Answer
        +ready(remaining) boolean
        +reachable(remaining) boolean
        +modelLoad() ModelLoad
    }
    class Answer {
        <<interface>>
    }
    class EmbeddingPort {
        <<interface>>
        +identity(remaining) EngineIdentity
        +holdsModel(remaining) boolean
        +embed(texts, remaining) List
    }
    class VectorPolicy {
        +dimension() OptionalInt
        +engine(identity) String
    }
    class VectorProfile {
        <<record>>
        model
        dimension
        +requireAdmitted(admitted)
        +state(identity) State
    }
    class RuntimeStates {
        +require(profile, id, version, state)
    }
    class VectorBatch {
        +checked(vectors, expectedCount, declaredDimension) VectorBatch
    }
    class VectorSignature {
        +of(model, dimension, engine) VectorSignature
    }
    class OutputSchema {
        +of(definition) OutputSchema
        +accepts(value) boolean
    }
    class ModelKeeper {
        +start() void
        +ready(remaining) boolean
        +close() void
    }
    class ModelLoads {
        +start(load, operation) CompletableFuture
        +close() void
    }
    class ModelLoad {
        <<interface>>
        +done(remaining) boolean
        +run(limit) void
    }
    class EngineLoad {
        <<adapter>>
    }
    class OllamaAdapter {
        <<adapter>>
    }
    class OllamaEmbeddings {
        <<adapter>>
    }
    class ModelProfile {
        +messages(instruction, user) List~ChatMessage~
        +requireInstructionOwner(operation, instructionSet)
        +requireAdmitted(admitted)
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
    class RuntimeCheck {
        +require(profile, deadline)
    }
    class RuntimeRule {
        <<record>>
    }
    SummarizeUseCase --> ClientPolicy : vérifie le droit
    SummarizeUseCase --> InputText : vérifie le texte
    SummarizeUseCase --> Admitter : demande une place
    EmbedUseCase --> ClientPolicy : vérifie le droit
    EmbedUseCase --> InputText : vérifie chaque texte
    InputText --> Blank : refuse un texte blanc
    EmbedUseCase --> Admitter : demande une place
    EmbedUseCase --> EmbeddingPort : lit l'identité et demande les vecteurs
    EmbedUseCase --> VectorPolicy : lit le modèle et les versions
    EmbedUseCase --> RuntimeStates : retient l'état du runtime
    VectorPolicy --> VectorProfile : porte, ou aucun
    VectorProfile --> Qualification : porte
    EmbedUseCase --> VectorBatch : contrôle les vecteurs
    EmbedUseCase --> VectorSignature : calcule la signature
    Admitter --> ClientQuota : réserve avant l'attente
    Admitter --> AdmissionGate : prend une place
    Admitter --> Admission : délivre
    Admission --> Deadline : porte
    Admission --> Permit : tient puis rend
    Admission --> RequestMetrics : cumule ses durées
    ClientPolicy ..> DeclaredToken : contrôle sa longueur, garde son empreinte
    ClientPolicy --> Recognised : rend
    DeclaredToken --> Client : désigne
    Recognised --> Client : porte
    Recognised --> TokenRank : porte
    Client --> ClientLimits : porte sa part
    Client ..> Operations : droits choisis parmi
    ClientQuota ..> Client : compte par alias
    ClientQuota --> Reservation : délivre
    AdmissionGate ..> Client : choisit la file
    AdmissionGate --> Place : range dans la file
    SummarizeUseCase --> InferencePort : demande un résumé
    Place --> Permit : délivre à son tour
    ModelKeeper --> AdmissionGate : prend une place hors quota
    InferencePort <|.. OllamaAdapter : implémente
    EmbeddingPort <|.. OllamaEmbeddings : implémente
    InferencePort --> Answer : renvoie
    InferencePort --> OutputSchema : reçoit
    ModelKeeper --> InferencePort : échauffe le modèle
    ModelKeeper --> ModelLoad : charge et prolonge
    Admission --> ModelLoads : lance un chargement
    ModelLoads --> ModelLoad : exécute
    ModelLoad <|.. EngineLoad : implémente
    InferencePort --> ModelLoad : donne
    EmbeddingPort --> ModelLoad : donne
    OllamaAdapter --> ModelProfile : construit les messages
    OllamaAdapter --> RuntimeCheck : fait vérifier le runtime
    RuntimeCheck ..> Qualification : applique
    RuntimeCheck --> RuntimeStates : retient l'état du runtime
    ModelProfile --> Qualification : porte, ou aucune
    ModelProfile --> RuntimeRule : porte
```

Le rang d'un jeton ne sert qu'au journal : droits, file et quota viennent du `Client`, le même pour les deux jetons. `ClientPolicy` ne garde que les empreintes, et `DeclaredToken` n'imprime jamais sa valeur. `OutputSchema.accepts` refuse aussi, où qu'il soit dans la sortie, un nombre que JSON ne peut pas écrire (SCH-06).

### Règles communes des opérations

**Type** : UML `classDiagram` · **Portée** : types que le résumé et la génération partagent, et message du résumé · **Exigences** : Consignes parasites, PRS-07

```mermaid
classDiagram
    class RuntimeRule {
        <<record>>
        strategy
        contextTokens
        outputTokens
        +sendsOptions() boolean
        +acceptsRuntime(carriesInstruction) boolean
    }
    class PromptStrategy {
        <<enumeration>>
        EMBEDDED
        INJECTED
    }
    class ModelProfile {
        <<record>>
    }
    class GenerationRoute {
        <<record>>
    }
    class SummaryPrompt {
        <<record>>
        template
        +message(text) String
    }
    class OutputCheck {
        +COMMON_OUTPUT_LENGTH int
        +add(piece) void
        +requireContent() void
    }
    class Blank {
        +matches(text) boolean
    }
    class Answer {
        <<interface>>
    }
    class Text {
        <<record>>
        text
    }
    class Structured {
        <<record>>
        output
    }
    class ChatBody {
        <<record>>
        keepAlive
        seed
        +of(model, runtime, messages, schema, stream) Map
    }
    class OllamaAdapter {
        <<adapter>>
    }
    RuntimeRule --> PromptStrategy : déclare
    ModelProfile --> RuntimeRule : porte
    GenerationRoute --> RuntimeRule : porte
    ChatBody ..> RuntimeRule : lit les options permises
    OllamaAdapter --> ChatBody : fait construire la demande
    OllamaAdapter --> SummaryPrompt : demande le message
    OllamaAdapter --> OutputCheck : fait contrôler la sortie
    OutputCheck --> Blank : refuse une sortie blanche
    OllamaAdapter ..> Answer : renvoie
    Answer <|.. Text : implémente
    Answer <|.. Structured : implémente
```

`Answer.Text` porte le texte de toute opération ; la réponse HTTP le nomme `summary` pour un résumé et `text` pour une génération.

### Paquets

**Type** : `flowchart`, adaptation du diagramme de paquets UML · **Portée** : paquets de `io.heimdall.gateway`, existant

```mermaid
flowchart TD
    subgraph gateway["io.heimdall.gateway"]
        rest["rest<br/>HTTP et assemblage"]
        application["application<br/>cas d'usage"]
        ollama["ollama<br/>adaptateur du moteur"]
        watchtower["watchtower<br/>lecture des manifestes"]
        domain["domain<br/>règles et ports"]
    end
    rest --> application
    rest --> ollama
    rest --> watchtower
    rest --> domain
    application --> domain
    ollama --> domain
    watchtower --> domain
```

Toutes les flèches mènent à `domain`, qui ne dépend que du JDK : changer de moteur ne touche ni les règles ni les cas d'usage.

| Paquet | Dépendances permises, contrôlées par `ArchitectureTest` |
| --- | --- |
| `domain` | JDK seulement |
| `application` | `domain` |
| `rest` | `application`, `domain`, `ollama` et `watchtower` pour l'assemblage |
| `ollama` | `domain` |
| `watchtower` | `domain`, Jackson, SnakeYAML |

Le banc de mesure n'est pas un bloc de HEIMDALL : voir [sa documentation](../../benchmarks/README.md).

### Traçabilité

| Élément | Preuve | Question ouverte |
| --- | --- | --- |
| Composants | Fichiers cités ci-dessus | — |
| Client de référence | [`ContractExamplesTest`](../../../prototypes/java-client/src/test/java/io/heimdall/client/ContractExamplesTest.java), [`ArchitectureTest`](../../../prototypes/java-client/src/test/java/io/heimdall/client/ArchitectureTest.java), [essai contre la passerelle](../../benchmarks/essai-application.md) | Reprise par MINOS ou JARVIS (H-13, H-14) : non lancée |
| Réception d'une demande | [`BodyLimitTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/BodyLimitTest.java), [`SlowClientTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SlowClientTest.java), [`RequestLogTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestLogTest.java) | — |
| Composants vectoriels | [`VectorContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorContractTest.java), [`EmbedUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbedUseCaseTest.java), moteur simulé, puis [essai sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) | Refus d'une réponse incomplète d'un moteur réel : `Non déterminé` |
| Politique vectorielle tirée d'un profil | [`VectorProfileContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorProfileContractTest.java), [`VectorProfileStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorProfileStartupTest.java), [`VectorSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/VectorSettingsTest.java), [`ManifestReaderTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestReaderTest.java), [essai sur Ollama](../../benchmarks/h36/rapport.md) | Manifeste publié par Watchtower : `Non déterminé` |
| Composants de génération | [`GenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationContractTest.java), [`GenerateUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateUseCaseTest.java), [`GenerationRouteTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationRouteTest.java), [`GenerationSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationSettingsTest.java), [`ConversationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ConversationTest.java), [`GenerateStreamUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateStreamUseCaseTest.java), [`InteractiveGenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InteractiveGenerationContractTest.java), [`StreamDepartureTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/StreamDepartureTest.java), [`GenerationStreamTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationStreamTest.java), moteur simulé, puis mesures sur Ollama : [réponse entière](../../benchmarks/h32/rapport.md), [flux](../../benchmarks/h34/rapport.md) | Qualité des sorties, second modèle chargé : `Non déterminé` |
| Identité d'un profil | [`ProfileIdentityTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ProfileIdentityTest.java), [`ManifestContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestContractTest.java), [`ProfileStatusStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ProfileStatusStartupTest.java), [`RuntimeDeadlineTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ollama/RuntimeDeadlineTest.java), [essai avec le runtime d'Alfred](../../benchmarks/h35/rapport.md) | Runtime remplacé entre la vérification et l'appel : non vu avant la demande suivante |
| Compte des jetons d'une instruction | [`InputBoundTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InputBoundTest.java), [`InstructionMeterTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InstructionMeterTest.java), [`InstructionCountContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InstructionCountContractTest.java), [`InstructionRetryContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InstructionRetryContractTest.java), [essai avec Brainiac](../../benchmarks/h43/rapport.md) | Runtime qualifié par Watchtower : `Non déterminé` |
| Appel du moteur et règles communes | [`SummaryPromptTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryPromptTest.java), [`RuntimeRuleTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RuntimeRuleTest.java), [`OutputCheckTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/OutputCheckTest.java), [`GenerationReferenceTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationReferenceTest.java), [`SummaryReferenceTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryReferenceTest.java), [`ContractBoundsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ContractBoundsTest.java), [lectures mesurées](../../benchmarks/h50/rapport.md) | — |
| Isolation des applications | [`AdmissionGateTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AdmissionGateTest.java), [`ClientQuotaTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientQuotaTest.java), [`ClientIsolationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationTest.java), [`ClientSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ClientSettingsTest.java), [`ClientIsolationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java) | — |
| Remplacement d'un jeton | [`ClientPolicyTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientPolicyTest.java), [`ClientSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ClientSettingsTest.java), [`TokenRotationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/TokenRotationContractTest.java), [procédure rejouée](../../benchmarks/h40/rapport.md), moteur simulé | — |
| Refus d'une configuration au démarrage | [`LifecycleTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/LifecycleTest.java), [`ClientSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ClientSettingsTest.java), [`GenerationSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationSettingsTest.java), [`ClientPolicyTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientPolicyTest.java), [`ShortTokenStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ShortTokenStartupTest.java), [`ZeroDelayStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ZeroDelayStartupTest.java), [`SummaryTemplateStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryTemplateStartupTest.java), [`ManifestReaderTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestReaderTest.java) | — |
| Compteurs publiés, état par opération | [`RequestMetricsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestMetricsTest.java), [`MetricsContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MetricsContractTest.java), [`RequestIntakeTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/RequestIntakeTest.java), [`AvailabilityTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AvailabilityTest.java), [charge mixte](../../benchmarks/h37/rapport.md) | Mesures sous Compose : `Non déterminé` |
