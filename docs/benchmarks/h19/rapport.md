# Étude de délégation locale (H-19)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-17  
> **But** : Dire, sur des mesures, si déléguer la lecture de fichiers depuis Claude Code à un modèle Ollama local réduit la consommation Claude au-delà des moyens propres de Claude Code, et ce que ce partage du moteur coûte aux résumés ARGOS.

Changement archivé : `openspec/changes/archive/2026-12-17-etude-delegation-locale` ; spécification : `openspec/specs/delegation-evaluation/spec.md` (DEL-01 à DEL-06). Manifeste gelé avant la mesure : [manifeste.json](manifeste.json). Tableaux générés : [synthese.md](synthese.md). Relevés : [resultats.json](resultats.json), [charge-mixte.json](charge-mixte.json). Aucun texte de mission, de réponse ni de jeton n'est publié.

**Résultat** : selon les seuils fixés par le propriétaire le 16 décembre 2026, la conclusion est l'**arrêt**. Le chemin C réduit les jetons Claude de 26,4 % par rapport au meilleur des chemins A et B, sous le seuil de 30 %. Les deux autres critères sont tenus : aucune invention critique sur C et aucun échec de résumé ARGOS en plus. Le propriétaire a retenu l'arrêt le 17 décembre 2026 : aucune délégation n'est construite.

## Conditions

| Élément | Valeur |
| --- | --- |
| Missions | Quatre missions synthétiques générées d'une graine fixe : décrire un module Java (11 fichiers), trier une sortie de build Maven (976 lignes), résumer un rapport d'analyse statique (260 constats), préparer une revue de différences (776 lignes). Empreinte `51ae60eb…` |
| Chemins | A : Claude seul. B : sous-agent de lecture sur Haiku. C : outil `deleguer` de l'adaptateur de mesure, qui lit les fichiers et interroge `granite4:7b-a1b-h` sur un Ollama dédié, cloud désactivé. Outils de lecture seule sur les trois chemins |
| Sessions | `claude -p` headless, Claude Code 2.1.337, modèle par défaut du poste (`claude-sonnet-5-5` sur les 36 sessions), sans réglages, hooks, plugins ni serveurs MCP du poste. 3 essais par mission et par chemin, entrelacés |
| Métrique | Jetons Claude : somme, sur tous les modèles de la session, des jetons d'entrée, de sortie, d'écriture et de lecture du cache. Coût restitué par Claude Code publié à côté |
| Moteur local | Ollama 0.40.22, `127.0.0.1:11520`, une inférence à la fois, contexte 16 384 jetons |
| Autorisation | Sessions payantes autorisées par le propriétaire le 17 décembre 2026. Coût total des 36 sessions : 2,09 USD |

## Consommation Claude

Médianes des trois essais, sommées sur les quatre missions.

| Chemin | Jetons Claude | Coût (USD) | Faits trouvés | Inventions détectées |
| --- | ---: | ---: | --- | ---: |
| A — Claude seul | 242 739 | 0,40 | tous, sur les 36 sessions | 0 |
| B — sous-agent Haiku | 347 873 | 0,13 | tous | 2, fausses alertes après examen |
| C — délégation à Ollama | 178 642 | 0,17 | tous | 0 |

- **Selon la métrique retenue, C est le plus sobre**. Il ne gagne nettement que sur les fichiers volumineux, le build Maven et le rapport d'analyse, que Claude ne lit pas lui-même sur ce chemin. Sur le module Java et la revue, il consomme plus de jetons que A : Claude revérifie ce que la synthèse locale décrit mal.
- **En coût, B est le moins cher**. B compte plus de jetons que A, car le sous-agent lit tout, mais ces jetons sont facturés au tarif de Haiku. B coûte 0,13 USD contre 0,17 pour C et 0,40 pour A, sans modèle local ni code serveur. C'est le cas prévu par la décision D1 du design : le gain recherché est atteint sans rien construire.
- **La variance est forte** : la même mission sur le même chemin a coûté de 30 789 à 102 426 jetons sur A, selon que Claude cherche avec `Grep` ou lit tout le journal. Trois essais donnent une médiane, pas un intervalle.

## Qualité

Les trois chemins donnent tous les faits attendus sur les 36 sessions. Le comptage est automatique : des expressions régulières comparées à une réponse de référence.

Le détecteur d'inventions compte toute classe ou tout fichier cité qui n'existe dans aucune entrée. Il signale deux cas sur B, examinés à la main : ce sont deux fausses alertes. Une réponse cite `pom.xml` pour dire qu'il est absent ; l'autre écrit le nom du rapport avec une majuscule en début de phrase. Il ne signale rien sur C.

La relecture humaine des réponses de C (DEL-03) reste **indéterminée** : les réponses sont conservées dans `benchmarks/work/delegation/brut/`, non publiées.

Sur C, Claude demande 3 à 10 tours, contre 1 à 3 pour B. **Hypothèse à valider** : la synthèse locale omet des faits que Claude retrouve en vérifiant lui-même, et une partie du gain de C se reperd dans cette vérification. Preuve nécessaire : un relevé des faits présents dans les synthèses de l'adaptateur, que la campagne ne conserve pas.

## Partage du moteur avec ARGOS (DEL-06)

| Charge | Résumés réussis | p50 | p95 | Max |
| --- | --- | ---: | ---: | ---: |
| Résumés seuls | 20 / 20 | 1,1 s | 1,8 s | 1,8 s |
| Avec délégations en continu | 20 / 20 | 2,5 s | 7,6 s | 9,1 s |

Le flux envoie un résumé toutes les 6 secondes à la passerelle, construite depuis une branche dont `prototypes/` est identique à `main` (`ea58650`), avec ses réglages par défaut (attente 10 s, total 30 s). L'empreinte du jar n'est pas publiée. Pendant la seconde phase, 13 délégations s'exécutent sans erreur, avec une durée médiane de 9,5 s.

Aucun résumé n'échoue, mais la latence au p95 est multipliée par quatre. La file d'admission de la passerelle ne voit pas les délégations, qui appellent le moteur en direct. **Hypothèse à valider** : avec des délégations plus longues ou concurrentes, l'attente dépasserait les bornes de la passerelle. Preuve nécessaire : une charge mixte avec plusieurs délégations simultanées.

## Limites

- Quatre missions synthétiques et courtes, un seul poste équipé d'une RTX 3060 de 12 Gio, un seul modèle Claude.
- Le chemin B mesure le seul sous-agent Haiku. Les hooks de filtrage prévus par le design ne s'y appliquent pas : les missions n'autorisent aucune commande dont la sortie serait à filtrer. B pourrait donc faire mieux ; la conclusion n'en dépend pas, car A est le meilleur des deux en jetons.
- Le détecteur d'inventions ne voit que les classes et les fichiers cités ; un défaut inventé sur une classe existante lui échappe. La colonne « Inventions détectées » de la synthèse générée compte ses signalements bruts.
- La métrique compte la lecture du cache comme les autres jetons ; le coût en tient compte, la métrique non. Les deux vues mènent à la même conclusion : C n'atteint pas le seuil en jetons et coûte plus que B.
- Pour B, la durée restituée par Claude Code ne couvre pas toujours le travail du sous-agent : la durée d'API est plus longue. Les durées ne servent à aucun critère.
- `granite4:7b-a1b-h` est le seul modèle qualifié du poste. Un modèle de code plus capable pourrait réduire les vérifications de Claude ; il n'a pas été mesuré.

## Rejouer

```powershell
node benchmarks/delegation.mjs mesurer
node benchmarks/delegation.mjs charge-mixte
node benchmarks/delegation.mjs rapport
```

Après `mvn -f prototypes/quarkus-gateway/pom.xml package`. `mesurer` reprend aux sessions manquantes de `benchmarks/work/delegation/`. Pour une nouvelle campagne, déplacer ce dossier et `manifeste.json`, puis relancer `manifeste`. Les sessions sont payantes : elles demandent l'accord du propriétaire.
