## Context

Le pilote cible un poste individuel. H-03 précède le choix de pile. Voir le [dossier arc42](../../../../docs/etude/architecture.md).

## Goals / Non-Goals

Garantir une destination locale et une attente bornée. Aucun stockage du texte, aucune conversation persistante et aucune exposition des fonctions d’administration du moteur.

## Decisions

POST /v1/summaries avec jeton Bearer par application. Le client fournit `text` et, au choix, `responseSchema`, le schéma JSON de la réponse (ARCH-003). Générer un UUID par demande, ne jamais accepter une identité déclarée dans le corps. Refuser les médias autres que JSON (415). Appliquer les limites avant la construction du prompt. Réserver la place de sortie dans le contexte du modèle et refuser par 422 si l’entrée ne tient pas. Utiliser un comptage compatible avec le tokenizer retenu ou une borne supérieure démontrée : ici un jeton couvre au moins un octet UTF-8.

**Schéma de réponse.** Racine de type `object` ; mots-clés `type`, `properties`, `required`, `items`, `additionalProperties` booléen, `format` égal à `date` ; 4 096 octets et 5 niveaux au plus. La liste est fermée : toute référence, interne ou externe, est refusée par construction. La passerelle transmet le schéma au paramètre `format` d'Ollama puis vérifie elle-même la sortie. `format` reste une annotation. La réponse porte `output`, un objet, quand la demande porte `responseSchema`, et `summary` sinon.

**Prompt.** Instruction fixe en français dans le message système ; texte du client entre balises `<article>` dans un message utilisateur qui se termine par un rappel. Une balise `article` contenue dans le texte est neutralisée. Aucun outil.

**Moteur.** Ollama `/api/chat` avec `stream=false`, contexte de 16 384 jetons pour que l'entrée d'ARGOS, jusqu'à 8 000 caractères, tienne sous la borne en octets. Vérifier la fin de génération, la présence du texte et sa taille ; refuser une sortie tronquée ou non conforme. Réponse du moteur bornée à 1 Mio.

**Destination.** Boucle locale, ou hôte nommé dans `heimdall.engine.allowed-hosts` pour un réseau de conteneurs isolé ; un modèle cloud empêche le démarrage. Avant chaque inférence et chaque chargement, `/api/status` doit déclarer le cloud désactivé.

**Longueur.** Trois phrases au plus, limite retenue par le propriétaire.

**Portée chez ARGOS.** Seules `resume-alerte`, `resume-actualite` et `resume-avis` passent par HEIMDALL ; les autres tâches appellent Ollama directement. Voir [intégration](../../../../docs/etude/integration.md#adaptateur-pilote).

**Compteurs.** Après H-08 ; le journal par demande suffit au pilote.

**Disponibilité.** La passerelle charge le modèle au démarrage et prolonge son maintien toutes les 30 s (`keep_alive` de 5 min). Après le premier chargement, elle résume un texte fixe synthétique en occupant la place active, dans le délai de chargement (5 min) : la première inférence d'un moteur dont le cache de calcul est vide dépasse l'échéance d'une demande. Un échec est retenté au cycle suivant. `/health/ready` répond 200 quand cet échauffement a réussi et que `/api/ps` montre le modèle chargé.

Codes 400/401/403/413/415/422/429/502/503/504 associés respectivement à INVALID_INPUT, UNAUTHENTICATED, FORBIDDEN, TOO_LARGE, UNSUPPORTED_MEDIA, CONTEXT_LIMIT, BUSY, BAD_RESPONSE, UNAVAILABLE, TIMEOUT.

## Risks / Trade-offs

1 traitement actif, 4 en file FIFO, 10 s d’attente maximale, 30 s au total depuis réception, connexion plafonnée à 2 s dans le temps restant. Attente en file épuisée = 429. Échéance globale = 504. Fixer pour le pilote ARGOS une échéance inférieure à son délai client, marge réseau comprise. [Mesures](../../../../docs/benchmarks/m1/mesures-passerelle.md) : la pire file observée attend 8,5 s.

Le modèle reste en mémoire graphique tant que la passerelle tourne, puis 5 min. L'échauffement a lieu une fois par processus : un moteur recréé sans son cache de calcul pendant que la passerelle tourne n'est pas réchauffé. La vérification du cloud exige un Ollama qui expose `/api/status` et démarré avec `OLLAMA_NO_CLOUD=1`. Une consigne glissée en note à l'assistant est encore suivie dans un essai ajouté sur dix.

## Migration Plan

Activer sur données synthétiques, puis sur un espace pilote autorisé. Restaurer le fournisseur ARGOS précédent par configuration après vidage des demandes. Ne pas rejouer le travail incertain.

## Open Questions

Quel délai ARGOS accepte-t-il en production et quel modèle tient dans la mémoire réellement libre ? Le poste mesuré a 48 Go ; rien n'est prouvé pour 24 Go.
