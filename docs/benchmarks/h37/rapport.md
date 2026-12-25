# Compteurs de la passerelle comparés au banc (H-37)

> **Version** : 1.0.1  
> **LastUpdate** : 2026-12-25  
> **But** : Vérifier, sous une charge de plusieurs applications, que les compteurs publiés disent ce que les applications ont reçu et ce que le journal écrit.

Changement [`mesures-et-disponibilite`](../../../openspec/changes/archive/2026-12-25-mesures-et-disponibilite/proposal.md), décision [ARCH-010](../../architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md). Lecture des compteurs : [exploitation](../../etude/exploitation.md#lire-les-compteurs). Données : [`mesures-simule.json`](mesures-simule.json) et [`mesures-reel.json`](mesures-reel.json) (issues, compteurs et durées seulement).

**Conclusion** : sur moteur simulé (959 demandes, trois opérations) et sur un Ollama lancé par le banc (198 demandes, résumés et générations), aucun écart d'issue avec les applications ni avec le journal, et chaque somme de durées à 0,6 ms par demande au plus de ses références. Vecteurs d'un moteur réel : **indéterminé**.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h37.mjs
node benchmarks/h37.mjs reel
```

- **Passerelle** : jar du prototype, son empreinte est dans les données, la même pour les deux séries ; réglages livrés, sauf un quota de 3 demandes pour l'application `essai`. Démarrages : `since` de chaque fichier.
- **Moteur simulé** : celui du banc, en boucle locale, délai de 200 ms, puis 50 ms entre deux fragments d'un flux.
- **Moteur réel** : Ollama 0.40.25 lancé par le banc sur `127.0.0.1:11500`, cloud désactivé, `granite4:7b-a1b-h` déjà présent. Aucun téléchargement. Aucune politique vectorielle n'est déclarée : les lots y reçoivent 503.
- **Charge mixte** : `argos` garde 8 connexions de résumé ; pendant ce temps `minos` envoie des lots d'un texte et `jarvis` lit des générations en flux.
- **Ensuite, une demande à la fois** : `partant` quitte son flux au premier fragment ; `essai` envoie cinq résumés pour un quota de trois ; trois résumés avec un jeton inconnu ; deux lots et une lecture des compteurs par `argos`, sans le droit ; deux lots vides.
- **Lecture** : 2 s après la dernière demande, `vigie`, qui n'a que le droit `metrics`, lit `GET /v1/metrics`.
- **Comparaison** : chaque nombre doit être égal à celui des applications et à celui des lignes du journal. Chaque somme de durées doit rester à 2 ms par demande de la somme des en-têtes `Server-Timing` et de celle du journal, qui arrondit chaque durée à la milliseconde inférieure.

Le script échoue au premier écart. Jetons et textes sont fictifs. Poste Windows, Node 24.18.0 ; les tests de mutation y tournaient pendant les deux séries : les durées valent pour la comparaison, pas comme performance.

## Issues

| Application, opération, issue | Simulé | Réel |
| --- | --- | --- |
| `argos` résumé `OK` | 25 | 10 |
| `argos` résumé `BUSY` | 890 | 164 |
| `minos` vecteurs `OK` | 20 | — |
| `minos` vecteurs `UNAVAILABLE` | — | 5 |
| `minos` vecteurs `INVALID_INPUT` | 2 | 2 |
| `jarvis` génération `OK` | 10 | 5 |
| `partant` génération `CANCELLED` | 1 | 1 |
| `essai` résumé `OK`, puis `QUOTA_EXHAUSTED` | 3, 2 | 3, 2 |
| `argos` vecteurs `FORBIDDEN` | 2 | 2 |
| `argos` compteurs `FORBIDDEN` | 1 | 1 |
| `unknown` résumé `UNAUTHENTICATED` | 3 | 3 |

Ces nombres sont ceux des compteurs ; ceux des applications et du journal sont les mêmes. La lecture de `vigie` n'y figure pas : elle est comptée à la lecture suivante.

## Durées

Sommes en millisecondes : attente / moteur.

| Application, opération | Places obtenues | Compteurs | `Server-Timing` | Journal |
| --- | --- | --- | --- | --- |
| Simulé, `argos` résumé | 25 | 70 224 / 5 748 | 70 224 / 5 748 | 70 210 / 5 738 |
| Simulé, `minos` vecteurs | 20 | 9 853 / 5 927 | 9 853 / 5 928 | 9 843 / 5 917 |
| Simulé, `essai` résumé | 3 | 0 / 648 | 0 / 649 | 0 / 647 |
| Simulé, `jarvis` génération | 10 | 4 536 / 6 523 | — | 4 531 / 6 519 |
| Réel, `argos` résumé | 10 | 14 704 / 2 423 | 14 704 / 2 423 | 14 701 / 2 417 |
| Réel, `essai` résumé | 3 | 0 / 604 | 0 / 605 | 0 / 603 |
| Réel, `jarvis` génération | 5 | 1 134 / 1 722 | — | 1 133 / 1 720 |

Un flux n'a pas d'en-tête de durée : seul le journal sert de référence. Le flux abandonné par `partant` compte une admission (248 ms de moteur sur simulé, 173 ms sur réel) ; le journal n'écrit pas ses durées, elles ne sont donc pas comparées.

## Refus et état

- **Quota** : les refus de `essai` portent `Retry-After: 3600`, son heure venant de s'ouvrir. La décroissance de ce délai est vérifiée sur horloge simulée par [`ClientQuotaTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientQuotaTest.java).
- **Saturation** : aucun des 890 et 164 refus `BUSY` ne porte ce délai.
- **État** : trois opérations `ready` sur moteur simulé ; sur moteur réel, `vectors` est `unavailable`, faute de politique déclarée.

## Limites

- **Vecteurs d'un moteur réel** : indéterminé.
- **Compose** : non essayé.
- **Pannes du moteur** : non jouées ici ; leur comptage est vérifié sur moteur simulé par [`MetricsContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MetricsContractTest.java) et [`RequestMetricsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestMetricsTest.java).
- **Demandes non comptées** : type de média inattendu, corps annoncé au-delà de 262 144 octets, corps trop lent, que le serveur refuse avant de lire leur jeton, et erreur imprévue (500). OBS-01 ne porte pas sur elles.
- **Attentes finies sans place** : leur durée n'est dans aucune somme. L'attente moyenne d'`argos` ne dit rien des refus `BUSY` ; elle se lit avec leur nombre.
- **Charge réelle des applications** : `Non déterminé`, relevé à faire avec H-13 et H-14 ([R-07](../../architecture/risks/register.md#r-07)).
