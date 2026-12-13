## Context

Le pilote cible un poste individuel. H-03 précède le choix de pile. Voir le [dossier arc42](../../../docs/etude/architecture.md).

## Goals / Non-Goals

Garantir une destination locale et une attente bornée. Aucun stockage du texte, aucune conversation persistante et aucune exposition des fonctions d’administration du moteur.

## Decisions

POST /v1/summaries avec jeton Bearer par application. Le client fournit uniquement text. Générer un UUID par demande, ne jamais accepter une identité déclarée dans le corps. Refuser les médias autres que JSON (415). Appliquer les limites avant la construction du prompt. Réserver la place de sortie dans le contexte du modèle et refuser par 422 si l’entrée ne tient pas. Utiliser un comptage compatible avec le tokenizer retenu ou une borne supérieure démontrée.

Modèle local préchargé, instruction fixe en français, contenu dans un message utilisateur séparé. Aucun outil. Pour Ollama utiliser /api/chat avec stream=false. Vérifier la fin de génération, la présence du texte et sa taille. Refuser une sortie tronquée ou non conforme. Codes 400/401/403/413/415/422/429/502/503/504 associés respectivement à INVALID_INPUT, UNAUTHENTICATED, FORBIDDEN, TOO_LARGE, UNSUPPORTED_MEDIA, CONTEXT_LIMIT, BUSY, BAD_RESPONSE, UNAVAILABLE, TIMEOUT.

## Risks / Trade-offs

Valeurs initiales de laboratoire — 1 traitement actif, 4 en file FIFO, 2 s d’attente maximale, 30 s au total depuis réception, connexion plafonnée à 2 s dans le temps restant. Attente en file épuisée = 429. Échéance globale = 504. Fixer pour le pilote ARGOS une échéance inférieure à son délai client, marge réseau comprise. Réviser selon les mesures à froid.

## Migration Plan

Activer sur données synthétiques, puis sur un espace pilote autorisé. Restaurer le fournisseur ARGOS précédent par configuration après vidage des demandes. Ne pas rejouer le travail incertain.

## Open Questions

Quel délai ARGOS accepte-t-il en production et quel modèle tient dans la mémoire réellement libre ? Répondre par les mesures H-01 et H-03.
