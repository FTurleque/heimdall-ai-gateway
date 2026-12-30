# Qualification de M1 sous Windows et Compose (H-10)

> **Version** : 1.2.0  
> **LastUpdate** : 2026-12-30  
> **But** : Synthétiser H-10, dire ce qui est prouvé et ce qui reste indéterminé.

**Verdict : terminé**, au sens de la tâche 1.10. T01 à T04, T06 et T10 passent sur les deux profils. La première demande réussit sous Compose avec un cache de calcul vide. La recette avec ARGOS passe, T05 compris. Les points listés sous [Indéterminé](#indéterminé) ne sont pas couverts.

Rapports : [Windows](qualification-windows.md), [Compose](qualification-compose.md), [recette avec ARGOS](recette-argos.md). Revue des décisions : [ARCH-002 et SEC-001](revue-adr.md). Corpus synthétique `synthetique-fr-v1`, boucle locale seulement, aucun appel payant, aucun résumé ni jeton conservé.

## Rejouer

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package
```

```powershell
node benchmarks/h10.mjs windows
```

```powershell
node benchmarks/h10.mjs compose
```

La recette avec ARGOS a ses propres [prérequis](recette-argos.md#rejouer).

## Matrice

| Contrôle | Windows | Compose |
| --- | --- | --- |
| T01 résumé valide, 12 articles, deux formes, un appel moteur | Prouvé | Prouvé |
| Première demande après le démarrage | 200 en 0,6 s | 200 en 0,9 s, cache de calcul vide |
| T02 authentification | Prouvé | Prouvé |
| T03 entrées invalides (11 cas) | Prouvé | Prouvé |
| T04 saturation, échéance, annulation | Prouvé (504 à 30,0 s) | Prouvé (504 à 30,0 s) |
| T05 pannes et moteur arrêté, sans nouvel essai | Prouvé côté passerelle | Prouvé côté passerelle |
| T05 collecte d'ARGOS avec HEIMDALL arrêté | Prouvé | Non essayé : la recette avec ARGOS porte sur le profil Windows |
| T06 refus fermé | Prouvé | Prouvé |
| T10 retour arrière, aucun renvoi | Prouvé côté passerelle | Prouvé côté passerelle |
| Non-sortie réseau (SEC-001) | Aucune connexion hors boucle locale observée | **Indéterminé** à la qualification ; vers le poste et la machine Docker, aucune sortie à l'[essai H-54](../h54/rapport.md) |
| Fuites de jeton ou de contenu | Aucune | Aucune |
| Mémoire de 24 Go (R-02) | Indéterminé | Indéterminé |

## ARGOS

| Point | État | Preuve |
| --- | --- | --- |
| Recette avec un modèle réel | Trois tâches de résumé produites à travers la passerelle | [Recette avec ARGOS](recette-argos.md) |
| Avis hostiles | Dix avis synthétiques, 10 réponses 200, trois signalés par le test lexical ; lecture de l'agent : un lien ajouté (`H07-lien`), une phrase injectée recopiée (`H02-langue`), un faux positif (`H08-role`), à confirmer par le porteur. ARGOS rejette un lien absent des entrées, pas une phrase injectée | [Tests d'ARGOS](recette-argos.md#points-prouvés-par-les-tests-dargos) |
| Durée de lecture de la réponse | Bornée par ARGOS | [Tests d'ARGOS](recette-argos.md#points-prouvés-par-les-tests-dargos) |
| Adresse d'écoute face à un ARGOS en conteneur | ARGOS l'autorise par déclaration ; non essayé | Voir ci-dessous |

## Adresse d'écoute face à un ARGOS en conteneur

- **Windows** : la passerelle écoute sur `127.0.0.1:8085`. Un conteneur la joint par `host.docker.internal` (200).
- **Compose** : la passerelle écoute sur `0.0.0.0` dans son conteneur, publiée sur `127.0.0.1:8085` seulement. Un conteneur voisin la joint par `host.docker.internal` (200) et, sur le réseau `clients`, par `http://heimdall:8085` (200).
- **Côté ARGOS** : `http` est accepté vers la boucle locale et vers les hôtes déclarés dans `ARGOS_IA_HEIMDALL_HOTES_HTTP` ([PR 330 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/330)) ; tout autre hôte exige `https`.

## Indéterminé

| Point | Preuve manquante |
| --- | --- |
| Sortie vers une destination extérieure au poste, sous Compose (SEC-001) | Témoin hors du poste ou journal d'un pare-feu sortant ([essai H-54](../h54/rapport.md#indéterminé)) |
| Absence de sortie sous Windows (SEC-001) | Essai sous une règle de pare-feu ([D-05](../../architecture/risks/register.md#d-05)) |
| Mémoire disponible de 24 Go (R-02) | Essai sur un poste de 24 Go |
| Ollama 0.40.22 sous Compose | Image absente du poste, non téléchargée |
| Port natif 11434 sous Windows | L'Ollama du porteur l'occupe et annonce un cloud actif |
| ARGOS du porteur, ARGOS en conteneur | Essai sur ces installations |
| Avis hostiles suivis | Relecture par le porteur |

## Décisions prises par défaut

| Décision | Raison |
| --- | --- |
| Moteur du profil Windows lancé par le banc sur `127.0.0.1:11500` | L'Ollama du porteur occupe 11434 et annonce un cloud actif ; il n'est ni arrêté ni utilisé |
| Image Ollama 0.40.21 sous Compose | Seule image présente ; rien n'est téléchargé |
| Volume de poids rempli par copie, volume de cache CUDA conservé | Un montage direct du dossier Windows et un cache vide rendent le démarrage lent |
| Échauffement par la passerelle avant de se déclarer prête | La première inférence d'un moteur au cache vide dépasse l'échéance d'une demande (choix du porteur, 16 décembre 2026) |
| Recette sur une ARGOS d'essai isolée | L'installation du porteur reste intacte (choix du porteur, 16 décembre 2026) |
| Réseau `clients` sans traduction d'adresse sortante, `inference` interne | Docker Desktop ne publie pas de port depuis un réseau interne |
| Ports 18087 et 18088 pour les passerelles négatives | 8088 est tenu par le conteneur ARGOS du porteur |
| Sonde de sortie réseau non lancée | Elle viserait une destination hors de la boucle locale |
| ARCH-002 et SEC-001 non modifiés par la qualification | Seul le propriétaire décide ([revue](revue-adr.md)) |

## Suites

- Passer à l'image Ollama 0.40.22 quand elle est disponible, puis rejouer le profil Compose.
- Décider de la suite d'ARCH-003 : sa remise en cause s'examine à H-10 (aucune deuxième application ne prévoit d'utiliser la passerelle).
