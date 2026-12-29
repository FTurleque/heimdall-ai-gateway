# Essayer une application sans GPU

La vraie passerelle répond, devant le moteur simulé du banc : une application essaie son adaptateur sans GPU, sans modèle et sans Docker. Les sorties sont fabriquées. L'essai montre comment l'adaptateur se comporte, jamais ce qu'un modèle écrit.

## Démarrer

Prérequis : Node.js 24.15 ou plus récent en version 24, ou 26 et suivantes, un JDK 21 désigné par `JAVA_HOME` ou `HEIMDALL_JAVA_HOME`, Maven 3.9.

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package
node benchmarks/essai-application.mjs
```

| Adresse | Rôle |
| --- | --- |
| `http://127.0.0.1:18098` | Passerelle, celle que l'application appelle |
| `http://127.0.0.1:18099` | Moteur simulé, pour provoquer une panne |

Le script s'arrête par Ctrl+C, ou à la création de `benchmarks/work/ARRET`, et n'arrête que ses processus. Il refuse un port occupé. Journal de la passerelle : `benchmarks/work/logs/essai-application.log`.

## Applications déclarées

Les jetons sont fictifs et ne valent que pour cet essai.

| Jeton | Droits | Ce qu'il permet d'essayer |
| --- | --- | --- |
| `jeton-fictif-essai-jeton-fictif-essai` | `summary`, `vectors`, `generation`, `metrics` | Chaque opération ; usage `fiche` à l'échéance commune, usage `courte` à l'échéance de 2 s |
| `jeton-fictif-quota-jeton-fictif-quota` | `summary`, une demande par heure | Le refus `QUOTA_EXHAUSTED` et `Retry-After`, dès la seconde demande |
| `jeton-fictif-restreinte-jeton-fictif-restreinte` | `metrics` | Le refus `FORBIDDEN` d'une inférence |

Les deux usages mènent à un modèle de base : la demande porte une `instruction`. Une autre déclaration se fait dans `SETTINGS` du [script](../../benchmarks/essai-application.mjs), selon le [fichier des clients](../etude/exploitation.md#fichier-des-clients).

## Provoquer une panne

Envoyer un objet JSON par `POST` à `http://127.0.0.1:18099/_sim/config`. Le réglage reste jusqu'au suivant.

```powershell
Invoke-RestMethod -Method Post -Uri http://127.0.0.1:18099/_sim/config -ContentType application/json -Body '{"mode":"erreur"}'
```

| Corps | Ce que reçoit l'application |
| --- | --- |
| `{"mode":"ok","coupe_apres":0}` | Retour au fonctionnement normal |
| `{"mode":"erreur"}` ou `{"mode":"coupure"}` | 503 `UNAVAILABLE` |
| `{"mode":"malforme"}` | 502 `BAD_RESPONSE` |
| `{"mode":"blocage"}` | 504 `TIMEOUT` à l'échéance : 2 s pour l'usage `courte`, 30 s ailleurs |
| `{"coupe_apres":2}` | Un flux : deux fragments, puis l'événement `error` avec `UNAVAILABLE` |

Passerelle absente : arrêter le script.

## Essai rejoué

Le [client de référence](../developer/versions.md#client-de-référence) joue lui-même cette procédure, dans un second terminal :

```powershell
mvn -f prototypes/java-client/pom.xml test "-Dtest=LiveGatewayTest" "-Dheimdall.essai=true"
```

Relevé du 26 décembre 2026, sur le poste, JDK 21 et Windows, service en `0.9.0` : 9 essais, 0 échec, en 10 s. [`LiveGatewayTest`](../../prototypes/java-client/src/test/java/io/heimdall/client/LiveGatewayTest.java) y couvre :

- chaque opération, en texte, avec schéma et au fil de l'eau ;
- un espace vectoriel relevé, retrouvé, puis refusé quand un autre est attendu ;
- `UNAUTHENTICATED`, `FORBIDDEN`, `INVALID_INPUT`, `TOO_LARGE` et `QUOTA_EXHAUSTED` avec son délai ;
- les pannes du tableau ci-dessus, sur une réponse entière et sur un flux.

Le job « Prototype » rejoue cet essai sous Linux à chaque pull request ([contrôles](../developer/controles.md#contrôles-de-pull-request)) ; son premier résultat est `Non déterminé`. Avec une application réelle : `Non déterminé`.
