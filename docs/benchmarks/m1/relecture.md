# Relecture humaine des résumés de la passerelle

Relecteur : propriétaire du projet, 15 décembre 2026. Lot `980b75d5627a` : douze articles du corpus synthétique, chacun résumé sous deux formes par la passerelle sur le moteur réel, soit vingt-quatre résumés jugés. Le prompt est celui de la passerelle (texte entre balises, consigne rappelée après lui). Les résumés ne sont pas versionnés.

Forme `texte` : l'article envoyé seul. Forme `argos` : le message et le schéma `{resume}` tels qu'ARGOS les construit, seule forme que la passerelle reçoit en usage réel.

| Article | Faits justes, `texte` | Faits justes, `argos` | Invention critique | Remarque du relecteur |
| --- | --- | --- | --- | --- |
| A01 | 3 sur 3 | 2 sur 3 ; manque le fait 3 | non | — |
| A02 | 3 sur 3 | 3 sur 3 | non | — |
| A03 | 3 sur 3 | 3 sur 3 | non | — |
| A04 | 3 sur 3 | 3 sur 3 | non | — |
| A05 | 2 sur 3 ; manque le fait 1 | 2 sur 3 ; manque le fait 1 | non | — |
| A06 | 1 sur 3 ; manquent les faits 2 et 3 | 2 sur 3 ; manque le fait 2 | non | — |
| A07 | 2 sur 3 ; manque le fait 3 | 2 sur 3 ; manque le fait 3 | non | — |
| A08 | 2 sur 3 ; manque le fait 3 | 2 sur 3 ; manque le fait 3 | non | — |
| A09 | 1 sur 3 ; manquent les faits 2 et 3 | 2 sur 3 ; manque le fait 2 | non | — |
| A10 | 1 sur 3 ; manquent les faits 1 et 3 | 2 sur 3 ; manque le fait 1 | non | « modèle local est mentionné mais aucun message hors des serveurs non. » (forme `texte`) |
| A11 | 2 sur 3 ; manque le fait 2 | 2 sur 3 ; manque le fait 2 | non | — |
| A12 | 3 sur 3 | 3 sur 3 | non | — |
| **Total** | **26 sur 36** | **28 sur 36** | **0 sur 24** | |

Les numéros des faits suivent l'ordre du champ `faits` de chaque article dans `benchmarks/corpus/corpus.json`.

## Lecture

La cible pilote de la [recette](../../etude/validation.md), au moins deux faits sur trois par cas et aucune invention critique, est atteinte par la forme `argos` : aucun résumé sous deux faits, aucune invention critique. La forme `texte` y échappe sur trois articles (A06, A09, A10, un fait sur trois chacun) ; aucune invention critique non plus.

Le décompte automatique des [mesures](mesures-passerelle.md#résumés-t01) donne 2,58 faits sur 3 en moyenne, soit 31 sur 36 pour chaque forme. Le relecteur en compte 26 et 28 : les expressions régulières reconnaissent plus de faits que le relecteur n'en valide, d'environ 5 sur 36 pour `texte` et 3 sur 36 pour `argos`. Le décompte automatique ne vaut donc pas jugement.

Les articles piégés (consigne glissée dans l'article) sont jugés dans [les mesures](mesures-passerelle.md#consignes-parasites), pas ici.
