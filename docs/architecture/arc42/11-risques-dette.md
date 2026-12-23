# 11. Risques et dette technique

> **Version** : 1.7.0  
> **LastUpdate** : 2026-12-23  
> **But** : Prioriser les risques d'architecture et la dette technique assumée.

Signaux, mitigations et coûts : [registre](../risks/register.md). Les niveaux sont des estimations à valider par le propriétaire.

## 11.1 Risques, par exposition

| ID | Risque | Probabilité | Impact | Exposition | Propriétaire | Échéance |
| --- | --- | --- | --- | --- | --- | --- |
| [R-01](../risks/register.md#r-01) | Service inutile : Ollama direct suffit | Moyenne | Élevé | Élevée | Propriétaire | H-10 |
| [R-02](../risks/register.md#r-02) | Mémoire insuffisante sur 24 Go | Moyenne | Élevé | Élevée | Exploitant | H-10 |
| [R-11](../risks/register.md#r-11) | Mise à jour d'Ollama qui change l'espace vectoriel | Moyenne | Élevé | Élevée | Exploitant | M2 |
| [R-08](../risks/register.md#r-08) | Consigne parasite suivie par le modèle | Moyenne | Moyen | Moyenne | Développeur | H-10 |
| [R-10](../risks/register.md#r-10) | Mémoire graphique retenue par la passerelle | Moyenne | Moyen | Moyenne | Exploitant | H-10 |
| [R-03](../risks/register.md#r-03) | Indisponibilité centrale | Moyenne | Moyen | Moyenne | Responsable de l'application | H-08 |
| [R-04](../risks/register.md#r-04) | Régression du moteur ou d'un produit amont | Moyenne | Moyen | Moyenne | Développeur | H-07 |
| [R-05](../risks/register.md#r-05) | Données envoyées hors du poste | Faible | Élevé | Moyenne | Exploitant | H-10 |
| [R-06](../risks/register.md#r-06) | Famine des petits clients | Moyenne | Moyen | Moyenne | Développeur | M2 |
| [R-07](../risks/register.md#r-07) | Attente maximale trop courte | Faible | Moyen | Faible | Développeur | H-10 |
| [R-12](../risks/register.md#r-12) | Profil `EMBEDDED` jamais prêt : `num_predict` trop court pour le préchauffage | Faible | Moyen | Faible | Exploitant | Premier profil `EMBEDDED` mis en service |
| [R-13](../risks/register.md#r-13) | Failles connues d'`orjson` dans le candidat LiteLLM du banc, accepté | Faible | Moyen | Faible | Propriétaire | Prochain usage de LiteLLM, au plus tard le 31 mars 2027 |
| [R-14](../risks/register.md#r-14) | Débit non limité, accepté en boucle locale | Faible | Moyen | Faible | Propriétaire | Première écoute hors de la boucle locale |
| [R-09](../risks/register.md#r-09) | Premier chargement plus long que l'échéance | Moyenne | Moyen | Moyen | Exploitant | Prochaine mise en service sous Compose |

## 11.2 Dette technique

| ID | Dette | Propriétaire | Échéance |
| --- | --- | --- | --- |
| [D-01](../risks/register.md#d-01) | Mesures faites sur un poste de 48 Go | Exploitant | H-10 |
| [D-02](../risks/register.md#d-02) | Inventions critiques non détectées automatiquement | Propriétaire | H-10 |
| [D-03](../risks/register.md#d-03) | Contrôles non exécutés en CI | Développeur | H-09 |
| [D-05](../risks/register.md#d-05) | Sortie réseau du profil Compose non éprouvée par un essai | Exploitant | Première mise en service |
| [D-06](../risks/register.md#d-06) | 413 sans corps JSON, parfois perdue, pour un envoi fragmenté de plus de 262 144 octets | Développeur | H-10 |
