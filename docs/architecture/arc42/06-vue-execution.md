# 6. Vue d'exécution

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-13  
> **But** : Montrer comment les blocs collaborent dans le temps, en marche normale, en erreur et en exploitation.

Les scénarios décrivent le prototype M0. Les noms sont ceux du [chapitre 5](05-vue-blocs.md).

## 6.1 Scénario nominal — résumer un article

**Déclencheur** : ARGOS envoie un texte. **Précondition** : modèle présent. **Résultat** : 200 avec un résumé.

**Type** : `sequenceDiagram` · **Portée** : demande acceptée

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant summaryResource as SummaryResource
    participant summarizeUseCase as SummarizeUseCase
    participant clientPolicy as ClientPolicy
    participant admissionGate as AdmissionGate
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant ollama as Ollama

    argos->>summaryResource: POST /v1/summaries
    summaryResource->>summarizeUseCase: Autorise le jeton
    summarizeUseCase->>clientPolicy: Vérifie le droit « summary »
    clientPolicy-->>summarizeUseCase: Client
    summaryResource->>summaryResource: Contrôle la taille et les champs du corps
    summaryResource->>summarizeUseCase: Exécute avec le texte
    summarizeUseCase->>admissionGate: Demande une place
    admissionGate-->>summarizeUseCase: Permis
    summarizeUseCase->>ollamaAdapter: Demande un résumé, temps restant
    ollamaAdapter->>ollama: POST /api/chat, stream=false
    ollama-->>ollamaAdapter: Réponse complète
    ollamaAdapter-->>summarizeUseCase: Résumé vérifié
    summarizeUseCase->>admissionGate: Rend le permis
    summarizeUseCase-->>summaryResource: Résumé et durées
    summaryResource-->>argos: 200 avec résumé
```

## 6.2 Scénario d'erreur — demande refusée avant inférence

**Détection** : avant tout appel à Ollama. **Effet** : code stable, aucune consommation. **Journal** : alias et issue, sans contenu. **Reprise** : décision du client.

**Type** : `sequenceDiagram` · **Portée** : refus

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant summaryResource as SummaryResource
    participant summarizeUseCase as SummarizeUseCase
    participant admissionGate as AdmissionGate

    argos->>summaryResource: POST /v1/summaries
    summaryResource->>summarizeUseCase: Autorise le jeton
    alt Jeton absent ou inconnu
        summaryResource-->>argos: 401 UNAUTHENTICATED
    else Opération interdite
        summaryResource-->>argos: 403 FORBIDDEN
    else Corps trop grand
        summaryResource-->>argos: 413 TOO_LARGE
    else Champ inconnu, texte vide ou trop long
        summaryResource-->>argos: 400 INVALID_INPUT
    else File pleine ou attente dépassée
        summarizeUseCase->>admissionGate: Demande une place
        admissionGate-->>summarizeUseCase: Refus
        summaryResource-->>argos: 429 BUSY
    end
    argos->>argos: Poursuit la collecte sans résumé
```

Un type de média inattendu donne 415 avant ces étapes. Un texte qui dépasse le contexte du modèle donne 422 après l'obtention d'une place.

## 6.3 Scénario d'erreur — moteur en panne

**Détection** : connexion, contenu ou échéance. **Effet** : 502, 503 ou 504. **Reprise** : aucune répétition et aucun repli distant.

**Type** : `sequenceDiagram` · **Portée** : panne d'Ollama

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant summaryResource as SummaryResource
    participant summarizeUseCase as SummarizeUseCase
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant ollama as Ollama

    argos->>summaryResource: POST /v1/summaries
    summaryResource->>summarizeUseCase: Exécute avec le texte
    summarizeUseCase->>ollamaAdapter: Demande un résumé, temps restant
    ollamaAdapter->>ollama: POST /api/chat
    alt Connexion refusée, coupée ou statut d'erreur
        ollama--xollamaAdapter: Échec
        summaryResource-->>argos: 503 UNAVAILABLE
    else Réponse illisible, vide ou tronquée
        ollama-->>ollamaAdapter: Corps non conforme
        summaryResource-->>argos: 502 BAD_RESPONSE
    else Échéance dépassée
        ollamaAdapter->>ollama: Interrompt le transport
        summaryResource-->>argos: 504 TIMEOUT
    end
    argos->>argos: Poursuit la collecte sans résumé
```

## 6.4 Scénario d'exploitation — démarrer et vérifier

**Contexte** : démarrage du poste. **Bonne fin** : `/health/ready` répond 200. **Point de non-retour** : aucun, le service ne modifie aucune donnée.

**Type** : `sequenceDiagram` · **Portée** : sondes du prototype

```mermaid
sequenceDiagram
    autonumber
    participant exploitant as Exploitant
    participant healthResource as HealthResource
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant ollama as Ollama

    exploitant->>ollama: Démarre avec OLLAMA_NO_CLOUD=1
    exploitant->>healthResource: GET /health/live
    healthResource-->>exploitant: 200, processus actif
    exploitant->>healthResource: GET /health/ready
    healthResource->>ollamaAdapter: Vérifie le modèle
    ollamaAdapter->>ollama: GET /api/tags
    alt Modèle présent
        ollama-->>ollamaAdapter: Liste contenant le modèle
        healthResource-->>exploitant: 200
    else Modèle absent ou moteur arrêté
        healthResource-->>exploitant: 503
    end
```

La sonde constate que le modèle est présent, pas qu'il est chargé ([D-04](../risks/register.md#d-04)).

## 6.5 Abandon du client

En file, la demande est retirée. Pendant l'appel, la passerelle interrompt le transport vers Ollama et rend le permis à la fin locale du traitement. Une déconnexion ne prouve pas l'arrêt du calcul dans le moteur.

### Traçabilité

| Élément | Preuve |
| --- | --- |
| Ordre des contrôles | `SummaryResource.java`, `SummarizeUseCase.java` |
| Refus et pannes | `SummaryContractTest`, [contrôles M0](../../benchmarks/m0/controls.json) |
| Collecte poursuivie par ARGOS | Hypothèse à valider : essai T05 avec ARGOS (H-08) |
