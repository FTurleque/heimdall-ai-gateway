# 11. Risques et dette technique

> **Version** : 1.15.1  
> **LastUpdate** : 2026-12-30  
> **But** : Prioriser les risques d'architecture et la dette technique assumée.

États et preuves, signaux, mitigations et coûts : [registre](../risks/register.md). Les niveaux sont des estimations à valider par le propriétaire.

## 11.1 Risques, par exposition

| ID | Risque | État | Probabilité | Impact | Exposition | Propriétaire | Échéance |
| --- | --- | --- | --- | --- | --- | --- | --- |
| [R-01](../risks/register.md#r-01) | Service inutile : Ollama direct suffit | Accepté | Moyenne | Élevé | Élevée | Propriétaire | Relevé de charge de MINOS ou de JARVIS, H-13 ou H-14 |
| [R-02](../risks/register.md#r-02) | Mémoire insuffisante sur 24 Go | Ouvert | Moyenne | Élevé | Élevée | Exploitant | Premier essai sur un poste de 24 Go |
| [R-11](../risks/register.md#r-11) | Mise à jour d'Ollama qui change l'espace vectoriel | Ouvert | Moyenne | Élevé | Élevée | Exploitant | Qualification de la version déployée, H-13 |
| [R-08](../risks/register.md#r-08) | Consigne parasite suivie par le modèle | Ouvert | Moyenne | Moyen | Moyenne | Développeur | Prochain changement de modèle ou de prompt |
| [R-10](../risks/register.md#r-10) | Mémoire graphique retenue par la passerelle | Ouvert | Moyenne | Moyen | Moyenne | Exploitant | Première mise en service sur un GPU partagé |
| [R-03](../risks/register.md#r-03) | Indisponibilité centrale | Clos | Moyenne | Moyen | Moyenne | Responsable de l'application | — |
| [R-04](../risks/register.md#r-04) | Régression du moteur ou d'un produit amont | Ouvert | Moyenne | Moyen | Moyenne | Développeur | Prochaine montée de version d'Ollama ou de Quarkus |
| [R-05](../risks/register.md#r-05) | Données envoyées hors du poste | Ouvert | Faible | Élevé | Moyenne | Exploitant | Première mise en service, avec l'essai de [D-05](../risks/register.md#d-05) |
| [R-06](../risks/register.md#r-06) | Famine des petits clients | Clos | Moyenne | Moyen | Moyenne | Développeur | — |
| [R-09](../risks/register.md#r-09) | Premier chargement plus long que l'échéance | Ouvert | Moyenne | Moyen | Moyenne | Exploitant | Prochaine mise en service sous Compose |
| [R-15](../risks/register.md#r-15) | Premier chargement du modèle vectoriel plus long que l'échéance | Ouvert, réduit | Moyenne | Moyen | Moyenne | Exploitant | Première mise en service des vecteurs, H-13 ou H-14 |
| [R-16](../risks/register.md#r-16) | Chargement à froid du modèle d'un usage de génération plus long que l'échéance | Ouvert, réduit | Moyenne | Moyen | Moyenne | Exploitant | Bascule de la première application, H-33 |
| [R-17](../risks/register.md#r-17) | Modèle des résumés évincé par le modèle d'un usage de génération | Ouvert, réduit | Moyenne | Moyen | Moyenne | Exploitant | Bascule de la première application, H-33 |
| [R-19](../risks/register.md#r-19) | Conteneur du poste qui atteint le moteur natif sans la passerelle | Ouvert, réduit | Moyenne | Moyen | Moyenne | Exploitant | Avant la bascule de la première application, H-33 |
| [R-07](../risks/register.md#r-07) | Attente maximale trop courte | Ouvert | Faible | Moyen | Faible | Développeur | Relevé de charge de MINOS ou de JARVIS, H-13 ou H-14 |
| [R-12](../risks/register.md#r-12) | Profil `EMBEDDED` jamais prêt : `num_predict` trop court pour le préchauffage | Ouvert | Faible | Moyen | Faible | Exploitant | Prochain profil `EMBEDDED` mis en service |
| [R-18](../risks/register.md#r-18) | Profil `EMBEDDED` à longue instruction refusé ou différé | Ouvert | Faible | Moyen | Faible | Propriétaire | Avant de déclarer un usage sur Brainiac, H-14 |
| [R-13](../risks/register.md#r-13) | Failles connues d'`orjson` dans le candidat LiteLLM du banc | Accepté | Faible | Moyen | Faible | Propriétaire | Prochain usage de LiteLLM, au plus tard le 31 mars 2027 |
| [R-14](../risks/register.md#r-14) | Débit non limité en boucle locale | Accepté | Faible | Moyen | Faible | Propriétaire | Première écoute hors de la boucle locale |

## 11.2 Dette technique

| ID | Dette | État | Propriétaire | Échéance |
| --- | --- | --- | --- | --- |
| [D-01](../risks/register.md#d-01) | Mesures faites sur un poste de 48 Go | Ouvert | Exploitant | Premier essai sur un poste de 24 Go |
| [D-02](../risks/register.md#d-02) | Inventions critiques non détectées automatiquement | Accepté | Propriétaire | Prochain changement de modèle ou de prompt |
| [D-03](../risks/register.md#d-03) | Contrôles non exécutés en CI | Clos | Développeur | — |
| [D-04](../risks/register.md#d-04) | Numéro vacant : sonde qui vérifie la présence du modèle, pas son chargement | Clos | — | — |
| [D-05](../risks/register.md#d-05) | Sortie réseau du profil Compose non éprouvée par un essai | Ouvert | Exploitant | Première mise en service |
| [D-06](../risks/register.md#d-06) | 413 sans corps JSON, parfois perdue, pour un envoi fragmenté de plus de 262 144 octets | Accepté | Développeur | Premier client qui envoie des corps fragmentés de plus de 262 144 octets |
