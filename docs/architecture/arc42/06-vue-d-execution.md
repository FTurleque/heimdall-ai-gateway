# 6. Vue d'exécution

Les scénarios décrivent le contrat proposé, réalisé par le prototype M0.

## Comment une demande nominale, refusée ou saturée est-elle traitée ?

```mermaid
sequenceDiagram
    participant A as ARGOS
    participant H as HEIMDALL
    participant Q as Admission
    participant O as Ollama
    A->>H: POST /v1/summaries
    H->>H: Vérifier identité, taille et droit
    alt Droit absent
        H-->>A: 403 sans inférence
    else Droit acquis
        H->>Q: Demander une place
        alt Saturation
            Q-->>H: Refus
            H-->>A: 429
        else Place disponible
            Q-->>H: Permis
            H->>O: POST /api/chat, stream=false
            O-->>H: Réponse ou erreur
            H->>Q: Libérer après fin du traitement
            H-->>A: 200 ou erreur normalisée
        end
    end
```

## Que devient la demande quand le moteur est en panne ?

```mermaid
sequenceDiagram
    participant A as ARGOS
    participant H as HEIMDALL
    participant O as Ollama
    A->>H: POST /v1/summaries
    H->>O: POST /api/chat
    alt Connexion refusée
        O--xH: aucune réponse
        H-->>A: 503 UNAVAILABLE
    else Réponse invalide
        O-->>H: corps illisible ou tronqué
        H-->>A: 502 BAD_RESPONSE
    else Échéance dépassée
        H-->>A: 504 TIMEOUT
    end
    A->>A: Poursuivre la collecte sans résumé
```

Aucune répétition automatique et aucun repli distant.

## Quels états traverse une demande ?

```mermaid
stateDiagram-v2
    [*] --> Recue
    Recue --> Refusee: identité, droit ou format
    Recue --> EnFile: place en file
    Recue --> Refusee: file pleine
    EnFile --> Active: permis obtenu
    EnFile --> Expiree: attente maximale
    EnFile --> Annulee: client parti
    Active --> Terminee: réponse conforme
    Active --> EnErreur: panne, réponse invalide ou échéance
    Refusee --> [*]
    Expiree --> [*]
    Annulee --> [*]
    Terminee --> [*]
    EnErreur --> [*]
```

## Annulation

Une annulation en file retire le travail. En cours d'appel, HEIMDALL interrompt le transport et garde le permis jusqu'à la terminaison locale du traitement. Une déconnexion ne prouve pas l'arrêt du calcul. Cible proposée : suspendre les nouvelles admissions si le moteur ne répond plus, puis sonder sa disponibilité sans génération.
