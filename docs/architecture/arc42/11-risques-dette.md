# 11. Risques et dette technique

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-14  
> **But** : Prioriser les risques d'architecture et la dette technique assumée.

Signaux, mitigations et coûts : [registre](../risks/register.md). Les niveaux sont des estimations à valider par le propriétaire.

## 11.1 Risques, par exposition

| ID | Risque | Probabilité | Impact | Exposition | Propriétaire | Échéance |
| --- | --- | --- | --- | --- | --- | --- |
| [R-01](../risks/register.md#r-01) | Service inutile : Ollama direct suffit | Moyenne | Élevé | Élevée | Propriétaire | Traité : arrêt à M0 |
| [R-02](../risks/register.md#r-02) | Mémoire insuffisante sur 24 Go | Moyenne | Élevé | Élevée | Exploitant | H-10 |
| [R-07](../risks/register.md#r-07) | Attente maximale trop courte | Élevée | Moyen | Élevée | Développeur | H-06 |
| [R-08](../risks/register.md#r-08) | Consigne parasite suivie par le modèle | Élevée | Moyen | Élevée | Développeur | H-07 |
| [R-09](../risks/register.md#r-09) | Premier chargement plus long que l'échéance | Élevée | Moyen | Élevée | Exploitant | H-06 |
| [R-03](../risks/register.md#r-03) | Indisponibilité centrale | Moyenne | Moyen | Moyenne | Responsable de l'application | H-08 |
| [R-04](../risks/register.md#r-04) | Régression du moteur ou d'un produit amont | Moyenne | Moyen | Moyenne | Développeur | H-07 |
| [R-05](../risks/register.md#r-05) | Données envoyées hors du poste | Faible | Élevé | Moyenne | Exploitant | H-05 |
| [R-06](../risks/register.md#r-06) | Famine des petits clients | Moyenne | Moyen | Moyenne | Développeur | M2 |

## 11.2 Dette technique

| ID | Dette | Propriétaire | Échéance |
| --- | --- | --- | --- |
| [D-01](../risks/register.md#d-01) | Mesures faites sur un poste de 48 Go | Exploitant | H-10 |
| [D-02](../risks/register.md#d-02) | Inventions critiques non détectées automatiquement | Propriétaire | Avant une reprise |
| [D-03](../risks/register.md#d-03) | Contrôles non exécutés en CI | Développeur | H-09 |
| [D-04](../risks/register.md#d-04) | Sonde qui vérifie la présence du modèle, pas son chargement | Développeur | H-06 |
| [D-05](../risks/register.md#d-05) | Profil Compose décrit, jamais exécuté | Exploitant | H-10 |
| [D-06](../risks/register.md#d-06) | Réponse 413 sans corps JSON au-delà de 1 Mio | Développeur | H-04 |
| [D-07](../risks/register.md#d-07) | Désactivation du cloud d'Ollama non vérifiée par la passerelle | Développeur | H-05 |
