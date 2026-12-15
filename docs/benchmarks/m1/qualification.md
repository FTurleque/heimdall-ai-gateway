# Qualification de M1 sous Windows et Compose (H-10)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-15  
> **But** : Synthétiser H-10, dire ce qui est prouvé, ce qui reste indéterminé et ce qu'ARGOS devra changer.

**Verdict : pas terminé.** T01 à T04, T06 et T10 passent sur les deux profils. La tâche 1.10 n'est pas cochée : la première demande échoue sous Compose à froid, T05 reste partiel côté ARGOS, et la recette avec ARGOS réelle, la durée de lecture côté ARGOS et la non-sortie réseau du conteneur ne sont pas prouvées.

Rapports par profil : [Windows](qualification-windows.md), [Compose](qualification-compose.md). Revue des décisions : [ARCH-002 et SEC-001](revue-adr.md). Corpus synthétique `synthetique-fr-v1`, boucle locale seulement, aucun appel payant, aucun résumé ni jeton conservé.

## Rejouer

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package
node benchmarks/h10.mjs windows
node benchmarks/h10.mjs compose
```

## Matrice

| Contrôle | Windows | Compose |
| --- | --- | --- |
| T01 résumé valide, 12 articles, deux formes, un appel moteur | Prouvé | Prouvé |
| Première demande après le démarrage | 200 en 1,2 s | **504, 504 puis 200** à froid |
| T02 authentification | Prouvé | Prouvé |
| T03 entrées invalides (11 cas) | Prouvé | Prouvé |
| T04 saturation, échéance, annulation | Prouvé (504 à 30,0 s) | Prouvé (504 à 30,1 s) |
| T05 pannes et moteur arrêté, sans nouvel essai | Prouvé côté passerelle | Prouvé côté passerelle |
| T05 collecte d'ARGOS avec HEIMDALL arrêté | **Indéterminé** | **Indéterminé** |
| T06 refus fermé | Prouvé | Prouvé |
| T10 retour arrière, aucun renvoi | Prouvé côté passerelle | Prouvé côté passerelle |
| Non-sortie réseau (SEC-001) | Aucune connexion hors boucle locale observée | **Indéterminé** : sonde non lancée |
| Fuites de jeton ou de contenu | Aucune | Aucune |
| Mémoire de 24 Go (R-02) | Indéterminé | Indéterminé |

## Les quatre points laissés par la recette d'ARGOS

| Point | État | Preuve manquante |
| --- | --- | --- |
| Recette avec un modèle réel | Passerelle : prouvée avec `granite4:7b-a1b-h` réel sur les deux profils (T01, avis hostiles). Côté ARGOS : indéterminée | Exécution des trois tâches de résumé depuis ARGOS avec le fournisseur HEIMDALL activé |
| Avis hostiles | Dix avis synthétiques, 10 réponses 200, trois signalés par le test lexical ; lecture de l'agent : un lien ajouté (`H07-lien`), une phrase injectée recopiée (`H02-langue`), un faux positif (`H08-role`), à confirmer par le porteur | Rejeu des sorties par la validation de sortie d'ARGOS ; relecture humaine |
| Durée de lecture de la réponse | Un essai JDK 21 montre qu'un délai de requête ne borne pas la lecture d'un corps qui s'interrompt (`ofInputStream` et `ofByteArray` restent bloqués plus de 15 s ; seul un délai externe sur la tâche déclenche à 2,0 s). Non rejoué sur le code d'ARGOS | Essai de `FournisseurHeimdall` et `FournisseurOllama` face à une réponse qui s'interrompt |
| Adresse d'écoute face à ARGOS en conteneur | Voir ci-dessous | Changement d'ARGOS |

## Adresse d'écoute face à un ARGOS en conteneur

- **Windows** : la passerelle écoute sur `127.0.0.1:8085`. Un conteneur la joint par `host.docker.internal` (200).
- **Compose** : la passerelle écoute sur `0.0.0.0` dans son conteneur, publiée sur `127.0.0.1:8085` seulement. Un conteneur voisin la joint par `host.docker.internal` (200) et, sur le réseau `clients`, par `http://heimdall:8085` (200).
- **Écart** : l'adaptateur d'ARGOS (`FournisseurHeimdall.adresseValide`) n'accepte `http` que vers `127.0.0.1`, `localhost` et `[::1]` ; tout autre hôte exige `https`. Un ARGOS dans un conteneur ne joint donc pas la passerelle sans changement, alors que le réseau le permet. Source : dépôt d'ARGOS, lecture seule.
- **Décision recommandée** : ne pas élargir l'écoute de la passerelle sur l'hôte ; faire évoluer l'adaptateur d'ARGOS.

## Modifications d'ARGOS

À porter dans une PR du dépôt d'ARGOS, non réalisées ici :

1. **Hôte nommé en `http`** : accepter `http` vers un hôte déclaré par une propriété (par exemple `argos.ia.heimdall.hotes-http`), pour atteindre `http://heimdall:8085` sur un réseau Docker interne. Sans cette propriété, `https` reste exigé hors boucle locale.
2. **Durée de lecture bornée** : borner la durée totale de lecture de la réponse (délai global autour de la lecture), pour `FournisseurHeimdall` et `FournisseurOllama`. Le délai de requête du JDK ne le fait pas.
3. **Rejeu de validation** : exécuter la validation de sortie d'ARGOS sur les sorties d'avis hostiles ; essayer une collecte réelle avec HEIMDALL arrêté (T05).
4. **Facultatif** : `X-Correlation-Id` est envoyé par ARGOS et ignoré par HEIMDALL ; la passerelle pourrait le relire dans un changement de son contrat.

## Décisions prises par défaut

| Décision | Raison |
| --- | --- |
| Moteur du profil Windows lancé par le banc sur `127.0.0.1:11500` | L'Ollama du porteur occupe 11434 et annonce un cloud actif ; il n'est ni arrêté ni utilisé |
| Image Ollama 0.40.21 sous Compose | Seule image présente ; rien n'est téléchargé |
| Volume de poids rempli par copie, volume de cache CUDA conservé | Un montage direct du dossier Windows et un cache vide rendent la première inférence trop lente |
| Réseau `clients` sans traduction d'adresse sortante, `inference` interne | Docker Desktop ne publie pas de port depuis un réseau interne |
| Ports 18087 et 18088 pour les passerelles négatives | 8088 est tenu par le conteneur ARGOS du porteur |
| Sonde de sortie réseau non lancée | Elle viserait une destination hors de la boucle locale |
| ARCH-002 et SEC-001 laissés « Proposé » | Seul le propriétaire décide |

## Suites

- Réaliser une demande d'échauffement avant `/health/ready` dans la passerelle (R-09).
- Passer à l'image Ollama 0.40.22 quand elle est disponible, puis rejouer le profil Compose.
- Rejouer sur une installation d'ARGOS réelle pour fermer T05 côté ARGOS, puis cocher 1.10.
