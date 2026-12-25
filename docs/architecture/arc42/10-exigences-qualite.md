# 10. Exigences qualité

> **Version** : 1.0.1  
> **LastUpdate** : 2026-12-25  
> **But** : Rendre les objectifs qualité mesurables au travers de scénarios vérifiables.

## 10.1 Tableau des qualités

| Qualité | Priorité | Sous-caractéristique | Scénarios |
| --- | --- | --- | --- |
| Confidentialité | 1 | Destination, traces, intégrité des index | QS-01, QS-03, QS-04 |
| Continuité métier | 2 | Tolérance à la panne | QS-06 |
| Maîtrise de la charge | 3 | File bornée, budget | QS-02, QS-05 |
| Simplicité d'exploitation | 4 | Surcoût, réversibilité | QS-07, QS-08 |

## 10.2 Scénarios qualité

Les sept attributs de chaque scénario sont dans [`quality/scenarios.md`](../quality/scenarios.md).

| ID | Type | Résumé | Seuil | Vérification | Jalon |
| --- | --- | --- | --- | --- | --- |
| [QS-01](../quality/scenarios.md#qs-01) | Défaillance | Moteur absent, article confidentiel | Zéro transmission distante | T05, T06 | M1 |
| [QS-02](../quality/scenarios.md#qs-02) | Usage | Six demandes simultanées d'une application | Une active, quatre en file | T04 | M1 |
| [QS-03](../quality/scenarios.md#qs-03) | Usage | Texte sentinelle | Zéro occurrence | T06 | M1 |
| [QS-04](../quality/scenarios.md#qs-04) | Changement | Modèle remplacé, même dimension | Zéro écriture | T08 | M2 |
| [QS-05](../quality/scenarios.md#qs-05) | Usage | Dernier crédit disputé | Une réservation | T09 | M3 |
| [QS-06](../quality/scenarios.md#qs-06) | Défaillance | Arrêt du moteur pendant la collecte | Zéro répétition | T05 | M1 |
| [QS-07](../quality/scenarios.md#qs-07) | Usage | Surcoût de la passerelle | Grille du protocole | EVAL-04, EVAL-05 | M0 |
| [QS-08](../quality/scenarios.md#qs-08) | Changement | Retour au fournisseur direct | Zéro double envoi | T10 | M1 |

La recette T01 à T10 est dans le [protocole de validation](../../etude/validation.md) ; l'état des preuves, dans la [matrice de traçabilité](../../project/TRACEABILITY.md).
