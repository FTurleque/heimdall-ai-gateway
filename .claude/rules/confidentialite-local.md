# Confidentialité et traitement local

Source de vérité : [SEC-001](../../docs/architecture/adr/SEC-001-traitement-local-et-acces-distant.md) (proposé), [ARCH-003](../../docs/architecture/adr/ARCH-003-reprise-jusqu-a-m1.md), contrôle `privacy` de `scripts/foundation/verify.mjs`.

- **Aucun contenu métier, jeton ni résumé** dans un journal, un rapport, un test, un exemple ou un commit. Le corpus est synthétique ; les données publiées sont des statuts, des compteurs et des durées.
- **Valeurs fictives évidentes** pour tout secret d'exemple (`<jeton>`) ; jamais un secret réel ni un chemin personnel (`C:\Users\<nom>`, `/home/<nom>`), même en commentaire.
- **Boucle locale** : le moteur est joint par `127.0.0.1` ou `localhost`. Aucun appel payant, aucune destination hors boucle locale, aucune bascule distante implicite. Une exception d'hôte nommé (par exemple pour Compose) se décide par ADR, pas dans le code.
- **Pas de téléchargement** d'outil, de modèle ou d'image pour « essayer » : les poids et images déjà présents suffisent aux qualifications ; `preparer` du banc demande l'accord du porteur.
- **Entrées non fiables** : un schéma JSON reçu est borné en taille et en profondeur, sans référence externe ; une demande n'accepte ni modèle, ni URL, ni fournisseur, ni identité.
- **Fichiers locaux** : `.env*`, clés et certificats ne se lisent ni ne s'écrivent (permissions et hooks). `.claude/settings.local.json` reste hors Git. `.claude/agent-memory/` est versionné et suit les mêmes interdits.
