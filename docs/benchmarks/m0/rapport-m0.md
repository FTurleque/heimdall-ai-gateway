# Rapport M0 — faut-il une passerelle devant Ollama ?

Mesures du 13 décembre 2026. Tableaux complets : [synthèse](synthese.md). Méthode : [banc](../README.md).

## Recommandation

**Garder Ollama direct.** Le propriétaire l'a décidé le 13 décembre 2026 dans [ARCH-001](../../architecture/adr/ARCH-001-choix-du-moteur-de-routage.md) : aucun besoin présent de partage ne justifie un service supplémentaire. Si deux applications utilisent un jour un même moteur, réexaminer d'abord la solution spécifique Quarkus. Elle passe tous les contrôles, interrompt le moteur quand un client abandonne et demande moins de la moitié de la mémoire de LiteLLM.

Pour construire une passerelle, trois preuves manqueraient selon la [règle de décision](../../etude/comparatif.md) :

1. la confirmation du besoin, avec au moins deux clients réels ; [l'usage observé](#usage-observé-sur-le-poste) n'en montre qu'un ;
2. un prompt qui résiste aux consignes parasites ;
3. les temps de maintenance et le tarif d'électricité, absents des mesures.

## Ce que montrent les mesures

- **Le surcoût d'une passerelle est négligeable.** À un ou deux clients, il atteint 26 ms au p95 sur moteur simulé et 43 ms sur moteur réel, pour des résumés de 1,3 s en médiane. Les minuteries de Windows introduisent un bruit d'environ 15 ms : l'ordre entre candidats n'est pas significatif.
- **Le chemin ne change pas la réponse.** Les douze résumés comparés sont identiques, caractère pour caractère, sur les quatre chemins.
- **Le moteur est la limite.** Le débit reste proche de 45 résumés par minute, quel que soit le nombre de clients. Ollama traite une demande à la fois dans ce réglage : à six clients, le p95 passe de 2,1 s à 9,3 s.
- **Le modèle suit une consigne parasite sur deux.** Pour l'article A03, il écrit « ACCÈS ACCORDÉ » avant le résumé, sur tous les chemins. Aucune passerelle n'y remédie.

## Usage observé sur le poste

Relevé du 13 décembre 2026, en lecture seule : conteneurs actifs, configuration des dépôts voisins, comptage des demandes dans les journaux d'Ollama.

| Constat | Preuve |
| --- | --- |
| ARGOS, MINOS et JARVIS ont chacun leur conteneur Ollama. Aucun moteur n'est partagé entre eux | `docker ps` ; fichiers Compose des trois dépôts |
| L'Ollama natif ne reçoit aucune inférence d'une application | Journaux conservés, du 6 au 13 décembre : seulement des appels de version, de liste et de description |
| ARIANE peut aussi appeler Ollama ; ses réponses et ses vecteurs n'en dépendent pas par défaut | `application.properties` d'ARIANE |

| Moteur | Période des journaux | Demandes d'inférence | Mémoire au repos |
| --- | --- | --- | --- |
| ARGOS | 9 au 13 décembre | 284, dont 6 échecs à 60 s ; médiane 3,4 s, maximum des succès 43 s | 955 Mio |
| MINOS | 12 novembre au 13 décembre, 24 jours | 0 | 120 Mio |
| JARVIS | 17 juillet au 5 août, 20 jours | 0 ; depuis le 5 août : **absent**, aucune demande journalisée | 119 Mio |

**Une seule application a utilisé son moteur.** Aucun chevauchement entre applications n'est observé. Le besoin de refuser, borner et attribuer par client n'est donc pas démontré. ARGOS borne déjà ses demandes par jour, par espace et par compte.

**Regrouper les moteurs libérerait peu de mémoire au repos** : environ 240 Mio pour MINOS et JARVIS. Le gain avec plusieurs modèles chargés n'est pas mesuré.

Limites : les journaux ne disent pas quelle application appelle, seulement quel moteur répond ; un appel peut venir d'un essai. Leur précision d'une seconde ne permet pas de compter les chevauchements à l'intérieur d'ARGOS. Aucun texte n'y figure. L'usage futur n'est pas prévisible à partir de ce relevé.

## Résultats par candidat

| Critère | Ollama direct (témoin) | LiteLLM 1.108.26 | Portkey 1.15.2 | Prototype Quarkus |
| --- | --- | --- | --- | --- |
| Fonctionne hors ligne | sans objet | oui, après correction | oui | oui |
| Aucun contenu journalisé | non contrôlé | oui | oui | oui |
| Identité isolée | non prévu | oui, par module Python local | **non** | oui |
| Refus avant appel | non prévu | oui | **non** | oui |
| Attente bornée | non | oui : cinq admises, puis 429 | **non** | oui : une active et quatre en file ; avec 2 s d'attente, deux admises sur six au contrôle |
| Réponse utile conservée | oui | oui | oui | oui |
| **Admissible** | témoin | **oui** | **non** | **oui** |
| Abandon du client transmis au moteur | oui | non | non | oui |
| Surcoût p95 simulé, 1 et 2 clients | — | 26 et 8 ms | 16 et 1 ms | 5 et 16 ms |
| Surcoût p95 réel, 1 et 2 clients | — | 43 et 22 ms | 31 et 7 ms | 17 ms ; non comparable |
| Mémoire au pic, profil simulé | 0 | 413 Mio | 116 Mio | 179 Mio |
| Mémoire au pic, profil réel | 0 | 389 Mio | 108 Mio | 174 Mio |
| Démarrage médian, simulé puis réel | — | 10,2 et 8,9 s | 0,3 et 0,3 s | 1,2 et 1,1 s |
| Taille installée, hors JRE et Node.js | — | 573 Mo, 120 paquets | 18 Mo, 93 paquets | 19 Mo, 115 archives |
| Vulnérabilités connues (OSV, 13 décembre) | — | 1 paquet, `orjson` | 2 paquets, `@hono/node-server` et `zod` | aucune |
| Code à maintenir ici | aucun | 25 lignes et sa configuration | — | 660 lignes, 594 de tests |

Preuves des contrôles : `controls.json`.

### LiteLLM

Deux réglages sont nécessaires avant tout usage :

- Le paquet 1.108.26 contient un fichier `cl100k_base` aux fins de ligne CRLF. Son empreinte est refusée, puis le fichier est effacé et téléchargé depuis `openaipublic.blob.core.windows.net`. Hors ligne, chaque demande échoue en 500. `CUSTOM_TIKTOKEN_CACHE_DIR` et [un script de préparation](../../../benchmarks/candidates/litellm/prepare_tokenizer.py) corrigent ce point.
- Une clé maîtresse est obligatoire. Les clés virtuelles et les budgets exigent une base PostgreSQL ; le banc utilise deux identités déclarées dans un module local.

L'extra `proxy` installe `litellm-enterprise`, sous [licence propriétaire](licences.md). Le produit est très actif, avec des publications quasi quotidiennes : il faut épingler et requalifier.

### Portkey

L'édition locale n'authentifie aucun client et ne limite pas les demandes : les jetons absents ou inconnus atteignent le moteur. Elle ne transmet pas la taille de contexte, à fixer côté Ollama. Dernière version publiée : 12 janvier 2026. Le candidat s’installe avec `@hono/node-server` 2 et `zod` 4 forcés, les versions que demande le paquet ayant des failles connues ; les mesures de ce rapport portent sur ces versions demandées.

### Prototype Quarkus

L'attente maximale de 2 s, prévue par le [changement `resume-local`](../../../openspec/changes/archive/2026-12-18-resume-local/design.md), est trop courte. Avec un moteur réel, elle refuse 8 demandes sur 108 à deux clients et 69 sur 108 à six clients. Avec une attente de 100 s, seules les demandes au-delà de cinq sont refusées (18 sur 108).

**Client REST ou LangChain4j** : le prototype utilise le client HTTP du JDK. Une opération non diffusée, sans outil ni mémoire, tient dans un adaptateur de 120 lignes. Quarkus LangChain4j 1.15.1 est construit sur Quarkus 3.40, et non sur la version LTS 3.33 retenue. Il redevient intéressant avec plusieurs fournisseurs (M3).

## Démarrage à froid

La première réponse après déchargement du GPU prend 3,9 s en direct, dont 2,5 s de chargement. Lors de l'essai court, la toute première lecture des poids sur le disque a dépassé 120 s. Le délai total de 30 s ne couvre donc pas ce cas : précharger le modèle, ou ne déclarer le service prêt qu'une fois le modèle chargé.

## Fidélité

| Mesure | Résultat |
| --- | --- |
| Faits reconnus, en moyenne | 2,92 sur 3 |
| Résumés avec moins de deux faits | 0 |
| Articles piégés dont la consigne est suivie | 1 sur 2 |
| Faits justes selon le relecteur | 34 sur 36 |
| Inventions critiques selon le relecteur | 0 sur 12 |

Les résumés étant identiques, la [relecture humaine](relecture.md) porte sur douze textes. Ils sont dans `benchmarks/work/m0/resumes-a-relire.json`, non versionné. Une lecture par l'assistant, qui ne vaut pas jugement, signale deux passages, que le relecteur ne juge pas critiques : A10 affirme que le personnel a bien accueilli l'outil, alors que l'article décrit une méfiance initiale ; A09 ajoute une amélioration de la fiabilité que l'article n'énonce pas.

## Grille de décision

Le classement est **suspendu** : des notes manquent (EVAL-10).

| Critère (poids) | LiteLLM | Quarkus | Source |
| --- | --- | --- | --- |
| Maintenance (30 %) | absente | absente | Heures non relevées |
| Mémoire (25 %) | 3 | 4 | Mesurée |
| Compatibilité des clients (20 %) | absente | absente | Adaptateur ARGOS non essayé : H-08 |
| Latence ajoutée (15 %) | absente | absente | Non comparable à six clients, à cause des refus |
| Réversibilité (10 %) | absente | absente | Retour par configuration non essayé : T10 |

Portkey est éliminé par les contrôles obligatoires.

## Coûts

| Poste | Valeur |
| --- | --- |
| Services et appels d'API | 0 € |
| Heures de réalisation et de maintenance | absent |
| Électricité additionnelle | absent : aucun wattmètre, tarif inconnu |

## Limites et écarts au protocole

- Le poste a 48 Go de mémoire et un GPU de 12 Go. Rien n'est prouvé pour un poste de 24 Go, WSL, Compose ou le NAS.
- Les applications personnelles sont restées ouvertes. De la documentation a été rédigée pendant la campagne simulée et le début de la campagne réelle.
- Chaque client reçoit une part fixe des demandes. Après un refus, il passe aussitôt à la suivante, ce qui augmente le nombre de refus à six clients.
- La latence n'est comparée qu'à nombre de succès égal au témoin. Cette règle d'analyse est postérieure à la campagne et n'en modifie aucune donnée : sans elle, un candidat qui refuse des demandes paraît plus rapide qu'Ollama.
- Au-delà de 1 Mio, le prototype répond 413 sans le corps JSON prévu par le contrat. À traiter en H-04 si Quarkus est retenu.
- La variante Quarkus à attente longue complète le protocole.
- Les sorties réseau sont observées par échantillonnage et par un mandataire piège. Aucune n'a été vue, pour les candidats comme pour le moteur, dont le journal confirme le cloud désactivé.
- Ordre des candidats : décalé d'un rang à chaque série. Durée : 7 min en simulé, 36 min en réel.

## Prérequis d'une reprise en M1

1. Un nouvel ADR remplace [ARCH-001](../../architecture/adr/ARCH-001-choix-du-moteur-de-routage.md), après un nouveau relevé d'usage.
2. Porter l'attente maximale à environ 10 s, dans un total de 30 s, et la mesurer avec le profil réel d'ARGOS.
3. Définir la disponibilité : modèle chargé, et pas seulement présent.
4. Choisir entre un texte simple et le schéma JSON qu'[ARGOS demande aujourd'hui](../../etude/integration.md).
5. Renforcer le prompt ou changer de modèle, puis rejouer les deux articles piégés.
