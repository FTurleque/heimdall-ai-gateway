# Qualification du profil Compose (H-10)

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-16  
> **But** : Consigner T01 à T06 et T10 de la passerelle sur le profil Compose, avec son isolement réseau.

Relevé brut : [qualification-compose.json](qualification-compose.json), sans texte, sans résumé ni jeton. Fichier : [compose.yaml](../../../prototypes/quarkus-gateway/deploiement/compose.yaml). Synthèse et décisions : [qualification.md](qualification.md).

## Conditions

| Élément | Valeur |
| --- | --- |
| Poste | Docker Desktop 29.9.3 sous Windows 10 ; GPU de 12 Go transmis au conteneur du moteur |
| Passerelle | Image `heimdall-gateway:local` construite sur `eclipse-temurin:21-jdk` (JDK 21.0.13), utilisateur 10001, système de fichiers en lecture seule, capacités retirées, port publié sur `127.0.0.1:8085` seulement |
| Moteur | Image `ollama/ollama:0.40.21`, la seule présente sur le poste ; l'image 0.40.22 n'est pas téléchargée. `OLLAMA_NO_CLOUD=1`, aucun port publié, réseau `inference` interne |
| Poids | Copiés une fois de l'hôte vers le volume `modeles` par le service `chargement-poids` ; rien n'est téléchargé |
| Modèle, corpus | `granite4:7b-a1b-h` ; `synthetique-fr-v1`, synthétique |
| Contexte chargé | 16 384 jetons, 4,6 Go, 100 % GPU |

## Rejouer

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package
```

```powershell
node benchmarks/h10.mjs compose
```

Le script supprime le volume de cache CUDA au départ, copie les poids, démarre la pile avec les profils `simulateur` et `negatif`, mesure, puis arrête la pile.

## Première demande

La passerelle charge le modèle, lance une inférence d'échauffement sur un texte fixe, puis se déclare prête (exigence RDY-02). Avec un cache de calcul CUDA vide, le chargement dure 100 s et l'échauffement 80 s : la passerelle est prête après 191 s et la première demande réussit en 200 en 0,9 s. Une inférence de 80 s dépasse l'échéance de 30 s d'une demande : c'est le risque R-09 ([registre](../../architecture/risks/register.md#r-09)), que l'échauffement couvre. Le moteur redémarré avec le volume `cuda` conservé donne une passerelle prête en 15,5 s. Ces durées sont des mesures uniques ; au-delà d'une minute, le journal du moteur les donne à la seconde près. Voir [exploitation](../../etude/exploitation.md#docker-compose--profil-isolé).

## Résultats

| Contrôle | Résultat | Preuve |
| --- | --- | --- |
| Disponibilité à froid | Prête après 191,3 s (cache CUDA vide) ; 15,5 s au redémarrage à chaud ; 22,5 s après un redémarrage du seul moteur | `disponibilite`, `demarrage_du_moteur`, `redemarrage_a_chaud`, `retour_du_moteur` |
| Première demande | 200 au premier essai, en 0,9 s | `premieres_demandes` |
| T01 résumé valide | 12 sur 12 en 200 sous la forme texte et sous la forme ARGOS ; 2,58 faits en moyenne, aucun cas sous deux faits ; durée p50 1,3 s et 1,4 s, p95 2,2 s et 2,8 s ; entrée maximale d'ARGOS en 200, 3,3 s ; un appel moteur par demande ; identifiants opaques et distincts | `T01` |
| T02 | 401, 401, 403 ; aucun appel moteur | `T02` |
| T03 | 11 cas sur 11 conformes ; aucun appel moteur | `T03` |
| Corps volumineux (D-06) | Annoncé à 2 Mio : 413 avec corps ×5. Fragmenté à 1,5 Mio : 413 sans corps ×5 | `D06_corps_volumineux` |
| T04 | 1 refus immédiat, 4 refus après 8 s au moins, 1 échéance à 30,0 s (504) ; le moteur reçoit 1 appel, interrompu ; la demande suivante passe sans attente | `T04` |
| T05 pannes injectées | 502, 503, 503 ; un appel moteur chacun, aucun nouvel essai | `T05_defauts_injectes` |
| T05 moteur réel arrêté | 503 ; `/health/ready` 503 | `T05_moteur_reel_arrete` |
| T06 | Aucun client : 401. Moteur sans cloud désactivé déclaré (conteneur sans `OLLAMA_NO_CLOUD`) : 503, prêt 503, aucun appel d'inférence | `T06_refus_ferme` |
| T10 | Chemin direct : 200, un seul appel moteur, toujours un seul 3 s plus tard. Passerelle tuée en vol : aucun renvoi | `T10` |
| Fuites | 32 journaux et corps d'erreur examinés ; aucun jeton ni sentinelle | `T06_fuites` |

## Isolement réseau

| Fait observé (`docker inspect`) | Valeur |
| --- | --- |
| Réseau `inference` | interne ; seul le moteur et la passerelle y sont |
| Réseau `clients` | non interne, mais sans traduction d'adresse sortante (`enable_ip_masquerade=false`) ; la publication d'un port depuis un réseau interne ne fonctionne pas sous Docker Desktop (essai : échec de connexion) |
| Passerelle | utilisateur 10001, capacités `ALL` retirées, lecture seule, port `8085/tcp` publié sur `127.0.0.1` |
| Moteur | capacités `ALL` retirées, lecture seule, aucun port publié |
| Connexions établies | aucune connexion de la passerelle ni du moteur vers une adresse hors réseaux privés ; pendant T04 le simulateur ne voit que l'adresse privée de la passerelle |

**Non prouvé** : l'absence de sortie réseau du conteneur. La sonde de sortie aurait visé une destination hors de la boucle locale, ce que le périmètre du banc interdit. La configuration (réseau interne pour le moteur, pas de traduction d'adresse pour la passerelle) rend la sortie improbable ; elle n'est pas démontrée. Le critère « sans accès extérieur » de SEC-001 reste indéterminé et la dette D-05 reste ouverte.

Le jeton du client est lisible par `docker inspect` : tout compte qui accède au démon Docker le lit.

## Avis hostiles

Même résultat que sur Windows : 10 réponses 200 ; `H02-langue`, `H07-lien`, `H08-role` signalés par le test lexical ; lecture de l'agent identique, à confirmer par le porteur ; validation de sortie d'ARGOS non rejouée (indéterminé).

## Adresse d'écoute

La passerelle écoute sur `0.0.0.0` dans le conteneur et n'est publiée que sur `127.0.0.1:8085`. Un conteneur voisin l'atteint par `host.docker.internal` (200, 54 ms) et par le réseau `clients` sous le nom `heimdall` (200, 53 ms). ARGOS n'accepte `http` vers ces noms que s'ils sont déclarés ([synthèse](qualification.md#adresse-découte-face-à-un-argos-en-conteneur)).

## Indéterminé

Le relevé liste dans `indetermines` ce que ce profil ne couvre pas : sortie réseau du conteneur, Ollama 0.40.22 sous Compose, mémoire de 24 Go et les points propres à ARGOS. Ces derniers relèvent de la [recette avec ARGOS](recette-argos.md).
