# Charge mixte de deux applications (H-11)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-25  
> **But** : Mesurer ce qu'une application occasionnelle obtient quand une autre sature sa file ou épuise son quota.

Changement [`isolation-clients`](../../../openspec/changes/archive/2026-12-25-isolation-clients/proposal.md), décision [ARCH-008](../../architecture/adr/ARCH-008-isolation-des-applications.md). Données : [`charge-mixte.json`](charge-mixte.json) (issues, compteurs et durées seulement).

**Conclusion** : sur moteur simulé, l'application occasionnelle est servie au tour suivant, 30 fois sur 30, pendant que l'autre garde sa file pleine. Sur moteur réel : **indéterminé**.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h11.mjs
```

- **Passerelle** : jar du prototype, réglages livrés : une demande active, file de 4 et quota de 600 par application, attente de 10 s dans un total de 30 s. Une passerelle neuve par scénario, donc des quotas neufs.
- **Moteur** : simulé, en boucle locale, une demande à la fois, délai fixe de 200 ms ; 1 ms pour l'épuisement du quota.
- **Application saturante** : ARGOS, 8 connexions qui renvoient un résumé dès la réponse, ou 50 ms après un refus.
- **Application occasionnelle** : MINOS, 30 lots d'un texte, l'un après l'autre, 50 ms de pause.
- **Tour suivant** : le moteur simulé note l'ordre des demandes reçues. Le script compte les résumés qu'il reçoit entre l'envoi d'un lot et ce lot : un au plus, celui qui part au même instant.

Jetons et textes sont fictifs. Poste Windows, Node 24.18.0 ; d'autres services y tournent.

## Charge mixte

| Application | Demandes | Servies | `BUSY` | Durée médiane | Durée p95 | Attente médiane | Attente maximale |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Occasionnelle, seule | 30 | 30 | 0 | 238,9 ms | 241,7 ms | 0 ms | 0 ms |
| Occasionnelle, face à la saturante | 30 | 30 | 0 | 377,6 ms | 384,2 ms | 140 ms | 174 ms |
| Saturante | 711 | 36 | 675 | 1 882,3 ms | 1 953,3 ms | 1 653 ms | 1 746 ms |

Aucun résumé ne passe devant un lot en attente : 0 sur chacune des 30 demandes. L'attente de l'application occasionnelle reste sous les 200 ms d'un traitement : elle n'attend que celui en cours. Le moteur ne reçoit jamais deux demandes à la fois. Durées et attentes portent sur les demandes servies.

## Quota épuisé

| Application | Demandes | Servies | `QUOTA_EXHAUSTED` |
| --- | --- | --- | --- |
| Saturante, une demande à la fois | 620 | 600 | 20 |
| Occasionnelle, ensuite | 30 | 30 | 0 |

Le moteur reçoit 600 résumés : les 20 refus ne donnent lieu à aucune inférence.

## Limites

- **Moteur réel** : indéterminé. Un traitement y dure plus longtemps et varie ; l'attente d'une application occasionnelle suit la durée du traitement en cours.
- **Charge réelle de MINOS et de JARVIS** : `Non déterminé` ([relevé de partage](../m2/releve-partage.md)). Les valeurs 4 et 600 restent provisoires.
- **Plus de deux applications** : non mesuré ici ; l'ordre des tours est vérifié par [`AdmissionGateTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AdmissionGateTest.java).
- **Fin de l'heure du quota** : vérifiée sur une horloge simulée par [`ClientQuotaTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientQuotaTest.java), pas sur une heure réelle.
