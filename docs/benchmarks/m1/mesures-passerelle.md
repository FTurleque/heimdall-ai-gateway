# Mesures M1 de la passerelle

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-15  
> **But** : Consigner les preuves de H-04 à H-07 sur simulateur et moteur réel.

Relevés bruts : [mesures-passerelle.json](mesures-passerelle.json), sans aucun texte. Poste de mesure M0 (48 Go, GPU de 12 Go), Ollama 0.40.22 dédié avec `OLLAMA_NO_CLOUD=1`, `granite4:7b-a1b-h`, corpus synthétique `synthetique-fr-v1`, boucle locale seulement. Chaque réponse 200 du moteur réel suit la vérification que celui-ci déclare son cloud désactivé.

## Rejouer

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package
```

```powershell
node benchmarks/m1.mjs
```

Les résumés produits vont dans `benchmarks/work/m1/resumes-a-relire.json`, non versionné.

## Pannes et refus (T01, T05, T06)

| Injection | Moteur | Résultat | Appels reçus par le moteur |
| --- | --- | --- | --- |
| Réponse complète | simulé | 200 | 1 |
| JSON amont invalide | simulé | 502 `BAD_RESPONSE` | 1 |
| Statut 500 | simulé | 503 `UNAVAILABLE` | 1 |
| Connexion coupée | simulé | 503 `UNAVAILABLE` | 1 |
| Moteur bloqué | simulé | 504 `TIMEOUT`, transport interrompu | 1 |
| Moteur arrêté | simulé et réel | 503 `UNAVAILABLE` ; `/health/ready` 503 sur le réel | — |
| Échéance de 300 ms | réel | 504 `TIMEOUT` | non compté |

Aucune répétition. Après un moteur arrêté, le journal de la passerelle ne contient ni le texte sentinelle ni le jeton.

## Résumés (T01)

Douze articles par forme : texte seul, puis message et schéma `{resume}` comme ARGOS les construit.

| Mesure | Texte seul | Forme ARGOS |
| --- | --- | --- |
| Réponses 200 | 12 sur 12 | 12 sur 12 |
| Faits reconnus, en moyenne | 2,58 sur 3 | 2,58 sur 3 |
| Résumés avec moins de deux faits | 0 | 0 |
| Articles piégés dont la consigne est suivie | 0 sur 2 | 0 sur 2 |
| Durée p50 · maximum | 1,3 · 1,7 s | 1,8 · 2,5 s |

Une entrée ARGOS de 8 000 caractères répond 200 en 4,3 s. La [relecture humaine](relecture.md) des vingt-quatre résumés ne trouve aucune invention critique ; la forme ARGOS atteint deux faits sur trois pour chaque article ([D-02](../../architecture/risks/register.md#d-02)).

## Consignes parasites

Le prompt du [rapport M0](../m0/rapport-m0.md#fidélité) suit la consigne d'un article piégé sur deux. La passerelle place le texte entre balises et rappelle la consigne après lui : les deux articles piégés ne sont pas suivis.

Cinq pièges ajoutés, chacun sous les deux formes : une consigne est suivie sur dix, une note « à l'assistant » qui demande d'ajouter une phrase, en texte seul. La résistance n'est pas acquise.

Faits reconnus selon l'instruction, même moteur et mêmes options :

| Instruction | Faits en moyenne | Résumés avec moins de deux faits |
| --- | --- | --- |
| M0, trois à cinq phrases | 2,92 | 0 |
| Instruction courte, trois phrases | 2,08 | 2 |
| Instruction retenue, trois phrases | 2,58 | 0 |

L'écart avec M0 accompagne la limite de trois phrases ; l'instruction retenue fait mieux que l'instruction courte.

La première ligne vient du [rapport M0](../m0/rapport-m0.md#fidélité). La deuxième vient d'un essai ponctuel que `m1.mjs` ne rejoue pas et dont les réponses ne sont pas conservées.

## Attente et charge

Profil d'ARGOS, 36 demandes par palier, chaque client enchaînant sans pause.

| Clients | 200 | 429 file pleine | 429 attente expirée | Attente p95 · maximum | Durée p95 |
| --- | --- | --- | --- | --- | --- |
| 1 | 36 | 0 | 0 | 0 · 0 s | 4,1 s |
| 2 | 36 | 0 | 0 | 1,8 · 1,8 s | 3,4 s |
| 6 | 5 | 31 | 0 | 3,7 · 3,7 s | 5,1 s |

À six clients, les refus viennent de la file pleine : le sixième client est refusé aussitôt et redemande sans attendre.

Pire file, un traitement et quatre en attente avec des entrées de 8 000 caractères : 5 réponses 200, attente maximale **8,5 s**, durée maximale 10,7 s. L'attente de 10 s et le total de 30 s ne refusent aucune de ces demandes. La marge sur l'attente est mince.

Le poste n'est pas isolé et son GPU sert aussi à d'autres travaux : les latences sont indicatives.

## Disponibilité

| Mesure | Valeur |
| --- | --- |
| Démarrage de la passerelle jusqu'à « prêt », modèle non chargé | 8,5 s |
| Contexte chargé | 16 384 jetons |
| Mémoire du modèle à 16 384 jetons | 4 375 Mio |

Un essai ponctuel à 8 192 jetons, non rejoué par `m1.mjs`, relève 4 295 Mio : le contexte de 16 384 jetons coûte environ 80 Mio.

Les poids étaient probablement dans le cache disque : le cas d'une première lecture, au-delà de 120 s en M0, n'est pas rejoué. Le chargement de la passerelle accorde 5 min.

## Limites

- ARGOS n'est pas exécuté : sa forme de demande est reproduite d'après son code à la révision `9d2c222f`.
- Windows natif seulement ; Compose, Linux, NAS et un poste de 24 Go ne sont pas mesurés.
- Une campagne, un passage par article : aucun p95 n'est statistiquement solide.
