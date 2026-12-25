# Design

**Profil** : complet

## Context

Besoin : `proposal.md`. Le moteur traite une demande à la fois dans le réglage mesuré ; à six clients, le p95 passe de 2,1 s à 9,3 s (`docs/benchmarks/m0/rapport-m0.md`).

[Existant vérifié] `domain/AdmissionGate.java` est un sémaphore équitable, commun aux résumés, aux lots de vecteurs et à l'échauffement du modèle. `application/Admitter.java` y accède sans transmettre le client.

## Goals / Non-Goals

**Goals:** équité entre applications, refus compréhensible.

**Non-Goals:** augmenter le débit du moteur.

## Composants et contrats

| Bloc | Responsabilité |
| --- | --- |
| Politique par application | Quota et taille de file, lus dans la configuration du serveur |
| Admission | Une file par application, tour de rôle, retrait des demandes annulées ou expirées |
| Compteurs | Demandes admises et refusées, par application et par motif |

Codes 429 : `BUSY` existe ; `QUOTA_EXHAUSTED` s'ajoute au contrat.

Valeurs communes (ARCH-008, accepté) : file de 4 demandes, quota de 600 demandes admises par heure. Une application peut les remplacer dans la configuration du serveur. L'heure s'ouvre à la première demande admise.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Où vivent le quota et les files ? | Identité et admission, Assemblage et configuration | ISO-01, ISO-02, ISO-03 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Que reçoit chaque application quand la première sature ? | Réception HTTP, Identité et admission | ISO-01, ISO-03, ISO-04 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Quels types portent quota et file ? | Identité et admission | ISO-01, ISO-03 | `docs/architecture/arc42/05-vue-blocs.md` |
| États | UML | Par quels états passe une demande ? | Identité et admission | ISO-01, ISO-02, ISO-03 | `docs/architecture/diagrams/local-summary.md` |
| Activité | flowchart, adaptation UML | Quelle demande est servie ensuite ? | Identité et admission | ISO-01, ISO-02, ISO-03 | `docs/architecture/arc42/08-concepts-transverses.md` |
| Paquets | flowchart, adaptation UML | Non applicable : les types ajoutés restent dans `domain`, sans dépendance nouvelle | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ajoutés | — | — | — |
| Déploiement | C4 | Non applicable : même processus, mêmes ports, mêmes secrets | — | — | — |
| Contexte | C4 | Non applicable : les applications et le moteur sont ceux d'arc42 §3 | — | — | — |
| Stockage | entité-relation | Non applicable : compteurs en mémoire (D3) | — | — | — |

### Où vivent le quota et les files ?

**Type** : `C4Component` · **Portée** : cible, sauf mention « existant » · **Exigences** : ISO-01, ISO-02, ISO-03

```mermaid
C4Component
    title Isolation des clients — parties touchées

    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")
    System_Ext(minos, "MINOS", "Recherche sémantique dans le code")

    Container_Boundary(passerelle, "Passerelle") {
        Component(requestIntake, "RequestIntake", "Java", "Existant : reçoit toute opération et traduit les refus")
        Component(clientPolicy, "ClientPolicy", "Java", "Existant : reconnaît le client et son droit")
        Component(gatewayConfig, "GatewayConfig", "Quarkus", "Modifié : quota et taille de file par client")
        Component(admitter, "Admitter", "Java", "Modifié : transmet le client à l'admission")
        Component(clientQuota, "ClientQuota", "Java", "Cible : compte les demandes admises par période")
        Component(admissionGate, "AdmissionGate", "Java", "Modifié : une file par client, servies à tour de rôle")
    }

    Rel(argos, requestIntake, "Demande un résumé", "HTTP/JSON")
    Rel(minos, requestIntake, "Demande des vecteurs", "HTTP/JSON")
    Rel(requestIntake, clientPolicy, "Vérifie le droit par le cas d'usage")
    Rel(requestIntake, admitter, "Demande une place par le cas d'usage")
    Rel(admitter, clientQuota, "Vérifie le quota")
    Rel(admitter, admissionGate, "Prend une place")
    Rel(gatewayConfig, clientQuota, "Règle")
    Rel(gatewayConfig, admissionGate, "Règle")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Les deux opérations passent déjà par `Admitter` : l'isolation s'y ajoute une fois, sans toucher aux ressources ni aux adaptateurs du moteur.

### Que reçoit chaque application quand la première sature ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : ISO-01, ISO-03, ISO-04

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant minos as MINOS
    participant admitter as Admitter
    participant clientQuota as ClientQuota
    participant admissionGate as AdmissionGate
    participant ollama as Ollama

    argos->>admitter: Demande autorisée
    admitter->>clientQuota: Quota d'ARGOS ?
    alt Quota épuisé
        clientQuota-->>argos: 429 QUOTA_EXHAUSTED
    else File d'ARGOS pleine
        admitter->>admissionGate: Place pour ARGOS ?
        admitter->>clientQuota: Rend le quota réservé
        admissionGate-->>argos: 429 BUSY
    else Attente ou échéance dépassée
        admissionGate-->>argos: 429 BUSY ou 504 TIMEOUT
    else Place obtenue
        admissionGate->>ollama: Inférence d'ARGOS
        ollama-->>argos: Résultat, place rendue
    end
    minos->>admitter: Demande autorisée
    admitter->>clientQuota: Quota de MINOS ?
    admitter->>admissionGate: Place pour MINOS ?
    admissionGate->>ollama: Inférence de MINOS au tour suivant
    ollama-->>minos: Résultat, place rendue
```

Aucune issue d'ARGOS ne change celle de MINOS, sauf l'attente du traitement en cours.

### Quels types portent quota et file ?

**Type** : `classDiagram` (UML) · **Portée** : cible, noms de `ClientQuota` et de ses méthodes proposés · **Exigences** : ISO-01, ISO-03, ISO-04

```mermaid
classDiagram
    class Admitter {
        +admit(client, receivedAtNanos) Permit
        +remaining(receivedAtNanos) Duration
    }
    class ClientQuota {
        +reserve(client) void
        +giveBack(client) void
    }
    class AdmissionGate {
        +acquire(client, maxWait) Permit
        +active() int
        +queued() int
    }
    class Permit {
        +close() void
    }
    class Client {
        <<record>>
    }
    class GatewayFailure {
        +code() Code
    }
    Admitter --> ClientQuota : vérifie avant l'attente
    Admitter --> AdmissionGate : prend une place
    AdmissionGate --> Permit : délivre
    ClientQuota ..> Client : compte par alias
    AdmissionGate ..> Client : choisit la file
    ClientQuota ..> GatewayFailure : quota épuisé
    AdmissionGate ..> GatewayFailure : BUSY
```

`AdmissionGate` et `ClientQuota` restent des classes du domaine : aucun port, car aucun second adaptateur n'est prévu (ARCH-007, accepté).

### Par quels états passe une demande ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : ISO-01, ISO-02, ISO-03

```mermaid
stateDiagram-v2
    state "En attente dans la file de son application" as attente
    state "Active" as active
    state "Refusée" as refusee
    state "Terminée, place rendue" as terminee
    [*] --> refusee: quota épuisé
    [*] --> refusee: file de l'application pleine
    [*] --> attente: admise
    attente --> active: tour de l'application
    attente --> refusee: attente ou échéance dépassée
    attente --> terminee: client parti
    active --> terminee: réponse, panne ou départ
    refusee --> [*]
    terminee --> [*]
```

La différence avec l'existant tient à deux transitions : le refus de quota, et le tour de l'application à la place de l'ordre d'arrivée global.

### Quelle demande est servie ensuite ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : ISO-01, ISO-02, ISO-03

```mermaid
flowchart TD
    D(["Demande authentifiée"]) --> Q{"Quota restant ?"}
    Q -->|Non| RQ["429 QUOTA_EXHAUSTED"]
    Q -->|Oui| F{"File de l'application pleine ?"}
    F -->|Oui| RF["429 BUSY"]
    F -->|Non| E["En attente dans sa file"]
    E --> T["Tour de rôle entre files non vides"]
    T --> M(["Moteur"])
```

Le quota se vérifie avant l'attente : une demande refusée n'occupe jamais une place.

## Decisions

- **D1 — Tour de rôle simple**, sans poids. Écarté : pondération par application, sans besoin mesuré. [Existant vérifié] `java.util.concurrent.Semaphore`, déjà utilisé, sert par ordre d'arrivée et ne connaît pas de groupe d'appelants ; aucune dépendance déclarée n'offre de file équitable par clé.
- **D2 — Quota compté en demandes admises.** Il se réserve avant l'attente et se rend si la file est pleine : un refus ne consomme rien. Une demande admise puis abandonnée reste comptée. Écarté : jetons du moteur, connus seulement après l'inférence.
- **D3 — Compteurs en mémoire**, remis à zéro au redémarrage. [Proposition] Suffisant en local et gratuit ; `acces-distant` impose un stockage durable pour l'argent.

## Sécurité et confidentialité

L'application vient du jeton, jamais du corps. Un refus ne dit rien des autres applications.

## Concurrence et admission

Le total en attente est borné par la somme des files, donc par le nombre d'applications déclarées. L'attente annoncée ne dépend pas de ce total : 10 s au plus dans un total de 30 s. L'échauffement du modèle garde sa place active, hors de tout quota.

## Observabilité

Étiquettes : alias de l'application, motif. Jamais de texte ni d'identifiant de demande.

## Vérification

| Exigence | Preuve |
| --- | --- |
| ISO-01, ISO-04 | Test de contrat à deux jetons sur moteur simulé, sur le modèle de `SummaryContractTest` |
| ISO-02, ISO-03 | Test à horloge et moteur simulés, puis charge mixte du banc sur moteur simulé |

PIT sur l'admission : aucune mutation qui supprime un refus ne survit.

## Migration Plan

Les valeurs communes s'appliquent sans configuration ; une application au besoin différent reçoit les siennes. Retour : fournisseur direct de chaque application, ou annulation du commit.

## Risks / Trade-offs

- [Quota perdu au redémarrage] → accepté en local, documenté.
- [Files trop courtes] → mesurer avant de fixer, comme pour l'attente de 2 s jugée trop courte en M0.

## Open Questions

Aucune : période, valeurs, code et compte commun aux opérations sont dans ARCH-008 (accepté). La charge de MINOS et de JARVIS reste `Non déterminé` ; H-13 et H-14 la relèvent et révisent les valeurs.
