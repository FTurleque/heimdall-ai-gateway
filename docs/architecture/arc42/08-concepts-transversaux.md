# 8. Concepts transversaux

Cible proposée, sauf mention contraire.

## Confidentialité

L'identité vient du jeton et la route de la politique serveur. Toute propriété inconnue est refusée. Le texte est une donnée non fiable : aucun accès à des outils, fichiers ou URL, et la réponse s'affiche comme du texte.

Aucun corps, jeton ou message d'erreur brut n'est conservé. La même règle vaut pour les traces des bibliothèques et du fournisseur.

## Politiques de routage

Une route associe client authentifié, tâche, classification des données, modèle, ressources et budget. La politique la plus restrictive s'applique. Une politique absente ou illisible refuse. Aucune bascule distante implicite ([ADR-0002](../adr/ADR-0002-traitement-local-et-acces-distant.md), proposé).

| Jalon | Opérations | Fournisseurs |
| --- | --- | --- |
| M1 | résumé | Ollama |
| M2 | vecteurs | Ollama |
| M3 | conversation, code, analyse, classification, traduction, compression | Mistral, OpenAI, Anthropic, Gemini, compatibles, un par un |

## Admission et priorité

M1 : un traitement actif, une file FIFO bornée et une attente maximale. M2 : files par client et tourniquet, pour éviter la famine des petits clients.

## Limites de contexte

La place de sortie est réservée avant l'appel. Une entrée trop longue est refusée par 422 plutôt que tronquée en silence.

## Résilience

Aucune répétition automatique. Une demande dont l'issue est inconnue n'est pas rejouée. La reprise est une décision du client.

## Observabilité

Compter par alias client borné, opération, issue et modèle approuvé. Ni texte ni identifiant de demande ne servent d'étiquette.

Cible M3 : une interface de supervision présente modèles, ressources, requêtes, coûts et politiques, sans contenu. Son opportunité est arbitrée en H-18.

## Budgets

M3 uniquement. Réserver atomiquement le coût maximal avant envoi, dans une transaction par budget. Régulariser une seule fois après mesure. Refuser si le tarif est inconnu, la base indisponible ou le solde insuffisant. Conserver la réservation d'une réponse perdue jusqu'au rapprochement. Une clé unique de demande et de client interdit les doublons.

## Compatibilité vectorielle

Chaque index porte une signature versionnée ([ADR-0004](../adr/ADR-0004-compatibilite-vectorielle.md), proposé). Une dimension identique ne prouve rien.
