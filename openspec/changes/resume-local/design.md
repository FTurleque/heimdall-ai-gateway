## Context

Le pilote cible un poste individuel. H-03 précède le choix de pile. Voir le [dossier arc42](../../../docs/etude/architecture.md).

## Goals / Non-Goals

Garantir une destination locale et une attente bornée. Aucun stockage du texte, aucune conversation persistante et aucune exposition des fonctions d’administration du moteur.

## Decisions

POST /v1/summaries avec jeton Bearer par application. Le client fournit text et, au choix, un schéma JSON de réponse (ARCH-003). Générer un UUID par demande, ne jamais accepter une identité déclarée dans le corps. Refuser les médias autres que JSON (415). Appliquer les limites avant la construction du prompt. Réserver la place de sortie dans le contexte du modèle et refuser par 422 si l’entrée ne tient pas. Utiliser un comptage compatible avec le tokenizer retenu ou une borne supérieure démontrée.

Modèle local préchargé, instruction fixe en français, contenu dans un message utilisateur séparé. Aucun outil. Pour Ollama utiliser /api/chat avec stream=false. Vérifier la fin de génération, la présence du texte et sa taille. Refuser une sortie tronquée ou non conforme. Codes 400/401/403/413/415/422/429/502/503/504 associés respectivement à INVALID_INPUT, UNAUTHENTICATED, FORBIDDEN, TOO_LARGE, UNSUPPORTED_MEDIA, CONTEXT_LIMIT, BUSY, BAD_RESPONSE, UNAVAILABLE, TIMEOUT.

## Risks / Trade-offs

Valeurs initiales de laboratoire — 1 traitement actif, 4 en file FIFO, 2 s d’attente maximale, 30 s au total depuis réception, connexion plafonnée à 2 s dans le temps restant. Attente en file épuisée = 429. Échéance globale = 504. Fixer pour le pilote ARGOS une échéance inférieure à son délai client, marge réseau comprise. Réviser selon les mesures à froid.

## Migration Plan

Activer sur données synthétiques, puis sur un espace pilote autorisé. Restaurer le fournisseur ARGOS précédent par configuration après vidage des demandes. Ne pas rejouer le travail incertain.

## Open Questions

Quel délai ARGOS accepte-t-il en production et quel modèle tient dans la mémoire réellement libre ? Le poste mesuré a 48 Go ; rien n'est prouvé pour 24 Go.

Points ouverts par les mesures M0 (`docs/benchmarks/m0/rapport-m0.md`), à trancher avant la tâche indiquée :

- H-04 — Forme du schéma dans la demande et du résultat dans la réponse, bornes de taille et de profondeur.
- H-04 — Au-delà de 1 Mio, le prototype répond 413 sans corps JSON : traduire cette erreur du serveur.
- H-06 — L'attente de 2 s refuse des demandes dès deux clients : mesurer une valeur proche de 10 s.
- H-06 — Service prêt quand le modèle est présent, ou quand il est chargé ? Le premier chargement a dépassé 120 s.
- H-07 — Le modèle suit la consigne parasite d'un article piégé sur deux : renforcer le prompt ou changer de modèle, puis rejouer les deux articles.
