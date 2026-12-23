---
id: DATA-001
title: Compatibilité vectorielle
domain: data
rules: false
---

# Compatibilité vectorielle

> **En clair**
>
> - **Le problème.** Une recherche par vecteurs ne vaut que si tous les vecteurs de l'index viennent du même modèle, réglé de la même façon. Quand le modèle ou la version d'Ollama change, la recherche rend de mauvais résultats sans afficher la moindre erreur.
> - **La règle.** HEIMDALL calcule les vecteurs et rend avec eux une identité de l'espace, l'`id`. L'application note cet `id` avec son index. Avant chaque lecture ou écriture, elle compare l'`id` rendu à l'`id` noté.
> - **Si l'identité diffère.** L'application ne touche pas à l'index. Elle en construit un second sous le nouvel `id`, garde l'ancien jusqu'à la fin de la qualification, puis bascule.
> - **Pour MINOS et JARVIS.** Les deux applications s'adressent au même moteur : un même modèle leur rend la même identité, et un changement de moteur se voit chez les deux en même temps.
> - **Ce que cela coûte.** Un second index pendant la migration, et une mise à jour d'Ollama qui attend sa vérification avant d'être adoptée.

## Context

Deux modèles de même dimension peuvent produire des espaces incompatibles. Deux versions d'un moteur le peuvent aussi pour les mêmes poids, sans qu'aucun condensé du modèle change : entre Ollama 0.12.6 et 0.40.21, trois modèles sur quatre changent d'espace, et la similarité d'un même texte descend jusqu'à 0,36 ([mesure](../../benchmarks/m2/signature-vectorielle.md)).

MINOS et JARVIS possèdent déjà des index, dont la signature ne se reconstitue pas en entier ([intégration](../../etude/integration.md#index-vectoriels--ce-que-le-code-permet-de-savoir)).

### Critères de décision

| Critère | Pourquoi il compte |
| --- | --- |
| Détection d'une incompatibilité | Une recherche fausse ne produit aucune erreur |
| Retour immédiat | Un index réécrit ne se restaure pas sans copie |
| Stockage | Deux index coexistent pendant la migration |

La détection est le critère décisif : seule une option qui la garantit est recevable. Le surcoût de stockage est accepté en échange.

### Alternatives

Options étudiées le 13 décembre 2026. La situation actuelle est aussi l'option « ne rien faire ».

| Critère et seuil | Situation actuelle | Contrôle de la seule dimension | Réécriture en place | Signature versionnée et migration parallèle | Preuve |
| --- | --- | --- | --- | --- | --- |
| Incompatibilité détectée : toujours | non | non | non | oui | [Mesure](../../benchmarks/m2/signature-vectorielle.md) : dimension et condensés égaux, espaces différents |
| Retour immédiat : oui | sans objet | sans objet | non | oui | Analyse : l'ancien index est conservé |
| Stockage | inchangé | inchangé | inchangé | doublé temporairement | Analyse ; volume réel `Non déterminé` |

- **Ne rien faire** et **contrôle de la seule dimension** — écartés : l'incompatibilité passe inaperçue.
- **Réécriture en place** — écartée : ni détection, ni retour sans copie.

Analyse du 22 décembre 2026 : aucune hypothèse connue n'inverse le choix. Un moteur qui publierait lui-même une identité stable de son espace vectoriel simplifierait la signature.

## Decision

**Statut : Proposé (2026-12-13).** Décideur : propriétaire du projet.

Un index de vecteurs ne se lit et ne s'écrit qu'avec la signature sous laquelle il a été construit. Sans signature, ou avec une signature différente, l'accès est refusé et l'application migre vers un second index construit en parallèle.

**Règles**

1. Avant toute lecture et toute écriture, l'application compare la signature rendue par le service à celle de son index.
2. Si la signature manque ou diffère, l'application ne lit ni n'écrit l'index. Elle construit un second index sous la nouvelle signature et conserve l'ancien jusqu'à la fin de la qualification.
3. Une version du moteur est tenue pour différente tant que des vecteurs témoins n'ont pas montré le contraire. Sa qualification se fait à la main, selon les Do's ci-dessous.

**La signature d'un index** regroupe quatre informations, dont une seule vient de HEIMDALL :

| Information | Sens | Fournie par |
| --- | --- | --- |
| `id` | Identité de l'espace des vecteurs, rendue dans la réponse de `POST /v1/vectors` | HEIMDALL |
| Version de découpage | Règle par laquelle l'application coupe un document en textes | Application |
| Préfixe de tâche | Mot que certains modèles attendent devant le texte envoyé | Application |
| Distance | Mesure de proximité de l'index, le cosinus par exemple | Application |

**L'`id` change dès que l'un de ces cinq éléments change**, tous rendus par HEIMDALL :

| Élément | Sens |
| --- | --- |
| Condensé du manifeste du modèle | Identifie les poids, le gabarit et les paramètres exacts ; le nom ou l'étiquette du modèle n'en tient pas lieu |
| Dimension | Taille d'un vecteur |
| Normalisation | Norme des vecteurs rendus |
| Préparation | Ce que le service fait au texte avant l'appel au moteur : préfixe ajouté, rognage ou normalisation |
| Version de référence du moteur | Version d'Ollama qui nomme l'espace vectoriel, que partagent les versions qualifiées équivalentes |

Périmètre : la signature rendue par la passerelle, et les index des applications qui appellent `POST /v1/vectors`. Hors périmètre : le contenu des index, leur pertinence et le choix du découpage, qui restent chez les clients.

### Architecture et migration

HEIMDALL calcule et signe ; l'application compare et possède ses index. La passerelle ne lit ni n'écrit aucun index.

Diagramme de séquence. Portée : une application, la passerelle et l'index de l'application.

```mermaid
sequenceDiagram
    title Accès à un index selon la signature
    participant A as Application
    participant H as HEIMDALL
    participant I as Index de l'application
    A->>H: Demande les vecteurs d'un lot
    H-->>A: Rend les vecteurs et l'id
    A->>A: Compare la signature à celle de l'index
    alt Signature identique
        A->>I: Lit ou écrit
    else Signature absente ou différente
        A->>I: Construit un second index sous la nouvelle signature
        A->>A: Qualifie, puis bascule ses lectures
        Note over A,I: L'ancien index est conservé jusqu'à la fin de la qualification
    end
```

Ordre d'une migration, tiré des règles ci-dessus :

1. **Bloquer** lectures et écritures sur l'index dès que la signature manque ou diffère.
2. **Qualifier la version du moteur** sur les textes témoins, si elle seule a changé. Équivalente : l'accès reprend sans migration. Sinon : étape suivante.
3. **Construire** le second index sous la nouvelle signature.
4. **Qualifier**, puis basculer les lectures. L'ancien index est conservé jusqu'à la fin de la qualification. Critère de fin de la qualification : `Non déterminé`.

**Exemple** (valeurs synthétiques). Un index est construit sous la signature `<id-A>`, découpage `v1`, sans préfixe, distance cosinus. Le moteur passe à une version non qualifiée : le service rend `<id-B>`. Les règles 1 et 2 bloquent lectures et écritures sur l'index. Deux issues :

- Les vecteurs témoins montrent la version équivalente (cosinus d'au moins 0,999 pour chaque texte) : elle entre dans la liste des versions équivalentes, le service rend de nouveau `<id-A>` et l'accès reprend sans migration.
- Les vecteurs témoins montrent un autre espace, comme 0.12.6 face à 0.40.21 : l'application construit un index sous `<id-B>`, bascule ses lectures dessus à la fin de la qualification, et garde l'index sous `<id-A>` jusqu'à ce terme.

## Do's and Don'ts

### Do

- Comparer l'`id`, jamais le nom ou l'étiquette du modèle.
- Qualifier à la main une version du moteur sur des témoins synthétiques avant de la déclarer équivalente : cosinus d'au moins 0,999 pour chaque texte, à matériel égal.
- Inclure dans les témoins des textes proches de la limite de contexte et un texte en NFD.
- Conserver l'ancien couple lecteur/index jusqu'à la fin de la qualification.

### Don't

- Conclure à la compatibilité parce que la dimension ou le condensé du modèle sont égaux.
- Comparer des vecteurs bit à bit pour décider d'une compatibilité.
- Mélanger deux espaces vectoriels dans une recherche.

## Consequences

### Positive

- Une incompatibilité bloque avant toute écriture.

### Negative

- Stockage temporaire supplémentaire.
- Une mise à jour du moteur bloque lectures et écritures tant qu'elle n'est pas qualifiée.

### Neutral

- Les index et leur pertinence restent chez les clients.

### Risks

- **Mise à jour d'Ollama qui change l'espace vectoriel** ([R-11](../risks/register.md#r-11)) — réduit par la version de référence du moteur dans l'`id` et par la qualification manuelle.
- **Application qui ne compare pas la signature** — la passerelle ne peut pas l'empêcher ; réduit par l'essai T08 chez chaque client (H-13, H-14).
- **Réévaluation** : changement de modèle, de découpage, de moteur vectoriel ou de moteur d'inférence.

### Réversibilité

- **Procédure** : restaurer l'ancien couple lecteur/index. Les écritures intervenues depuis la bascule sont à rejouer ([ordre de migration](../../etude/integration.md#vecteurs--invariant-de-lecture-et-décriture)).
- **Seuil d'arrêt** : signature absente ou différente ; seuil de pertinence `Non déterminé`.
- **Responsable** : l'application propriétaire de l'index.
- **Contrôle d'intégrité** : la signature notée avec l'ancien index est celle que rend le service.
- **Coût** : deux index conservés pendant la qualification ; volume `Non déterminé`.
- **Point de non-retour** : la suppression de l'ancien index.

## Compliance and Enforcement

### Automated Enforcement

Dans la passerelle, `mvn -f prototypes/quarkus-gateway/pom.xml verify` exécute, sur moteur simulé :

- `VectorSignatureTest` : l'`id` change quand un élément composé change, et une version équivalente prend la version de référence.
- `VectorContractTest`, dont T08 : deux manifestes de même dimension donnent deux signatures ; un lot est refusé si le modèle ou le moteur change pendant la demande.

Aucun contrôle automatique ne couvre la comparaison faite par l'application avant d'accéder à son index.

### Manual Enforcement

- Comparer les signatures avant toute bascule.
- Lancer la comparaison entre versions du moteur (`docs/benchmarks/m2/comparer.mjs`) avant d'en déclarer une équivalente.
- Accepter la décision sur ces preuves : essai de signature incompatible et restauration (T08), rapport de pertinence, rapport de comparaison entre versions. La signature est [essayée sur deux modèles réels](../../benchmarks/m2/essai-reel-vecteurs.md) ; l'absence d'écriture dans l'index, la restauration et la pertinence restent indéterminées.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
| --- | --- | --- | --- | --- |
| Cosinus des textes témoins entre deux versions du moteur | Sous 0,999 pour un texte | Avant de déclarer une version équivalente | `Non déterminé` | Tenir la version pour différente |
| Signature rendue par le service | Absente ou différente de celle de l'index | Avant chaque lecture et écriture | Application | Refuser l'accès et construire un second index |
| Pertinence de la recherche | `Non déterminé` | `Non déterminé` | `Non déterminé` | `Non déterminé` |

## References

- Changement OpenSpec : [`contrat-vectoriel`](../../../openspec/changes/archive/2026-12-23-contrat-vectoriel/design.md) (H-12, échéance de revue de cette décision)
- Vues arc42 : [§8.3 Données](../arc42/08-concepts-transverses.md#83-données) · Scénario : [QS-04](../quality/scenarios.md#qs-04) · Risque : [R-11](../risks/register.md#r-11)
- Études : [comparaison entre versions d'Ollama](../../benchmarks/m2/signature-vectorielle.md) · [essai sur Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) · [invariant de lecture et d'écriture](../../etude/integration.md#vecteurs--invariant-de-lecture-et-décriture)
- Remplace : — · Remplacé par : —
