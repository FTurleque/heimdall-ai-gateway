# Pratiques des projets voisins

Lecture seule des clones locaux, aux révisions ci-dessous. Aucun identifiant de décision, mémoire d'agent, réglage personnel ou hook n'est importé.

| Dépôt | Révision consultée |
| --- | --- |
| MINOS | `062da0d95ee884e2b87b33801e125a8023b0bb41` |
| MORPHEUS | `f7e34812bf81bcd80b4a0999e6052e668be8c3de` |
| NEXUS | `6e0a5aaf4f521765982aa0daf4bd279cfd1caed4` (branche locale `docs/audit-cloture-qua-34`) |
| ARGOS | `18b65104b59bdedf4548b6590df90fab8aeccaaf` |
| JARVIS | `1bf2612e616f3323814caf60e76525b4808cd400` |
| ARIANE | `9b632142aeb1bd630bad588a5b23c47a7342e7df` (contrat Ollama seulement) |

| Pratique | Source | Choix pour HEIMDALL | Raison |
| --- | --- | --- | --- |
| Schéma `detailed-uml` | MINOS, NEXUS, ARGOS : `openspec/schemas/detailed-uml/` | Adaptée | Même chaîne de quatre artefacts, gabarits réécrits sans règle métier |
| Registre unique `docs/architecture/adr` | MINOS, MORPHEUS : `.archgate/config.json` | Reprise | Une seule source lue par les humains et par Archgate |
| README de renvoi dans `.archgate/adrs` | ARGOS : `.archgate/adrs/README.md` | Reprise | La détection du projet attend ce dossier |
| Empreintes du schéma officiel | NEXUS : `scripts/openspec/` | Adaptée | Signale une évolution amont avant mise à jour |
| Analyse Mermaid par le parseur officiel | NEXUS : `scripts/openspec/` | Reprise | Détecte une syntaxe que GitHub n'affichera pas |
| Installation d'Archgate avec empreinte vérifiée | NEXUS : `scripts/release/install-archgate.sh` | Adaptée | Contrôle étendu à Windows |
| Niveau de preuve étiqueté | ARGOS : `docs/architecture/arc42/` | Adaptée | Sépare existant, expérience et cible |
| Exigences numérotées `PREFIXE-NN` | ARGOS : `openspec/` | Adaptée | Lie exigence, test et preuve |
| Identifiants d'ADR par domaine | MINOS, MORPHEUS | Adaptée | Préfixe du domaine et trois chiffres, séquence propre à HEIMDALL |
| Vues `C4Context`, `C4Container`, `C4Component` | NEXUS : `docs/architecture/arc42/` | Reprise | Notation C4 native de Mermaid |
| Second contrôle en Python | MINOS | Écartée | Doublonnerait la commande unique |
| Règles de modules et de domaine | Tous | Écartée | Propres à chaque produit |
