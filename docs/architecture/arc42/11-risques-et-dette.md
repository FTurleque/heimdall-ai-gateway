# 11. Risques et dette

| Risque | Signal précoce | Réduction | Responsable proposé |
| --- | --- | --- | --- |
| Service inutile | Ollama direct satisfait les besoins réels | Arrêter à M0 | Propriétaire |
| Pression mémoire | Pagination ou modèle fréquemment rechargé | Réduire contexte, concurrence ou modèle | Exploitation |
| Indisponibilité centrale | Hausse des 503 | Vérifier le mode dégradé, restaurer le chemin précédent | Équipe cliente |
| Régression fournisseur | Réponse partielle ou schéma modifié | Bloquer la mise à jour par tests de contrat | Maintenance |
| Données envoyées hors poste | Destination inconnue | Couper la route, vérifier les sorties | Exploitation |
| Famine des petits clients | Attente par client divergente | Files par client et tourniquet en M2, puis rejouer la charge | Maintenance |
| Produit amont peu actif | Aucune publication ni correctif récent | Épingler, évaluer une alternative avant adoption | Propriétaire |
| Attente maximale trop courte | 429 dès deux clients simultanés | Réviser la borne de 2 s selon les mesures | Maintenance |

## Dette connue

| Élément | Effet | Échéance |
| --- | --- | --- |
| Mesures sur un poste de 48 Go | Profil de 24 Go non prouvé | H-10 |
| Fidélité évaluée par expressions | Inventions critiques non détectées automatiquement | Relecture humaine de M0 |
| Contrôles de fondation non activés en CI | Application locale seulement | H-09 |
| Profil Compose décrit, non exécuté | Isolation réseau non prouvée | H-10 |
