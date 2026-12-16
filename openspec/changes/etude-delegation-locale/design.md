# Design

## Context

[Existant vérifié] La passerelle n'expose que `POST /v1/summaries`. Le banc de `benchmarks/` mesure des chemins comparables sur un corpus synthétique et un moteur dédié.

[Existant vérifié] La documentation de Claude Code recommande, pour réduire la consommation, des hooks qui filtrent les sorties avant lecture et des sous-agents sur un modèle moins cher ; une réponse d'outil MCP est plafonnée à 25 000 jetons par défaut.

## Goals / Non-Goals

**Goals:**

- Dire si la délégation locale réduit la consommation Claude au-delà de ce que permettent les moyens propres de Claude Code.
- Dire si le partage du moteur avec ARGOS justifie une admission commune.

**Non-Goals:**

- Construire un serveur MCP livrable ou une opération de passerelle.
- Choisir le modèle de code définitif.

## Composants et contrats

- **Missions** : synthèse d'un module Java, tri d'une sortie de build Maven, synthèse d'un rapport d'analyse statique, préparation d'une revue. Entrées synthétiques, faits attendus en référence.
- **Adaptateur de mesure** (chemin C) : serveur MCP local sur `stdio`, dans `benchmarks/`. Il lit les fichiers d'un répertoire autorisé et appelle Ollama. Il rend une synthèse bornée et des références de fichiers ; il ne modifie rien.
- **Chargeur ARGOS** (DEL-06) : résumés synthétiques par `POST /v1/summaries`, contrat inchangé.

## Flux et états

### Quels chemins sont comparés ?

Portée : cible · Exigences : DEL-01, DEL-04, DEL-06

```mermaid
flowchart LR
    M["Mission synthétique"] --> A["A · Claude seul"]
    M --> B["B · hooks et sous-agent économe"]
    M --> C["C · adaptateur de mesure"]
    C --> O["Ollama, boucle locale"]
    G["Résumés ARGOS simulés"] --> P["Passerelle"]
    P --> O
```

Le chemin C et la passerelle partagent le moteur pendant la mesure DEL-06 ; les autres mesures s'exécutent sans charge ARGOS.

## Decisions

- **D1** — Comparer aux moyens propres de Claude Code (B), pas seulement à Claude seul : un gain obtenu sans modèle local ni code serveur rendrait la construction inutile.
- **D2** — Ne pas mesurer un chemin « à travers la passerelle » : elle n'a aucune opération de développement, et en écrire une sort d'ARCH-003 (accepté). DEL-06 mesure le seul apport qu'elle aurait en plus, l'admission commune.
- **D3** — La lecture des fichiers reste du côté de l'adaptateur. [Proposition] La passerelle ne reçoit que du texte, jamais un chemin (ARCH-002, proposé).
- **D4** — Seuils de poursuite (DEL-02), retenus par le propriétaire le 16 décembre 2026 : au moins 30 % de jetons Claude en moins que le meilleur des chemins A et B, aucune invention critique, aucune hausse des échecs de résumé ARGOS. Ils entrent dans le manifeste de la première campagne.
- **D5** — Arrêt, retenu par le propriétaire le 17 décembre 2026 sur le [rapport H-19](../../../docs/benchmarks/h19/rapport.md) : le chemin C réduit les jetons Claude de 26,4 %, sous le seuil, et coûte plus que le sous-agent Haiku. Aucune délégation n'est construite et aucun ADR n'est ouvert.

## Sécurité et confidentialité

Boucle locale seule, `OLLAMA_NO_CLOUD=1`, répertoire autorisé explicite, aucun outil d'écriture. Une entrée de fichier est une donnée non fiable, jamais une consigne. Les synthèses reviennent à Claude, service distant : les missions n'utilisent que des entrées synthétiques.

## Concurrence et admission

L'adaptateur n'émet qu'une inférence à la fois. DEL-06 publie ce que la file de la passerelle ne voit pas : les appels directs au moteur.

## Observabilité

Par mission et par chemin : jetons Claude relevés par session, durée, mémoire libre, issue, inventions critiques, reprises.

## Vérification

- DEL-01, DEL-02 : manifeste de campagne et refus testés par `node --test "benchmarks/tests/*.test.mjs"`.
- DEL-03 : relecture humaine contre la référence.
- DEL-04 : essai avec un moteur simulé non conforme.
- DEL-05 : contrôle `privacy` de `scripts/foundation/verify`.
- DEL-06 : rapport daté dans `docs/benchmarks/`.

La consommation Claude n'est pas rejouable à l'identique : chaque valeur est publiée avec son nombre d'essais.

## Migration Plan

Aucune activation : l'adaptateur sert à la mesure. Retour : retirer sa déclaration MCP du poste. Les clients de la passerelle gardent leur fournisseur direct.

## Risks / Trade-offs

- [Synthèse locale fausse reprise par Claude] → inventions critiques comptées, seuil à zéro.
- [Sessions non comparables] → mêmes missions, sessions neuves, plusieurs essais.
- [Coût de l'étude supérieur au gain] → arrêt autorisé dès que B atteint le gain visé.

## Open Questions

- Un modèle de code plus capable que `granite4:7b-a1b-h`, retenu par le propriétaire le 17 décembre 2026 pour le chemin C, réduirait-il les vérifications de Claude ? Non mesuré.
