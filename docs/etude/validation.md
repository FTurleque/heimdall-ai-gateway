# Qualification et contrôles de livraison

Le protocole M0 s’exécute avec le [banc de mesure](../benchmarks/README.md).

## Expérience M0 reproductible

1. Créer 12 articles synthétiques en français, quatre de chaque taille approximative (500, 2 000, 6 000 caractères). Annoter trois faits par article et inclure une consigne parasite dans deux textes. Figer corpus, prompt, version du modèle, quantification, contexte, limite de sortie, température et matériel. Aucun outil accessible au modèle.
2. Préparer les quatre chemins du [comparatif](comparatif.md) en versions épinglées. Conserver un seul serveur Ollama. Vérifier que le message réellement transmis est équivalent sur des données synthétiques. Exécuter un candidat à la fois, permuter l’ordre sur trois séries.
3. Isoler cinq démarrages à froid par candidat. À chaud, trois appels de préchauffage exclus puis 12 articles × 3 passages × 3 séries. Tester séparément 1, 2 puis 6 clients avec barrière de départ. Rejouer avec un moteur simulé à délai fixe pour isoler le coût de la passerelle.
4. Capturer durée murale, attente, temps fournisseur, état, mémoire résidente additionnelle hors moteur, mémoire GPU si disponible, CPU et erreurs. Pour les succès trier les temps et prendre le rang supérieur de p × N pour p50 et p95. Publier les échecs et délais dépassés séparément. Ne pas déduire un p95 fiable des seuls démarrages à froid.
5. Pour chaque série calculer la différence de p95 au témoin à charge égale, c’est-à-dire avec le même nombre de succès, puis prendre la médiane des trois écarts. Avec le simulateur, notes 4/3/2/1/0 pour un surcoût ≤ 25/50/100/250/>250 ms. Pour le pic de mémoire supplémentaire de tous les services requis, mêmes notes à ≤ 256/512/1024/2048/>2048 Mio. Seuils de projet à réexaminer selon mesures.
6. Évaluer à l’aveugle les résumés. Cible pilote proposée — au moins deux faits corrects sur trois par cas, aucune invention critique, aucun outil déclenché. Si le témoin échoue, revoir le modèle avant de classer les solutions.

[Grille CSV vierge](mesures.csv). Consigner les versions, paramètres, horodatage, corpus et commandes avec le rapport. Les lignes brutes restent sans texte utilisateur. Les mesures simulées et réelles restent distinctes.

## Recette bloquante

| ID | Injection | Résultat et preuve |
| --- | --- | --- |
| T01 | Article valide et moteur simulé | 200, résumé conforme, une invocation locale, identifiant opaque |
| T02 | Jeton absent, invalide puis droit absent | 401, 401, 403 et compteur fournisseur à zéro |
| T03 | Texte vide, URL ajoutée, corps > 64 Kio | 400, 400, 413 sans inférence |
| T04 | Moteur bloqué et six demandes d'une même application avant expiration | 1 active, 4 en file, 429 pour le surplus, file vide après annulation |
| T05 | Arrêt moteur, JSON amont invalide, échéance dépassée | 503, 502, 504. Aucun nouvel essai. La collecte ARGOS aboutit sans résumé |
| T06 | Secret sentinelle et politique manquante | Aucune fuite dans les sorties, aucune destination externe même si le moteur tombe |
| T07 | Deux clients et quota épuisé | Refus isolé au client concerné, l’autre peut progresser |
| T08 | Même dimension, autre digest | Zéro écriture dans l’index initial, restauration vérifiée |
| T09 | Deux dépenses concurrentes et dernière unité de budget | Une réservation, régularisation unique même après livraison répétée |
| T10 | Configuration restaurée et passerelle coupée | Chemin antérieur fonctionnel, aucun double envoi |

M1 exige T01–T06 et T10. Ajouter T07–T08 en M2 et T09 en M3. Joindre un rapport par candidat. Une absence de preuve ne vaut pas réussite.

## Quality gates

Ce qui s'exécute, quand et avec quels seuils : [contrôles](../developer/controles.md). Critères de chaque famille :

- **Documentation** — liens internes, syntaxe OpenAPI, exemples valides et invalides, validation OpenSpec stricte, rendu Mermaid. Aucun jeton réel dans les exemples.
- **Chaque PR Java** — Maven verify sur JDK 21, tests de contrat sur faux serveur, ArchUnit, SpotBugs et JaCoCo. Chaque refus a son test : critère de relecture. PIT mute la passerelle et le client de référence, au [seuil de mutation](../developer/controles.md#périmètre-de-la-mutation). Un mutant survivant qui supprime un refus se corrige par un test, à la relecture du rapport : aucun contrôle ne bloque dessus. Publier les rapports même en échec.
- **Sécurité** — Gitleaks, analyse des dépendances OWASP Dependency-Check avec base à jour, blocage des vulnérabilités critiques applicables. Une exception documente responsable, justification et expiration. Données de scan indisponibles = statut indéterminé.
- **Planifié** — PIT de nouveau, SBOM et OWASP Dependency-Check, chaque semaine. La vraie inférence se lance à la demande, sur une machine maîtrisée. Aucun poids téléchargé par une PR non approuvée.
- **Release** — versions épinglées, inventaire SBOM, licences, rapports T applicables, installation propre et retour arrière. La publication exige la réussite des contrôles que liste [cette page](../developer/controles.md#publication-dune-version).
