# 3. Contexte et périmètre

> **Version** : 1.10.1  
> **LastUpdate** : 2026-12-29  
> **But** : Fixer la frontière du système et décrire ses échanges avec les acteurs et systèmes externes.

## 3.1 Frontière du système

**Dans le périmètre** : identité de l'application, politique de destination, admission, erreurs stables, compteurs sans contenu, et trois opérations : résumé d'un texte, calcul de vecteurs et signature de leur espace ([essayés sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md)), génération à partir de la consigne d'une application ([mesurée](../../benchmarks/h32/rapport.md)). L'essai du 18 décembre 2026 qualifie le profil avec GPU, pas le processeur seul.

**Hors périmètre** : droits des utilisateurs, quotas par espace, documents, index vectoriels, pertinence et mode dégradé. Ils restent dans les applications clientes.

## 3.2 Diagramme C4 — Niveau 1 · Contexte

**Type** : `C4Context` · **Portée** : HEIMDALL et son environnement immédiat · M1 est retenu par [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md), les relations M2 par [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md) ; la passerelle les sert, aucune application M2 n'est adaptée. Les relations M3 ne sont pas décidées

```mermaid
C4Context
    title Diagramme de contexte — HEIMDALL

    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")
    System_Ext(minos, "MINOS", "Recherche sémantique dans le code")
    System_Ext(jarvis, "JARVIS", "Recherche documentaire et conversation")

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")
    System(heimdall, "HEIMDALL", "Contrôle l'accès des applications au moteur")

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    System_Ext(distant, "Fournisseur distant", "Facultatif, soumis à autorisation")

    Rel(exploitant, heimdall, "Configure et surveille", "fichier local, HTTP")
    Rel(argos, heimdall, "Demande un résumé (M1) ou un texte (M2)", "HTTP/JSON")
    Rel(minos, heimdall, "Demande des vecteurs (M2)", "HTTP/JSON")
    Rel(jarvis, heimdall, "Demande des vecteurs ou un texte (M2)", "HTTP/JSON")
    Rel(heimdall, ollama, "Demande une inférence", "HTTP/JSON")
    Rel(heimdall, distant, "Transmet si autorisé (M3)", "HTTPS")

    UpdateRelStyle(exploitant, heimdall, $offsetX="0", $offsetY="55")
    UpdateRelStyle(heimdall, ollama, $offsetX="-40", $offsetY="45")
    UpdateRelStyle(argos, heimdall, $offsetX="-60")
    UpdateRelStyle(heimdall, distant, $offsetX="30", $offsetY="30")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

NEXUS et MORPHEUS ne figurent pas dans cette vue : leur usage éventuel se décide en M3 (H-18). ARIANE, qui peut appeler Ollama, n'est rattachée à aucun jalon.

## 3.3 Contexte métier

| Acteur ou système | Échange | Sens | Données | Jalon |
| --- | --- | --- | --- | --- |
| Exploitant | Configuration, sondes et compteurs | aller-retour | Jetons, alias, limites ; compteurs par application et état des opérations | M1, compteurs en M2 |
| ARGOS | Résumé d'un article ; texte produit selon sa consigne | aller-retour | Texte, schéma de réponse facultatif, résumé ; consigne et sortie | M1, génération en M2 |
| MINOS | Vecteurs | aller-retour | Extraits de code, vecteurs et leur signature | M2 |
| JARVIS | Vecteurs et texte | aller-retour | Documents, questions, consigne, vecteurs et leur signature, sortie | M2 |
| NEXUS | Compression facultative du contexte | à décider | Contexte de code | M3 |
| MORPHEUS | Aide facultative à la rédaction | à décider | Spécifications | M3 |
| Ollama | Inférence | depuis HEIMDALL | Texte, consigne, conversation ; résumé, vecteurs, sortie | M1, vecteurs et génération en M2 |
| Fournisseur distant | Inférence autorisée | depuis HEIMDALL | Selon la politique | M3 |

## 3.4 Contexte technique

| Interface | Protocole | Format | Authentification | Disponibilité attendue |
| --- | --- | --- | --- | --- |
| `POST /v1/summaries` | HTTP, boucle locale | JSON, 64 Kio au plus | Jeton porteur par application | `Non déterminé` ; le client supporte l'absence |
| `POST /v1/vectors` (M2, [essayée sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md), profil GPU qualifié) | HTTP, boucle locale | JSON, 256 Kio au plus | Jeton porteur par application, opération `vectors` | `Non déterminé` ; sans politique vectorielle configurée, 503 `UNAVAILABLE`, une fois passés les refus 401 et 403 |
| `POST /v1/generations` (M2, [mesurée sur moteur simulé et sur Ollama](../../benchmarks/h32/rapport.md) ; [flux mesuré à part](../../benchmarks/h34/rapport.md)) | HTTP, boucle locale | Demande JSON, 64 Kio au plus ; réponse JSON, ou événements `text/event-stream` quand la demande les accepte | Jeton porteur par application, opération `generation` et usage déclaré pour l'application | `Non déterminé` ; aucune application ne l'appelle |
| `GET /v1/metrics` | HTTP, boucle locale | JSON : compteurs et durées, sans contenu | Jeton porteur, droit `metrics` | Celle du processus ; les compteurs repartent de zéro au redémarrage |
| `GET /health/live`, `GET /health/ready` | HTTP, boucle locale | Code de statut ; état de chaque opération pour `ready`, sans nom d'application | Aucune | Celle du processus |
| Ollama `POST /api/chat`, `POST /api/generate`, `POST /api/show`, `GET /api/ps`, `GET /api/status` ; pour un profil publié, `GET /api/tags`, `GET /api/version` | HTTP, boucle locale ou hôte nommé par l'exploitant | JSON, réponse bornée à 1 Mio, davantage pour un usage dont la longueur de sortie dépasse 4 000 points de code | Aucune | Celle du poste |
| Ollama `POST /api/embed`, `GET /api/ps`, `GET /api/status`, `GET /api/tags`, `GET /api/version` (M2, [essayés sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md)) | HTTP, boucle locale ou hôte nommé par l'exploitant | JSON | Aucune | Celle du poste |

Les appels directs que font aujourd'hui les clients sont décrits dans l'[étude d'intégration](../../etude/integration.md).

### Traçabilité

| Élément | Preuve | Question ouverte |
| --- | --- | --- |
| Contrat | [OpenAPI](../../api/heimdall.yaml) ; `POST /v1/generations` est exposée par `rest/GenerationResource.java` et `GET /v1/metrics` par `rest/MetricsResource.java`, prouvées sur moteur simulé (`GenerationContractTest`, `MetricsContractTest`) ; `POST /v1/vectors` est exposée par `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/rest/VectorResource.java`, prouvée sur moteur simulé ([`VectorContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorContractTest.java)) et [essayée sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) | Refus d'une réponse incomplète d'un moteur réel : `Non déterminé` |
| Appel au moteur | `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/ollama/OllamaAdapter.java` (résumé et génération), `ollama/OllamaEmbeddings.java` (vecteurs) | — |
