# Dossier d’architecture logicielle — HEIMDALL

Organisation [arc42](https://arc42.org/overview), vues [C4](https://c4model.com/) et UML en Mermaid. Cible proposée pour le pilote.

## 1. Objectifs et parties prenantes

Le développeur veut un seul moteur utilisable sur PC. Le responsable de chaque application conserve la maîtrise des données et du mode dégradé. L’exploitant doit pouvoir expliquer un refus sans lire les contenus. Ordre des priorités — confidentialité, continuité métier, maîtrise de la charge, simplicité d’exploitation.

## 2. Contraintes

Poste Windows de 24 Go partagé avec les IDE, Docker Desktop et WSL. GPU et mémoire disponibles inconnus. Le PC doit fonctionner seul. Une instance de passerelle et un moteur préinstallé suffisent au pilote. Aucune hypothèse de haute disponibilité ou de quota distribué.

## 3. Contexte C4 — systèmes

```mermaid
flowchart TD
    U["Utilisateur"] --> A["ARGOS"]
    D["Exploitant"] -->|Politique locale| H["HEIMDALL"]
    A -->|Résumé| H
    B["MINOS et JARVIS"] -.->|Vecteurs M2| H
    H -->|Inférence locale| O["Ollama"]
    H -.->|Autorisation M3| C["Fournisseur distant"]
    H -->|Mesures agrégées| D
```

## 4. Stratégie

Un seul contrat client, versionné et étroit. Local par défaut, aucune reprise automatique. Comparer les moteurs de routage derrière le même banc d’essai. Démarrer sans base de données pour le prototype Quarkus. Un proxy tiers peut avoir ses propres dépendances, à comptabiliser.

## 5. Blocs C4 — conteneurs et composants

```mermaid
flowchart TD
    A["Adaptateur ARGOS"] -->|JSON et jeton| G
    subgraph H["HEIMDALL · processus unique"]
        G["API REST"] --> I["Identité et validation"]
        I --> P["Politique de traitement"]
        P --> Q["Admission et échéance"]
        Q --> F["Adaptateur fournisseur"]
        I --> T["Compteurs bornés"]
        Q --> T
        F --> T
    end
    K["Configuration locale protégée"] --> I
    K --> P
    F -->|HTTP interne| O["Serveur Ollama"]
    O --> V[("Poids locaux")]
```

### UML — dépendances logiques du prototype Java

```mermaid
classDiagram
    class Summarize {
      +execute(principal, text, deadline) Result
    }
    class Policy {
      +authorize(principal, task) Route
    }
    class Admission {
      +acquire(deadline) Permit
    }
    class InferencePort {
      <<interface>>
      +invoke(route, text, deadline) Result
    }
    class OllamaAdapter
    Summarize --> Policy
    Summarize --> Admission
    Summarize --> InferencePort
    InferencePort <|.. OllamaAdapter
```

Les DTO Ollama restent dans l’adaptateur. Le port exprime une opération bornée. Aucun SDK fournisseur dans le domaine. Un module Maven suffit au départ, avec tests ArchUnit interdisant les dépendances du domaine vers REST et les adaptateurs.

## 6. Exécution — UML de séquence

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

Une annulation en file retire le travail. En cours d’appel, interrompre le transport et garder le permis jusqu’à la terminaison locale du traitement. Une déconnexion ne prouve pas l’arrêt du calcul distant. Suspendre les nouvelles admissions si le moteur ne répond plus, puis sonder sa disponibilité sans génération. Le client continue sa collecte.

## 7. Déploiement

[Profils Windows, Compose et Synology](exploitation.md). Uniquement le point d’entrée authentifié pour les clients gérés. En mode PC natif, les autres processus du même utilisateur peuvent toujours joindre Ollama. Ce profil suppose un poste de confiance.

## 8. Concepts transversaux

- Identité dérivée du jeton, route issue de la politique serveur. Refuser toute propriété inconnue. Traiter le texte comme donnée non fiable, sans accès à des outils, fichiers ou URL. Afficher la réponse comme texte.
- Compter par alias client borné, opération, issue et modèle approuvé. Ne pas utiliser le texte ou l’identifiant de requête comme étiquette. Ne conserver ni corps, ni jeton, ni erreur brute. Appliquer le même contrôle aux traces des bibliothèques et du fournisseur.
- M3 uniquement — réserver atomiquement le coût maximal avant envoi dans une transaction par budget. Régulariser une seule fois après mesure. En cas de tarif inconnu, base indisponible ou solde insuffisant, refuser. Conserver la réservation en cas de réponse perdue jusqu’à rapprochement. Interdire les doublons par clé unique de demande et client.

## 9. Décisions

[ADR-0001 à ADR-0004](../adr/README.md). Toute acceptation exige une preuve reliée à la décision et une procédure de retour.

## 10. Scénarios de qualité

| Stimulus | Réponse vérifiable |
| --- | --- |
| Article confidentiel et moteur absent | Zéro transmission distante, réponse indisponible, collecte terminée |
| Six requêtes simultanées, moteur bloqué | Une active, quatre en attente au maximum, refus immédiat de la sixième |
| Texte ou secret sentinelle | Zéro occurrence dans journaux, métriques, traces et erreurs |
| Modèle de même dimension mais digest différent | Bascule refusée avant écriture |
| Deux demandes sur le dernier crédit | Une seule réservation si le montant ne couvre qu’un appel |

## 11. Risques et dette

| Risque | Indice précoce | Réponse et responsable proposé |
| --- | --- | --- |
| Pression mémoire | Pagination ou modèle fréquemment rechargé | Exploitation réduit contexte, concurrence ou modèle |
| Indisponibilité centrale | Hausse des 503 | Équipe cliente vérifie le mode dégradé et restaure le chemin précédent |
| Régression fournisseur | Réponse partielle ou schéma modifié | Maintenance bloque la mise à jour par tests de contrat |
| Données envoyées hors poste | Destination inconnue | Exploitation coupe la route et vérifie les sorties |
| Famine des petits clients | Attente par client divergente | M2 introduit files par client et tourniquet, puis rejoue la charge |

## 12. Glossaire

**Admission** — décision d’exécuter, attendre ou refuser une demande. **Digest** — empreinte identifiant un artefact précis. **Embedding** — vecteur numérique représentant une entrée. **Mode dégradé** — poursuite du métier sans résultat IA. **Route** — association approuvée entre capacité, fournisseur et modèle.
