# Registre des risques et de la dette

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-14  
> **But** : Détailler, prioriser et attribuer les risques d'architecture et la dette assumée.

Depuis l'arrêt à M0, les risques R-02 à R-09 et les dettes ne s'appliquent qu'à une reprise du projet. Probabilité, impact et exposition sont des estimations à valider par le propriétaire. Aucune date de calendrier n'est fixée : l'échéance est une tâche du [backlog](../../etude/backlog.md) ou un jalon.

## R-01

| Attribut | Valeur |
| --- | --- |
| **Risque** | Service inutile : Ollama direct suffit |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Constaté en M0 : chaque application a son propre moteur, et seule ARGOS utilise le sien |
| **Mitigation** | Arrêt à M0, décidé dans [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md) |
| **Propriétaire** | Propriétaire |
| **Échéance** | Traité : arrêt à M0 |

## R-02

| Attribut | Valeur |
| --- | --- |
| **Risque** | Mémoire insuffisante sur 24 Go |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Pagination, modèle souvent rechargé |
| **Mitigation** | Réduire contexte, concurrence ou modèle |
| **Propriétaire** | Exploitant |
| **Échéance** | H-10 |

## R-03

| Attribut | Valeur |
| --- | --- |
| **Risque** | Indisponibilité centrale |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Hausse des 503 |
| **Mitigation** | Vérifier le mode dégradé, rétablir le chemin direct |
| **Propriétaire** | Responsable de l'application |
| **Échéance** | H-08 |

## R-04

| Attribut | Valeur |
| --- | --- |
| **Risque** | Régression du moteur ou d'un produit amont |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Réponse partielle, publications arrêtées |
| **Mitigation** | Épingler les versions, tester le contrat avant mise à jour |
| **Propriétaire** | Développeur |
| **Échéance** | H-07 |

## R-05

| Attribut | Valeur |
| --- | --- |
| **Risque** | Données envoyées hors du poste |
| **Probabilité · impact · exposition** | Faible · Élevé · Moyenne |
| **Signal précoce** | Destination inconnue |
| **Mitigation** | Couper la route, vérifier les sorties |
| **Propriétaire** | Exploitant |
| **Échéance** | H-05 |

## R-06

| Attribut | Valeur |
| --- | --- |
| **Risque** | Famine des petits clients |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Attente différente selon le client |
| **Mitigation** | Une file par client, puis rejouer la charge |
| **Propriétaire** | Développeur |
| **Échéance** | M2 |

## R-07

| Attribut | Valeur |
| --- | --- |
| **Risque** | Attente maximale trop courte |
| **Probabilité · impact · exposition** | Élevée · Moyen · Élevée |
| **Signal précoce** | Constaté en M0 : 8 refus sur 108 à deux clients |
| **Mitigation** | Porter l'attente de 2 s à environ 10 s et mesurer |
| **Propriétaire** | Développeur |
| **Échéance** | H-06 |

## R-08

| Attribut | Valeur |
| --- | --- |
| **Risque** | Consigne parasite suivie par le modèle |
| **Probabilité · impact · exposition** | Élevée · Moyen · Élevée |
| **Signal précoce** | Constaté en M0 sur un article piégé sur deux |
| **Mitigation** | Renforcer le prompt ou changer de modèle ; n'ouvrir aucun outil |
| **Propriétaire** | Développeur |
| **Échéance** | H-07 |

## R-09

| Attribut | Valeur |
| --- | --- |
| **Risque** | Premier chargement plus long que l'échéance |
| **Probabilité · impact · exposition** | Élevée · Moyen · Élevée |
| **Signal précoce** | Constaté en M0 : plus de 120 s |
| **Mitigation** | Précharger le modèle avant d'ouvrir le service |
| **Propriétaire** | Exploitant |
| **Échéance** | H-06 |

## D-01

| Attribut | Valeur |
| --- | --- |
| **Dette** | Mesures faites sur un poste de 48 Go |
| **Origine** | M0 |
| **Coût de portage** | Profil de 24 Go non prouvé |
| **Remboursement** | Rejouer le banc sur la cible |
| **Propriétaire** | Exploitant |
| **Échéance** | H-10 |

## D-02

| Attribut | Valeur |
| --- | --- |
| **Dette** | Inventions critiques non détectées automatiquement |
| **Origine** | M0 |
| **Coût de portage** | Relecture humaine à refaire si le modèle ou le prompt change |
| **Remboursement** | Fait pour M0 : [relecture](../../benchmarks/m0/relecture.md), aucune invention critique |
| **Propriétaire** | Propriétaire |
| **Échéance** | Avant une reprise |

## D-03

| Attribut | Valeur |
| --- | --- |
| **Dette** | Contrôles non exécutés en CI |
| **Origine** | M0 |
| **Coût de portage** | Vérification locale seulement |
| **Remboursement** | Écrire les workflows |
| **Propriétaire** | Développeur |
| **Échéance** | H-09 |

## D-04

| Attribut | Valeur |
| --- | --- |
| **Dette** | Sonde qui vérifie la présence du modèle, pas son chargement |
| **Origine** | `HealthResource` |
| **Coût de portage** | « Prêt » peut précéder une longue attente |
| **Remboursement** | Définir la disponibilité par le chargement |
| **Propriétaire** | Développeur |
| **Échéance** | H-06 |

## D-05

| Attribut | Valeur |
| --- | --- |
| **Dette** | Profil Compose décrit, jamais exécuté |
| **Origine** | Étude |
| **Coût de portage** | Isolation réseau non prouvée |
| **Remboursement** | Écrire et essayer le profil |
| **Propriétaire** | Exploitant |
| **Échéance** | H-10 |

## D-06

| Attribut | Valeur |
| --- | --- |
| **Dette** | Réponse 413 sans corps JSON au-delà de 1 Mio |
| **Origine** | Limite de Quarkus |
| **Coût de portage** | Écart au contrat |
| **Remboursement** | Traduire cette erreur du serveur |
| **Propriétaire** | Développeur |
| **Échéance** | H-04 |

## D-07

| Attribut | Valeur |
| --- | --- |
| **Dette** | Désactivation du cloud d'Ollama non vérifiée par la passerelle |
| **Origine** | Prototype |
| **Coût de portage** | Repose sur le réglage du moteur |
| **Remboursement** | Vérifier au démarrage ou documenter le contrôle |
| **Propriétaire** | Développeur |
| **Échéance** | H-05 |
