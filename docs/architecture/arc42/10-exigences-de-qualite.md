# 10. Exigences de qualité

## Arbre de qualité

```mermaid
flowchart LR
    Q["Qualité"] --> C["Confidentialité"]
    Q --> K["Continuité"]
    Q --> L["Maîtrise de la charge"]
    Q --> S["Simplicité"]
    C --> C1["QS-01 Destination"]
    C --> C2["QS-03 Traces"]
    K --> K1["QS-06 Panne du moteur"]
    L --> L1["QS-02 Saturation"]
    L --> L2["QS-05 Dernier crédit"]
    S --> S1["QS-07 Surcoût"]
    S --> S2["QS-08 Retour arrière"]
    C --> C3["QS-04 Index"]
```

## Scénarios

| ID | Stimulus | Réponse vérifiable | Test | Jalon |
| --- | --- | --- | --- | --- |
| QS-01 | Article confidentiel et moteur absent | Zéro transmission distante, réponse indisponible, collecte terminée | T05, T06 | M1 |
| QS-02 | Six requêtes simultanées, moteur bloqué | Une active, quatre en attente au maximum, refus immédiat de la sixième | T04 | M1 |
| QS-03 | Texte ou secret sentinelle | Zéro occurrence dans journaux, métriques, traces et erreurs | T06 | M1 |
| QS-04 | Modèle de même dimension mais digest différent | Bascule refusée avant écriture | T08 | M2 |
| QS-05 | Deux demandes sur le dernier crédit | Une seule réservation si le montant ne couvre qu'un appel | T09 | M3 |
| QS-06 | Arrêt du moteur pendant la collecte | 503, aucune répétition, collecte terminée | T05 | M1 |
| QS-07 | Même demande en direct puis par la passerelle | Surcoût p95 et mémoire additionnelle publiés, notés selon les [seuils](../../etude/validation.md) | EVAL-04, EVAL-05 | M0 |
| QS-08 | Passerelle arrêtée, ancien fournisseur rétabli | Demande suivante servie par le chemin antérieur | T10 | M1 |

La recette détaillée est dans le [protocole de validation](../../etude/validation.md). L'état des preuves est dans la [matrice de traçabilité](../../project/TRACEABILITY.md).
