# Vues — résumé local

> **Version** : 1.4.2  
> **LastUpdate** : 2026-12-29  
> **But** : Détailler, en UML, la validation, l'admission, le moteur et la réponse d'un résumé.

Capacité : [`local-summary`](../../../openspec/specs/local-summary/spec.md). Parties : Résumé, Identité et admission, Moteur et disponibilité.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, résumés](../arc42/05-vue-blocs.md#résumés-disponibilité-et-transport) |
| Séquence avec refus | [6.1](../arc42/06-vue-execution.md#61-scénario-nominal--résumer-un-article), [6.2](../arc42/06-vue-execution.md#62-scénario-derreur--demande-refusée-avant-inférence), [6.3](../arc42/06-vue-execution.md#63-scénario-derreur--moteur-en-panne), [6.4](../arc42/06-vue-execution.md#64-scénario-dexploitation--démarrer-et-vérifier) |
| Classes, paquets | Classes et paquets du [chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) |
| Cas d'utilisation | [Cas d'utilisation](#cas-dutilisation) |
| Activité | [Activité : du texte au moteur](#activité--du-texte-au-moteur), [Activité : contrôle de la sortie](#activité--contrôle-de-la-sortie), [Activité : gabarit refusé au démarrage](#activité--gabarit-refusé-au-démarrage) |
| États | [États : place d'admission](#états--place-dadmission), [États : disponibilité](#états--disponibilité) |
| Contexte, déploiement | [Chapitre 3](../arc42/03-contexte-perimetre.md), [chapitre 7](../arc42/07-vue-deploiement.md) |
| Stockage | Non applicable : ni texte ni résumé conservé |

## Cas d'utilisation

**Question** : Qui utilise le résumé ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : existant · **Exigences** : Résumé local, Autorisation, Disponibilité, Réversibilité

```mermaid
flowchart LR
    argos["ARGOS"]
    exploitant["Exploitant"]
    subgraph heimdall["HEIMDALL"]
        texte(["Obtenir un résumé en texte"])
        schema(["Obtenir un objet conforme à un schéma"])
        droit(["Vérifier le droit « summary »"])
        sondes(["Lire vivacité et disponibilité"])
    end
    direct(["Revenir au fournisseur direct"])
    argos --- texte
    argos --- schema
    exploitant --- sondes
    exploitant --- direct
    texte -.->|inclut| droit
    schema -.->|inclut| droit
```

Le retour au fournisseur direct se règle dans ARGOS : HEIMDALL n'y participe pas, il peut donc être arrêté.

## Activité : du texte au moteur

**Question** : Quand un texte part-il au moteur ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, après la [réception](request-intake.md) · **Exigences** : Validation, Admission, Consignes parasites, Confidentialité

```mermaid
flowchart TD
    debut(["Client autorisé"]) --> schema{"Schéma absent ou permis ?"}
    schema -->|Non| invalide["400 INVALID_INPUT"]
    schema -->|Oui| texte{"Texte non blanc,<br/>12 000 points de code au plus ?"}
    texte -->|Non| invalide
    texte -->|Oui| quota{"Quota de l'application<br/>restant ?"}
    quota -->|Non| epuise["429 QUOTA_EXHAUSTED"]
    quota -->|Oui| place{"Place obtenue ?"}
    place -->|"File de l'application pleine<br/>ou 10 s d'attente"| occupe["429 BUSY"]
    place -->|"30 s écoulées"| delai["504 TIMEOUT"]
    place -->|Oui| neutralise["Neutralise les balises du texte"]
    neutralise --> runtime{"Runtime conforme<br/>à la stratégie ?"}
    runtime -->|Non| indisponible["503 UNAVAILABLE"]
    runtime -->|Oui| contexte{"Borne haute<br/>dans le contexte ?"}
    contexte -->|Non| limite["422 CONTEXT_LIMIT"]
    contexte -->|"Seul le compte de<br/>l'instruction manque"| indisponible
    contexte -->|Oui| cloud{"Cloud du moteur<br/>déclaré désactivé ?"}
    cloud -->|Non| indisponible
    cloud -->|Oui| memoire{"Modèle en mémoire,<br/>au même contexte ?"}
    memoire -->|Oui| envoi(["Envoi à /api/chat"])
    memoire -->|Non| chargement{"Chargé avant l'échéance ?"}
    chargement -->|Oui| envoi
    chargement -->|"Non, le chargement continue"| delai
    chargement -->|Échec| indisponible
```

Le texte suit la règle `InputText`, commune aux vecteurs : longueur en points de code et blancs au sens du contrat. Tout refus précède l'envoi du texte. Un jeton couvre au moins un octet : la borne en octets majore donc le nombre de jetons, et un texte accepté n'est jamais tronqué par le contexte. L'instruction d'un profil `EMBEDDED` compte en jetons une fois mesurée par le moteur ([règle](prompt-strategy.md#activité--demande-acceptée-refusée-ou-différée)).

## Activité : gabarit refusé au démarrage

**Question** : Quand un gabarit est-il refusé ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `SummaryPrompt`, construit par `GatewayFactory` · **Exigences** : INJ-05, INJ-06

```mermaid
flowchart TD
    debut(["heimdall.engine.message-template"]) --> texte{"Contient {text}<br/>une seule fois ?"}
    texte -->|Non| refus(["Arrêt : clé et balises attendues nommées"])
    texte -->|Oui| ouvre{"Dernière balise article<br/>avant le texte ouvrante ?"}
    ouvre -->|Non| refus
    ouvre -->|Oui| ferme{"Première balise article<br/>après le texte fermante ?"}
    ferme -->|Non| refus
    ferme -->|Oui| chevron{"Chevron laissé ouvert<br/>contre le texte ?"}
    chevron -->|Oui| refus
    chevron -->|Non| accepte(["Démarrage"])
```

Une balise se reconnaît sans regard de casse ni d'espaces, dans le gabarit comme dans le texte neutralisé. Les mots autour des balises sont libres. Un chevron est laissé ouvert quand un `<` suit le dernier `>` qui précède le texte, ou que le premier `>` qui suit le texte arrive sans `<` entre eux : le texte `/article>` ou `</article` compléterait alors une balise que rien ne neutralise. Le message de refus ne reprend pas le gabarit. Réglage : [référence de configuration](../../etude/exploitation.md#référence-de-configuration).

## Activité : contrôle de la sortie

**Question** : Comment la sortie est-elle vérifiée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant · **Exigences** : Schéma de réponse facultatif, Indisponibilité

```mermaid
flowchart TD
    debut(["Réponse du moteur"]) --> taille{"1 Mio au plus et JSON lisible ?"}
    taille -->|Non| refus["502 BAD_RESPONSE<br/>aucun nouvel essai"]
    taille -->|Oui| fini{"Terminée par « stop » ?"}
    fini -->|Non| refus
    fini -->|Oui| contenu{"Non blanche,<br/>4 000 points de code au plus ?"}
    contenu -->|Non| refus
    contenu -->|Oui| demande{"Schéma demandé ?"}
    demande -->|Non| resume(["200 avec summary"])
    demande -->|Oui| conforme{"Objet conforme ?"}
    conforme -->|Non| refus
    conforme -->|Oui| output(["200 avec output"])
```

`OutputCheck` porte les deux règles, longueur sans les blancs de bord et sortie non blanche, pour le résumé comme pour la génération ; la règle `Blank` est celle de la demande. Une réponse tronquée par la limite de sortie est refusée, pas publiée comme un résumé complet.

## États : place d'admission

**Question** : Par quels états passe une place d'admission ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant, `AdmissionGate`, `ClientQuota` et `Admitter` · **Exigences** : Admission, VEC-09, ISO-01, ISO-02, ISO-03, CHM-02

```mermaid
stateDiagram-v2
    state "En attente dans la file de son application (4 au plus)" as attente
    state "Active (1 au plus pour le moteur)" as active
    state "Refusée" as refusee
    state "Retenue par un chargement" as retenue
    state "Rendue" as rendue
    [*] --> refusee: quota épuisé, 429
    [*] --> refusee: file de l'application pleine, 429
    [*] --> attente: admise
    attente --> active: place libre, tour de l'application
    attente --> refusee: attente maximale, 429
    attente --> refusee: échéance totale, 504
    attente --> rendue: client parti
    active --> rendue: réponse, panne, échéance ou client parti
    active --> retenue: échéance ou client parti pendant un chargement
    retenue --> rendue: chargement fini, réussi ou non, 5 min au plus
    refusee --> [*]
    rendue --> [*]
```

Résumés, lots de vecteurs, générations et échauffement partagent la place active. Les files non vides sont servies à tour de rôle, chacune dans l'ordre d'arrivée ; l'échauffement prend son tour hors de ces files et de tout quota. Choix de la demande suivante : [chapitre 8.12](../arc42/08-concepts-transverses.md#812-concurrence). Le permis se rend à la fin du traitement local, quelle qu'en soit l'issue : une déconnexion ne prouve pas l'arrêt du calcul dans le moteur.

## États : disponibilité

**Question** : Quand le service est-il prêt ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant, `ModelKeeper` et sonde `/health/ready` · **Exigences** : Disponibilité

```mermaid
stateDiagram-v2
    state "Chargement" as chargement
    state "Échauffement" as echauffement
    state "Prêt, modèle en mémoire (200)" as pret
    state "Prêt, modèle évincé (200)" as evince
    state "Moteur ou runtime absent (503)" as absent
    [*] --> chargement: démarrage
    chargement --> chargement: échec, reprise après 30 s
    chargement --> echauffement: modèle chargé
    echauffement --> chargement: échec, reprise après 30 s
    echauffement --> pret: inférence réussie
    pret --> evince: autre modèle chargé par une demande
    evince --> pret: résumé demandé
    pret --> absent: moteur arrêté, cloud actif ou runtime retiré
    evince --> absent: moteur arrêté, cloud actif ou runtime retiré
    absent --> chargement: moteur de retour après un arrêt constaté
    absent --> pret: runtime rétabli
    pret --> [*]: arrêt, 2 s au plus
```

La sonde répond 503 pendant le chargement et l'échauffement. L'échauffement réussi reste acquis jusqu'à un arrêt du moteur que le maintien constate ; la présence du runtime se relit à chaque sonde, sans regarder la mémoire. Le corps de la réponse donne aussi l'état des vecteurs et de la génération ([activité](service-observability.md#activité--état-des-opérations)).

## Activité : maintien du modèle

**Question** : Faut-il prolonger le modèle des résumés ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `ModelKeeper` · **Exigences** : CHM-03

```mermaid
flowchart TD
    debut(["30 s écoulées"]) --> echauffe{"Échauffement acquis ?"}
    echauffe -->|Non| charger(["Prendre la place, charger, échauffer"])
    echauffe -->|Oui| libre{"Place active libre ?"}
    libre -->|Non| rien(["Ne rien faire"])
    libre -->|Oui| joignable{"Moteur joignable ?"}
    joignable -->|Non| oublier(["Oublier l'échauffement"])
    joignable -->|Oui| memoire{"Modèle en mémoire,<br/>au même contexte ?"}
    memoire -->|Non| rien
    memoire -->|Oui| prolonger(["Prolonger, sous la place active"])
```

La place prise pendant la prolongation empêche qu'une demande évince le modèle entre la lecture et l'appel. Chacun des deux appels dure 2 s au plus : un moteur muet ne retient pas les demandes.

## Preuves

[`SummaryPromptTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryPromptTest.java), [`SummaryTemplateStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryTemplateStartupTest.java), [`SummaryTemplateContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryTemplateContractTest.java), [`OutputCheckTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/OutputCheckTest.java), [`SummaryContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryContractTest.java), [`SummarizeUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummarizeUseCaseTest.java), [`AdmissionGateTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AdmissionGateTest.java), [`ClientQuotaTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientQuotaTest.java), [`ClientIsolationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java), [`QueueCancellationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/QueueCancellationTest.java), [`ModelKeeperTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelKeeperTest.java), [`ModelLoadsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelLoadsTest.java), [`OutputSchemaTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/OutputSchemaTest.java), [mesures M1](../../benchmarks/m1/mesures-passerelle.md).
