# Recette avec ARGOS (H-10)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-16  
> **But** : Consigner les trois tâches de résumé d'ARGOS à travers la passerelle, puis la collecte d'ARGOS passerelle arrêtée.

Relevé brut : [recette-argos.json](recette-argos.json), sans texte, sans résumé ni jeton. Script : [recette-argos.mjs](../../../benchmarks/recette-argos.mjs). Synthèse : [qualification.md](qualification.md).

**Résultat** : les trois résumés passent par la passerelle avec un modèle réel ; passerelle arrêtée, ARGOS collecte, crée les impacts et l'alerte, et n'appelle aucun autre moteur. Aucun contrôle indéterminé dans le relevé.

## Conditions

| Élément | Valeur |
| --- | --- |
| ARGOS | Instance d'essai construite depuis `main` (`5f380299`), lancée sur le poste hors conteneur ; l'installation du porteur n'est ni utilisée ni modifiée |
| Services d'ARGOS | PostgreSQL 18 et Keycloak 26.7.4 jetables, sources et forges simulées de la pile de bout en bout d'ARGOS, le tout sur la boucle locale ; comptes et données synthétiques |
| Passerelle | Profil Windows, commit `3c7add7`, port 8085 |
| Moteur | Ollama 0.40.22 lancé par la recette sur `127.0.0.1:11500`, cloud désactivé, `granite4:7b-a1b-h` |
| Repli à détecter | L'adresse Ollama directe d'ARGOS désigne un témoin qui compte les appels et répond 503 |
| Mémoire | Tas borné à 256 Mio (passerelle) et 512 Mio (ARGOS), conteneur Keycloak à 1 Gio |

## Rejouer

Construire la passerelle et ARGOS, avec les images `postgres:18` et `quay.io/keycloak/keycloak:26.7.4` présentes :

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package
```

```powershell
mvn -f <dépôt ARGOS>/argos-server/pom.xml package -DskipTests
```

```powershell
$env:ARGOS_DIR = "<dépôt ARGOS>"; node benchmarks/recette-argos.mjs
```

La recette s'arrête sous 2 Gio de mémoire libre et publie alors les contrôles non exécutés comme indéterminés.

## Passerelle en service

| Contrôle | Résultat | Preuve |
| --- | --- | --- |
| Résumé d'alerte | Disponible dans l'alerte | `resume_alerte`, `appels_ia_passerelle_active` |
| Résumé d'actualité | Disponible | `resume_actualite` |
| Résumé d'avis | Produit, pour un utilisateur dont la préférence de contenu demande les résumés | `appels_ia_passerelle_active` |
| Journal d'ARGOS | Trois appels `HEIMDALL`, tous `PRODUIT` | `appels_ia_passerelle_active` |
| Journal de la passerelle | Trois demandes, trois issues `OK` | `journal_passerelle` |
| Moteur | Quatre inférences : l'échauffement et les trois résumés | `demandes_recues_par_le_moteur` |

## Passerelle arrêtée (T05)

| Contrôle | Résultat |
| --- | --- |
| Collecte | Le nouvel avis est lu sur la source simulée |
| Impacts | Les deux avis donnent un impact ouvert |
| Alerte | Créée, sans résumé, état « indisponible » |
| Actualité | Extrait sans IA à la place du résumé |
| Appels IA | Un par tâche, tous `INDISPONIBLE` |
| Repli sur un autre moteur | Aucun appel au témoin Ollama |

Sur toute la recette, aucune connexion d'ARGOS hors boucle locale n'est observée (échantillonnage) et le jeton de la passerelle n'apparaît dans aucun journal des processus lancés par la recette. Les journaux de PostgreSQL et de Keycloak ne sont pas examinés.

## Points prouvés par les tests d'ARGOS

Non rejoués ici ; ils sont portés par la [PR 330 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/330), fusionnée avec une CI au vert.

| Point | Ce que les tests établissent |
| --- | --- |
| Durée de lecture | La lecture complète de la réponse est bornée par un délai (`LectureBorneeTest`, `FournisseurHeimdallTest`) |
| Lien ajouté par un avis hostile | La validation de sortie rejette un lien absent des entrées (`ValidationSortieAvisHostilesTest`) |
| Phrase injectée | Une phrase anglaise recopiée dans un résumé français traverse la validation : limite constatée |

Ces tests portent sur des sorties écrites à la main, pas sur les sorties de la passerelle.

## Non prouvé

- L'installation d'ARGOS du porteur avec la passerelle.
- Un ARGOS en conteneur face à la passerelle.
- La qualité des résumés produits : la recette vérifie leur présence, pas leur contenu.
- La répétabilité : une seule exécution complète.
