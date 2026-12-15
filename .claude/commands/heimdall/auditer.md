---
description: Audit de HEIMDALL en lecture seule — décisions, contrat, politique locale, confidentialité, prototype, banc, CI, documentation, jalons ; constats prouvés et classés
argument-hint: [portée : decisions | contrat | confidentialite | prototype | banc | ci | documentation | assistants | tout]
allowed-tools: Agent, Read, Grep, Glob, Bash(git log*), Bash(git status*), Bash(git diff*), Bash(archgate check*), Bash(openspec validate*)
---

Portée : $ARGUMENTS (vide : tout).

Lance l'agent `heimdall-auditeur` (skill `heimdall-audit`) sur cette portée. Il ne modifie rien. Pour la cohérence du registre ADR, il peut s'appuyer sur les skills du poste `adr-check` et `adr-audit`.

Rends son rapport : verdict, constats classés (violation prouvée, écart documentaire, risque, absence de contrôle) avec fichier, ligne et preuve, contrôles exécutés, contrôles indéterminés, décisions qui reviennent au propriétaire. N'écris le rapport dans le dépôt que si le porteur le demande et désigne l'emplacement ; n'applique aucune correction (les corrections passent par `/heimdall:corriger` ou `/heimdall:evoluer`).
