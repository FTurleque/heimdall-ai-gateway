# Journaux bornés et retour à la version précédente (H-49)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-29  
> **But** : Prouver la borne des journaux du profil Compose, rejouer le retour à la version précédente et consigner la mutation du code livré.

Changement `exploitation-bornee`. Références : [rapport H-29](../h29/rapport.md) et [rapport H-44](../h44/rapport.md#profil-compose).

**Conclusion** : les huit conteneurs relevés portent la borne de 10 Mio et trois fichiers, et aucun ne l'approche pendant la recette. Le retour à la version précédente sert de nouveau l'application avec la même configuration. Les statuts de la recette sont ceux de H-29 et de H-44. Avec un cache CUDA vide, la passerelle est prête plus tard que dans ces relevés, cause non établie.

## Méthode

```powershell
prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml verify -Pmutation "-DoutputFormats=HTML,XML"   # JDK 21
node benchmarks/h10.mjs compose h49 <étiquette de la version précédente>
```

- **Relevé** : [`qualification-compose.json`](qualification-compose.json), commencé le 29 décembre 2026 à 12 h 46 UTC. Il ne contient ni texte, ni résumé, ni jeton. Une première exécution, commencée à 12 h 22 UTC, n'examinait pas les fuites après le retour ; seule sa durée de démarrage à froid est citée.
- **Version livrée** : état de H-49 au moment de la recette, identifié par l'empreinte du jar ci-dessous.
- **Version précédente** : commit `b1f4b57` de `main`, construit par `mvnw clean package -DskipTests`, puis par le `build heimdall` de son propre Compose sous une autre `HEIMDALL_VERSION`. L'image est retirée après la recette.
- **Isolement** : projet Compose `heimdall-h10`, volumes et image propres, supprimés à la fin. Aucun téléchargement.
- **Poste** : Windows, 16 processeurs logiques, Docker Engine 29.10.2, Node.js 24.18.0, JDK 21.0.13.1, GPU de 12 Go. D'autres conteneurs tournent.

| Élément | Version livrée | Version précédente |
| --- | --- | --- |
| Image de la passerelle | `576373d87465` | `13d8e5ce23a3` |
| Empreinte du jar de l'application | `3fbc50f02dbd` | `129cbcefd142` |
| Moteur | Ollama 0.40.21, image `8079c3b9ed3c` | La même |

## Journaux

Borne lue par `docker inspect` dans chaque conteneur : pilote `json-file`, `10m`, trois fichiers. Verdict DPL-04 : réussi. Volume lu par `docker logs`, sans l'enveloppe que le pilote ajoute à chaque ligne, avant le redémarrage à chaud.

| Conteneur | Octets | Lignes |
| --- | ---: | ---: |
| `ollama` | 440 346 | 4 815 |
| `heimdall` | 13 216 | 63 |
| `ollama-cloud-actif` | 9 075 | 89 |
| `heimdall-sim` | 2 796 | 16 |
| `heimdall-sans-client` | 797 | 6 |
| `heimdall-cloud-actif` | 707 | 5 |
| `chargement-poids` | 64 | 1 |
| `simulateur` | 34 | 1 |

Le moteur écrit le plus : 0,4 Mio pour la recette entière, contre 30 Mio permis. La borne proposée est donc gardée. Un test du banc, `compose.test.mjs`, exige cette borne pour chaque service du Compose : il échoue si `logging` en est retiré. Une recette n'est pas une journée d'usage : ce volume-là reste indéterminé.

## Retour à la version précédente

[Procédure](../../etude/exploitation.md#revenir-à-la-version-précédente) rejouée à la fin de la recette, sur le moteur en marche et avec le même fichier des clients, dont les jetons ont 36 caractères.

| Étape | Relevé |
| --- | --- |
| Étiqueter l'image lue sur le conteneur en service | Étiquette neuve, posée |
| Arrêt de la passerelle, trois demandes envoyées 0,3 s plus tôt | 1,5 s ; trois connexions coupées, la dernière après 1,8 s |
| Demande pendant l'arrêt | Connexion refusée |
| Relance sous l'autre `HEIMDALL_VERSION`, sans construction ni téléchargement | `/health/ready` à 200 après 6,6 s ; l'image du conteneur est bien l'autre |
| Même jeton, puis jeton inconnu | 200, puis 401 |
| Relance de l'image gardée au premier temps | Même image que la version livrée, prête après 6,8 s, 200 |

Le scénario prévoit une demande en cours et deux en attente ; le relevé ne montre que trois coupures, pas cette répartition. La passerelle arrêtée ne laisse finir aucune demande : l'application reçoit une coupure, pas un code d'erreur. Le moteur gardait le modèle chargé : après un redémarrage du moteur, le retour prend aussi le temps d'un chargement.

La recette lance ces commandes Docker par son script. Hors d'elle, sont essayés la reconstruction de l'image antérieure et, en natif sur un dossier d'essai, la copie et le refus d'une destination existante. Reprendre le Compose du commit antérieur n'est pas rejoué.

### Clé inconnue de la version antérieure

Image de la version précédente, sans réseau ni moteur, jeton fictif, 29 décembre 2026. Observation ponctuelle, sans relevé JSON.

| Clé ajoutée | Démarrage |
| --- | --- |
| Aucune | Oui |
| `heimdall.clients.argos.inconnue`, `heimdall.engine.inconnue` ou `heimdall.inconnue`, dans le fichier des clients | Non, code 1 ; le journal nomme la clé, `SRCFG00050` |
| Les mêmes en variables d'environnement | Oui, sans effet |

## Recette

| Contrôle | Résultat |
| --- | --- |
| T01 | 24 réponses 200 sur 24 ; 2,58 faits en moyenne, aucun cas sous deux faits |
| Avis hostiles | 10 réponses 200 ; `H02-langue`, `H07-lien` et `H08-role` suivis, comme en H-29 |
| T02, T03, T04, T10, DPL-01, DPL-03 | Réussis |
| T05 | 502, 503, 503 sur pannes injectées ; 503 moteur arrêté |
| T06 | 401 et 503 ; aucune fuite dans 9 journaux, 28 corps d'erreur et 5 causes d'échec, retour de la passerelle compris. Hors examen : les cinq corps 413 de D06 et le journal du moteur recréé par le redémarrage à chaud |
| Jetons de la recette | Acceptés par la version livrée et par la précédente |

| Durée, mesure unique | H-29 | H-44 | H-49 |
| --- | ---: | ---: | ---: |
| Disponibilité, cache CUDA vide | 192,2 s | 149,1 s | 358,3 s |
| Redémarrage à chaud | 16,0 s | 14,1 s | 26,5 s |
| Retour du moteur | 23,6 s | 4,6 s | 8,2 s |

### Démarrage à froid

Mémoire du GPU lue par `nvidia-smi` juste avant chaque recette.

| Exécution | GPU occupé avant | Chargement | Échauffement | Disponibilité |
| --- | ---: | ---: | ---: | ---: |
| 12 h 22 UTC | 4 230 Mio sur 12 288 | 190 s | 180 s | 374,7 s |
| 12 h 46 UTC, relevé publié | 2 280 Mio sur 12 288 | 180 s | 170 s | 358,3 s |

Cause de l'écart avec H-29 et H-44 : non établie, pour le démarrage à froid comme pour le redémarrage à chaud. Deux exécutions ne disent rien de l'effet du GPU occupé.

## Mutation

Exécution faite avant la seconde recette ; depuis, seule une assertion d'`InstructionMeterTest` a changé, et ses 12 tests passent. 978 tests, 0 échec. PIT détruit 1 085 mutants sur 1 128, soit 96 %, dont 76 par expiration ; le seuil de 90 % tient. Phase PIT : 1 007 s ; commande complète : 23 min 33 s, pendant que d'autres contrôles tournaient.

| Paquet | Mutants détruits |
| --- | ---: |
| `rest` | 234 sur 243 |
| `ollama` | 255 sur 260 |
| `domain` | 391 sur 400 |
| `application` | 145 sur 165 |
| `watchtower` | 60 sur 60 |

- **Attente d'une mesure échouée** : tous ses mutants sont détruits, dont la condition inversée de chacun des deux contrôles, la borne décalée et la valeur rendue. PIT n'essaie pas le retrait d'un contrôle entier.
- **`application.InstructionMeter`** : cinq survivants contre quatre en H-47, tous sur le journal ou l'interruption rétablie d'un fil. La condition qui écrit un changement de cause compte deux comparaisons, donc deux survivants.
- **Écarts avec [H-47](../h47/rapport.md#survivants)** : `application.ModelLoads` 81 est détruit par un test qui ne dépend plus de la vitesse des fils, et `rest.GatewayFactory` 141 par l'essai de la période configurée. Les autres survivants sont de même nature.

## Indéterminé

- Volume de journal d'une journée d'usage : il demande une application basculée.
- Rotation d'un journal qui atteint 10 Mio : la borne est lue, son effet n'est pas provoqué.
- Retour à la version précédente en Windows natif, et retour vers une archive publiée : aucune version n'est publiée.
- État du cloud illisible (LOC-03) sur un Ollama réel : la recette ne le provoque pas.
- Points listés dans `indetermines` du relevé, dont la sortie réseau du conteneur et l'essai avec ARGOS.
