# Réception d'une demande et délais de connexion (H-25)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-23  
> **But** : Mesurer la réception du plus grand corps permis et justifier les délais de lecture et d'inactivité de la passerelle (ENT-02).

Changement [`borner-passerelle`](../../../openspec/changes/borner-passerelle/proposal.md), constat AUD-SEC-11. Données : [`reception.json`](reception.json) (statuts, compteurs et durées seulement).

**Conclusion** : un corps de 262 144 octets est reçu en 228,5 ms au plus sur 1 040 demandes. Le délai de lecture est de **10 s**, le délai d'inactivité de **5 min**.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h25.mjs
```

- **Passerelle** : jar du prototype, Quarkus 3.40.2.1, délais livrés dans [`application.properties`](../../../prototypes/quarkus-gateway/src/main/resources/application.properties). Moteur simulé, boucle locale. Poste Windows, 16 threads, Node 24.18.0 ; d'autres services y tournent.
- **Réception** : un client TCP envoie 262 144 octets sans jeton. La passerelle lit le corps en entier, puis répond 401 : la durée, de l'ouverture de la connexion à la réponse, couvre toute la réception. Les 50 premières demandes ne comptent pas.
- **Threads occupés** : 16 threads calculent en boucle dans le processus du client pendant la série.

## Réception d'un corps de 262 144 octets

| Série | Demandes | Médiane | p95 | Maximum |
| --- | --- | --- | --- | --- |
| Une à la fois | 200 | 4,5 ms | 7 ms | 75,5 ms |
| 64 connexions simultanées | 320 | 68,2 ms | 73,6 ms | 228,5 ms |
| Une à la fois, 16 threads occupés | 200 | 2,3 ms | 4,7 ms | 102,3 ms |
| 64 connexions simultanées, 16 threads occupés | 320 | 68,1 ms | 76,9 ms | 162 ms |

Toutes les réponses sont des 401. Occuper 16 threads n'allonge ni la médiane ni le maximum à 64 connexions ; une à la fois, le maximum passe de 75,5 à 102,3 ms, loin sous le délai retenu. Cette charge ne représente pas un poste à court de mémoire.

## Délais retenus

| Réglage | Valeur | Justification |
| --- | --- | --- |
| `quarkus.http.read-timeout` | 10 s | 43 fois le maximum mesuré. Un client qui envoie le plus grand corps à 26 Kio/s y tient encore |
| `quarkus.http.idle-timeout` | 5 min | Au-dessus de l'échéance livrée (30 s) et de la plus longue des essais (180 s). Ce délai court pendant l'inférence : plus court qu'elle, il coupe la connexion |

Un exploitant qui porte `HEIMDALL_MAX_TOTAL` à 5 min ou plus allonge aussi le délai d'inactivité.

## Effet des délais

| Essai | Résultat |
| --- | --- |
| Corps interrompu après un octet, 3 connexions | Fermées après 10,0 s |
| Corps envoyé à un octet par seconde, 3 connexions | Fermées après 10,0 s |
| Inférence de 170 s, échéance de 180 s, délais livrés | 200 après 170,1 s |
| Inférence de 10 s, délai d'inactivité réduit à 5 s | Connexion coupée après 5,0 s, sans réponse |

**Hypothèse de la conception.** `quarkus.http.read-timeout` couvre un corps interrompu : confirmé sur Quarkus 3.40.2.1 par `ENT_02_S1_closesTheConnectionOfAnInterruptedBody`, sans filtre. Il s'applique à chaque attente d'octets, pas au corps entier : sans filtre, un corps envoyé octet par octet et un corps refusé par 413 qui ne finit pas échappent au délai. `BodyDeadline` applique la même valeur au corps entier. Tests : [`SlowClientTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SlowClientTest.java).

## Limites

- Le délai de lecture part de la fin des en-têtes. Des en-têtes interrompus sont fermés par le délai d'inactivité ; envoyés octet par octet, ils ne sont bornés que par leur taille ([R-14](../../architecture/risks/register.md#r-14)).
- Client en conteneur, à travers le réseau de Docker Desktop : indéterminé.
- Poste à court de mémoire : indéterminé.
