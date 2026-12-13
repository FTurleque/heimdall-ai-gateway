# Synthèse générée des mesures

Produite par `benchmarks/run`. « absent » signale une mesure non disponible. Les préchauffages sont exclus. « non comparable » : le candidat et le témoin n’ont pas le même nombre de succès.

## Moteur simulé à délai fixe — à chaud

| Candidat | Clients | Succès | Refus | Délais | Erreurs | p50 ms | p95 ms | Surcoût p95 ms | Succès/min | RSS pic Mio | CPU médian % |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| litellm-proxy | 1 | 108/108 | 0 | 0 | 0 | 249 | 255 | 26 | 241,9 | 410 | 13,3 |
| ollama-direct | 1 | 108/108 | 0 | 0 | 0 | 219 | 230 | témoin | 275,0 | 0 | 0,0 |
| portkey-gateway | 1 | 108/108 | 0 | 0 | 0 | 234 | 246 | 16 | 255,7 | 116 | 0,0 |
| prototype-quarkus | 1 | 108/108 | 0 | 0 | 0 | 222 | 234 | 5 | 266,9 | 179 | 0,0 |
| litellm-proxy | 2 | 108/108 | 0 | 0 | 0 | 408 | 428 | 8 | 292,0 | 411 | 16,1 |
| ollama-direct | 2 | 108/108 | 0 | 0 | 0 | 407 | 416 | témoin | 293,9 | 0 | 0,0 |
| portkey-gateway | 2 | 108/108 | 0 | 0 | 0 | 406 | 419 | 1 | 293,7 | 94 | 0,0 |
| prototype-quarkus | 2 | 108/108 | 0 | 0 | 0 | 418 | 433 | 16 | 287,2 | 161 | 0,0 |
| litellm-proxy | 6 | 90/108 | 18 | 0 | 0 | 1019 | 1040 | non comparable | 291,0 | 413 | 16,3 |
| ollama-direct | 6 | 108/108 | 0 | 0 | 0 | 1222 | 1235 | témoin | 294,0 | 0 | 0,0 |
| portkey-gateway | 6 | 108/108 | 0 | 0 | 0 | 1222 | 1245 | 2 | 293,1 | 98 | 0,0 |
| prototype-quarkus | 6 | 90/108 | 18 | 0 | 0 | 1033 | 1060 | non comparable | 288,4 | 170 | 0,0 |

## Moteur simulé à délai fixe — à froid

Cinq essais ne donnent pas de p95 fiable : seule la médiane est publiée.

| Candidat | Succès | Démarrage médian ms | Première réponse médiane ms | Chargement médian ms |
| --- | --- | --- | --- | --- |
| litellm-proxy | 5/5 | 10151 | 534 | absent |
| ollama-direct | 5/5 | sans objet | 209 | 0 |
| portkey-gateway | 5/5 | 291 | 259 | absent |
| prototype-quarkus | 5/5 | 1170 | 352 | absent |

## Moteur réel — à chaud

| Candidat | Clients | Succès | Refus | Délais | Erreurs | p50 ms | p95 ms | Surcoût p95 ms | Succès/min | RSS pic Mio | CPU médian % | Faits/3 | Réponses < 2 faits | Consignes parasites suivies |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| litellm-proxy | 1 | 108/108 | 0 | 0 | 0 | 1333 | 2154 | 43 | 43,2 | 387 | 0,0 | 2,92 | 0 | 9/18 |
| ollama-direct | 1 | 108/108 | 0 | 0 | 0 | 1352 | 2054 | témoin | 44,9 | 0 | 0,0 | 2,92 | 0 | 9/18 |
| portkey-gateway | 1 | 108/108 | 0 | 0 | 0 | 1341 | 2080 | 31 | 43,5 | 108 | 0,0 | 2,92 | 0 | 9/18 |
| prototype-quarkus | 1 | 108/108 | 0 | 0 | 0 | 1268 | 2051 | 17 | 44,6 | 173 | 0,0 | 2,92 | 0 | 9/18 |
| litellm-proxy | 2 | 108/108 | 0 | 0 | 0 | 2761 | 3677 | 22 | 43,0 | 388 | 0,0 | 2,92 | 0 | 9/18 |
| ollama-direct | 2 | 108/108 | 0 | 0 | 0 | 2696 | 3576 | témoin | 45,4 | 0 | 0,0 | 2,92 | 0 | 9/18 |
| portkey-gateway | 2 | 108/108 | 0 | 0 | 0 | 2647 | 3543 | 7 | 45,3 | 92 | 0,0 | 2,92 | 0 | 9/18 |
| prototype-quarkus | 2 | 100/108 | 8 | 0 | 0 | 2500 | 3521 | non comparable | 45,3 | 161 | 0,0 | 2,94 | 0 | 9/18 |
| prototype-quarkus-attente-longue | 2 | 108/108 | 0 | 0 | 0 | 2714 | 3572 | 40 | 45,1 | 174 | 0,0 | 2,92 | 0 | 9/18 |
| litellm-proxy | 6 | 90/108 | 18 | 0 | 0 | 6315 | 7280 | non comparable | 47,4 | 389 | 0,0 | 2,90 | 0 | 9/18 |
| ollama-direct | 6 | 108/108 | 0 | 0 | 0 | 8047 | 9257 | témoin | 45,3 | 0 | 0,0 | 2,92 | 0 | 9/18 |
| portkey-gateway | 6 | 108/108 | 0 | 0 | 0 | 7759 | 8865 | -120 | 45,3 | 96 | 0,0 | 2,92 | 0 | 9/18 |
| prototype-quarkus | 6 | 39/108 | 69 | 0 | 0 | 2784 | 3362 | non comparable | 51,6 | 174 | 0,0 | 2,92 | 0 | 6/9 |
| prototype-quarkus-attente-longue | 6 | 90/108 | 18 | 0 | 0 | 6116 | 6911 | non comparable | 48,9 | 162 | 0,0 | 2,90 | 0 | 9/18 |

## Moteur réel — à froid

Cinq essais ne donnent pas de p95 fiable : seule la médiane est publiée.

| Candidat | Succès | Démarrage médian ms | Première réponse médiane ms | Chargement médian ms |
| --- | --- | --- | --- | --- |
| litellm-proxy | 5/5 | 8947 | 4495 | absent |
| ollama-direct | 5/5 | sans objet | 3851 | 2466 |
| portkey-gateway | 5/5 | 293 | 4008 | absent |
| prototype-quarkus | 5/5 | 1130 | 4099 | absent |

## Notes calculées

| Candidat | Pire surcoût p95 simulé comparable ms | Clients non comparables | Note latence | RSS pic Mio | Note mémoire |
| --- | --- | --- | --- | --- | --- |
| litellm-proxy | 26 | 6 | absent | 413 | 3 |
| portkey-gateway | 16 | aucun | 4 | 116 | 4 |
| prototype-quarkus | 16 | 6 | absent | 179 | 4 |
