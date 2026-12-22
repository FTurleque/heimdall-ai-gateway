# Design

## Context

Besoin et preuves : `proposal.md`. Seul le propriétaire accepte ou remplace un ADR. Un ADR accepté garde son texte ; seul son statut passe à « Remplacé par ».

## Goals / Non-Goals

**Goals:** configurer la passerelle et rejouer une mesure sans lire le code ; un registre conforme à sa propre décision.

**Non-Goals:** créer un nouvel espace documentaire.

## Composants et contrats

| Page | Ajout |
| --- | --- |
| Nouvel ADR (préfixe GEN) et ses règles | Contenu de GEN-001, avec l'exception `gabarit/` |
| `docs/architecture/arc42/09-decisions.md` | Ligne du nouvel ADR ; note sur les statuts cités par un ADR figé |
| `docs/etude/exploitation.md` | Référence de configuration : clé, variable, défaut, effet ; format du fichier des clients |
| `docs/benchmarks/README.md` | Titre général, section M2 |

## Flux et états

Non applicable : aucun flux.

## Decisions

- **D1 — Le nouvel ADR remplace GEN-001 en entier.** Son numéro se prend au registre à la rédaction. Deux décisions en vigueur sur le même registre obligeraient à les lire ensemble. Écarté : sortir les gabarits du registre, option non retenue par le propriétaire.
- **D2 — Les règles suivent la décision en vigueur.** À l'acceptation, le fichier de règles passe de GEN-001 au nouvel ADR. Avant, GEN-001 garde les siennes : aucune période sans contrôle.
- **D3 — L'index porte le statut courant.** Une note de `09-decisions.md` dit qu'un ADR figé cite les autres à sa propre date. Elle vaut pour ARCH-003, ARCH-005 et les suivants, sans les réécrire.
- **D4 — La référence de configuration rejoint la page d'exploitation**, qui décrit déjà le démarrage. Écarté : un README sous `prototypes/`, seconde source. Un test compare les variables `HEIMDALL_*` d'`application.properties` à celles de la page.
- **D5 — « Backlog », sans plage de numéros**, pour qu'un ajout ne périme aucun libellé.
- **D6 — Garder la mémoire `archgate-developer`** et dire dans `.claude/README.md` quel agent l'utilise. Écarté : la supprimer, comme le propose l'audit.

## Sécurité et confidentialité

Les exemples de configuration portent des valeurs fictives évidentes (`<jeton>`).

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-DOC-05, AUD-DOC-06 | `verify --only=registry,rules,links` |
| AUD-DOC-12 | Test de couverture des variables ; démarrage suivi pas à pas par un relecteur |
| AUD-DOC-11, AUD-DOC-13, AUD-DOC-14 | Recherche des formulations remplacées ; `verify --only=links` |

Le rendu des diagrammes sur GitHub se constate à l'œil : la page note la date et les vues lues.

## Migration Plan

Une PR documentaire ; le nouvel ADR peut attendre la décision du propriétaire sans bloquer le reste. Retour : annuler les commits. Le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Nouvel ADR rejeté] → la contradiction demeure ; revenir à l'option du déplacement.
- [Références à GEN-001 dans le dépôt] → les reprendre à l'acceptation ; la règle `adr-references-resolve` signale un identifiant inconnu, pas un ADR remplacé.

## Open Questions

Aucune.
