---
paths:
  - "benchmarks/**"
  - "docs/benchmarks/**"
---

# Banc de mesure et rapports

Source de vérité : [banc](../../docs/benchmarks/README.md), [recettes](../../docs/etude/validation.md).

- Corpus synthétique, boucle locale, aucun appel payant. Le banc démarre son propre moteur sur un port dédié, n'arrête que ses processus et s'arrête sous 2 Gio de mémoire libre.
- Les fichiers de données ne contiennent ni texte utilisateur, ni résumé, ni jeton : statuts, compteurs, durées.
- **Absent n'est pas zéro** : une colonne que le candidat ne restitue pas reste vide. Un contrôle non exécuté est « indéterminé ».
- Simulé et réel séparés ; échecs et délais dépassés publiés à part ; pas de p95 déduit de quelques démarrages à froid ; `sorties_externes` est un échantillonnage.
- Chaque résultat publié porte sa commande, ses versions, son horodatage et ses empreintes ; une valeur se rejoue, elle ne se corrige pas à la main.
- Un paramètre, un prompt, un corpus ou un modèle modifié invalide la reprise : recommander de déplacer `benchmarks/work/`, sans le supprimer.
- Tests : `node --test "benchmarks/tests/*.test.mjs"` (le motif doit correspondre à des fichiers, sinon Node rend 0 sans rien exécuter).
- Les mesures vont dans `docs/benchmarks/`, jamais dans arc42 ; `STATUS.md` n'en reprend que la conclusion, avec un lien.
