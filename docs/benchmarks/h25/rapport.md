# Réception d'une demande et délais de connexion (H-25)

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-23  
> **But** : Mesurer la réception du plus grand corps permis et justifier les délais de lecture et d'inactivité de la passerelle (ENT-02).

Changement [`borner-passerelle`](../../../openspec/changes/archive/2026-12-23-borner-passerelle/proposal.md), constat AUD-SEC-11. Données : [`reception.json`](reception.json) (statuts, compteurs et durées seulement).

**Conclusion** : un corps de 262 144 octets est reçu en 87,9 ms au plus sur 1 040 demandes, et en 228,5 ms au plus dans un [relevé antérieur](#deux-relevés). Le délai de lecture est de **10 s**, le délai d'inactivité de **5 min**.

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
| Une à la fois | 200 | 3,1 ms | 4,2 ms | 9,8 ms |
| 64 connexions simultanées | 320 | 45,8 ms | 54,5 ms | 55,7 ms |
| Une à la fois, 16 threads occupés | 200 | 2,1 ms | 3,7 ms | 23,2 ms |
| 64 connexions simultanées, 16 threads occupés | 320 | 70,3 ms | 86,8 ms | 87,9 ms |

Toutes les réponses sont des 401. Occuper 16 threads allonge la réception à 64 connexions, loin sous le délai retenu. Cette charge ne représente pas un poste à court de mémoire.

### Deux relevés

Le relevé du commit `c4be9ab`, même protocole et même poste, donne des maxima plus hauts : 75,5, 228,5, 102,3 et 162 ms, dans l'ordre du tableau. L'écart vient d'une exécution à l'autre ; sa cause n'est pas établie. La marge se calcule sur le plus haut des deux relevés.

## Délais retenus

| Réglage | Valeur | Justification |
| --- | --- | --- |
| `heimdall.admission.body-timeout` | 10 s | 43 fois le plus haut maximum, 228,5 ms. Un client qui envoie le plus grand corps à 26 Kio/s y tient encore |
| `quarkus.http.read-timeout` | 15 s | Au-dessus du délai du corps entier. Quarkus ferme sans ligne de journal : à valeur égale, il ferme parfois le premier et la ligne manque |
| `quarkus.http.idle-timeout` | 5 min | Au-dessus de l'échéance livrée (30 s) et de la plus longue des essais (180 s). Ce délai court pendant l'inférence : plus court qu'elle, il coupe la connexion |
| Corps refusé lu puis jeté | 4 Mio | 16 fois la plus grande borne du contrat. Un client qui envoie 2 Mio avant de lire reçoit son 413 complet, 10 fois sur 10 (`BodyLimitTest`) |

La passerelle ne démarre pas si le délai du corps atteint celui de Quarkus, ni si `HEIMDALL_MAX_TOTAL` atteint le délai d'inactivité : porter le premier à 5 min ou plus oblige à allonger le second (`QUARKUS_HTTP_IDLE_TIMEOUT`).

## Effet des délais

| Essai | Résultat |
| --- | --- |
| Corps interrompu après un octet, 3 connexions | Fermées après 10,0 s |
| Corps envoyé à un octet par seconde, 3 connexions | Fermées après 10,0 s |
| Inférence de 170 s, échéance de 180 s, délais livrés | 200 après 170,1 s |
| Inférence de 10 s, délai d'inactivité réduit à 5 s, avant le refus au démarrage (relevé du commit `c4be9ab`) | Connexion coupée après 5,0 s, sans réponse |
| Échéance de 5 min, égale au délai d'inactivité | Démarrage refusé ; le message nomme les deux réglages |
| Corps annoncé à 10^11 octets et envoyé sans arrêt, sans jeton, 3 connexions | 413, puis fermeture après 9,8 ms au plus ; 9,0 Mo au plus remis au système par le client, tampons des sockets compris |

**Hypothèse de la conception.** `quarkus.http.read-timeout` couvre un corps interrompu : confirmé sur Quarkus 3.40.2.1 par un essai sans filtre. Il s'applique à chaque attente d'octets, pas au corps entier : sans filtre, un corps envoyé octet par octet et un corps refusé par 413 qui ne finit pas échappent au délai. `BodyDeadline` borne le corps entier, avec un délai plus court que celui de Quarkus. Tests : [`SlowClientTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SlowClientTest.java).

**Journal.** Chaque fermeture par une borne écrit une ligne, `connection closed reason=BODY_TIMEOUT` ou `BODY_TOO_LARGE`, sans rien de ce que le client a envoyé.

## Limites

- **HTTP/2** : une fermeture termine toutes les demandes de la connexion, donc du même client. Réinitialiser le seul flux ne suffit pas : à l'essai, avec Vert.x 4.5.36, Quarkus attend encore le corps du flux réinitialisé, puis ferme la connexion à son délai de lecture, ce qui coupe une inférence en cours sur un autre flux.
- Le délai de lecture part de la fin des en-têtes. Des en-têtes interrompus sont fermés par le délai d'inactivité ; envoyés octet par octet, ils ne sont bornés que par leur taille ([R-14](../../architecture/risks/register.md#r-14)).
- Client en conteneur, à travers le réseau de Docker Desktop : indéterminé.
- Poste à court de mémoire : indéterminé.
