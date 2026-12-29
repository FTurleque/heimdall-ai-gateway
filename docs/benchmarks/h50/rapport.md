# Lectures avant une inférence et mutation (H-50)

> **Version** : 1.1.1  
> **LastUpdate** : 2026-12-29  
> **But** : Publier le nombre et le coût des lectures du moteur qui entourent une inférence, par opération, avec et sans profil, et consigner la mutation du code livré.

Changement `structurer-adaptateur`, constat AUD-PER-11. Vue : [lectures avant une inférence](../../architecture/diagrams/local-generation.md#séquence--lectures-avant-une-inférence).

**Conclusion** : une génération lit le moteur trois fois avant son inférence, cinq avec un profil. Sur le poste, ces lectures prennent 57 ms en médiane sans profil, 196 ms avec un profil. `/api/tags`, qui donne le condensé des modèles, en fait l'essentiel : 110 à 148 ms selon la série. Un lot de vecteurs lit quatre fois avant son calcul et trois fois après, plus longtemps que le calcul d'un texte court. Ces durées viennent d'une [version antérieure du même changement](#méthode) ; celles de la version livrée par H-50 sont indéterminées. Aucune lecture n'est retirée : le propriétaire décide d'une suite.

## Méthode

```powershell
prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml verify -Pmutation "-DoutputFormats=HTML,XML"   # JDK 21
node benchmarks/h50.mjs
node benchmarks/h50.mjs reel
```

- **Relais** : un relais sur la boucle locale, entre la passerelle et le moteur, garde le chemin et la durée de chaque appel. La durée couvre l'appel du relais au moteur ; le trajet de la passerelle au relais n'y est pas. Le nombre et l'ordre des lectures sont comparés à une suite attendue par opération.
- **Séries** : une passerelle sans profil, puis une avec un profil, sur les mêmes modèles et les mêmes bornes en jetons. Demandes une par une, texte synthétique d'une phrase, modèle déjà en mémoire, première demande écartée. 40 demandes par série sur Ollama, 5 sur moteur simulé.
- **Profils** : manifestes synthétiques, `INJECTED` pour le texte, avec condensé et version minimale du moteur. Ils ne qualifient aucun modèle.
- **Moteur** : Ollama lancé par le banc sur `127.0.0.1:11500`, cloud désactivé, poids déjà présents, aucun téléchargement. Dossier de modèles par défaut d'Ollama, neuf modèles : `OLLAMA_MODELS` est retirée pour cette commande, car le dossier qu'elle désigne sur ce poste n'a pas le modèle de vecteurs.

| Élément | Valeur |
| --- | --- |
| Relevés | [`lectures-simule.json`](lectures-simule.json), [`lectures-reel.json`](lectures-reel.json), 29 décembre 2026 : 13 h 43 UTC pour Ollama, 15 h 18 UTC sur moteur simulé |
| Empreinte de la passerelle | Moteur simulé : `a48297fd62f4`, celle de la version livrée par H-50. Ollama : `b200c42a47cb`, une version antérieure du même changement |
| Ollama | 0.40.26 |
| Texte | `granite4:7b-a1b-h`, condensé `566b725534ea` |
| Vecteurs | `nomic-embed-text:latest`, condensé `0a109f422b47` |
| Poste | Windows, 16 processeurs logiques, NVIDIA GeForce RTX 3060 de 12 Go, Node.js 24.18.0, JDK 21.0.13.1 |

**Version mesurée sur Ollama.** Les durées portent sur la passerelle `b200c42a47cb`. La version livrée par H-50 en diffère par le contrôle d'un gabarit au démarrage et par la classe qui porte la borne commune de sortie : ni les lectures, ni leur ordre, ni les corps envoyés ne changent. Ses durées sur Ollama sont **indéterminées**. Un essai du même jour, à 15 h 18 UTC, a fait les mêmes lectures sans écart, mais des compilations d'autres projets occupaient le processeur, relevé à 100 % juste après : ses durées ne sont pas retenues (449 ms en médiane avant une génération avec un profil, contre 196 ms). Le poste n'est pas redevenu calme dans la demi-heure suivante, sa charge médiane étant de 87 %. Le relevé écarté n'est pas conservé. La charge du poste pendant le relevé publié, à 13 h 43 UTC, est **indéterminée** : elle n'a pas été notée.

## Nombre de lectures

Vérifié sur moteur simulé et constaté sur Ollama : chaque demande d'une série fait la même suite.

| Opération | Sans profil | Avec un profil | Après l'inférence |
| --- | --- | --- | --- |
| Résumé | 2 : `status`, `ps` | 4 : `status`, `tags`, `version`, `ps` | 0 |
| Génération, entière ou en flux | 3 : `status`, `show`, `ps` | 5 : `status`, `tags`, `version`, `show`, `ps` | 0 |
| Vecteurs | 4 : `status`, `tags`, `version`, `ps` | 4, les mêmes | 3 : `status`, `tags`, `version` |

`version` n'est lue pour un texte que si le manifeste déclare une version minimale. Les vecteurs la lisent toujours : elle entre dans leur signature.

## Durées sur Ollama

Millisecondes, médiane puis 95e centile, 40 demandes par ligne. « Demande » est la durée vue par le client.

| Opération | Profil | Lectures avant | Inférence | Lectures après | Demande |
| --- | --- | ---: | ---: | ---: | ---: |
| Résumé | Non | 25 ; 39 | 278 ; 342 | — | 332 ; 402 |
| Résumé | Oui | 178 ; 252 | 245 ; 271 | — | 455 ; 544 |
| Génération | Non | 57 ; 85 | 295 ; 334 | — | 376 ; 448 |
| Génération | Oui | 196 ; 257 | 288 ; 309 | — | 513 ; 581 |
| Flux | Non | 56 ; 81 | 277 ; 299 | — | 348 ; 384 |
| Flux | Oui | 195 ; 244 | 271 ; 308 | — | 485 ; 559 |
| Vecteurs | Non | 184 ; 356 | 49 ; 128 | 168 ; 241 | 437 ; 731 |
| Vecteurs | Oui | 152 ; 168 | 28 ; 82 | 125 ; 140 | 328 ; 403 |

| Lecture | Protège | Médiane, selon la série | 95e centile, selon la série |
| --- | --- | ---: | ---: |
| `/api/status` | Cloud désactivé (LOC-02) | 7 à 15 | 15 à 33 |
| `/api/tags` | Condensé du runtime (PID-02), signature des vecteurs | 110 à 148 | 126 à 310 |
| `/api/version` | Version minimale (PID-03), signature des vecteurs | 8 à 12 | 15 à 17 |
| `/api/show` | Propriétaire de l'instruction (PRS-03) | 26 à 28 | 33 à 59 |
| `/api/ps` | Modèle en mémoire avant l'inférence (ARCH-015) | 11 à 15 | 15 à 24 |

## Lecture

- Les deux séries de vecteurs font les mêmes lectures. L'écart entre elles, 32 ms en médiane avant le calcul, mesure la variation du poste, pas l'effet d'un profil. Les séries se suivent sans alterner : un écart de cet ordre ne se lit pas.
- L'écart d'un profil sur un texte, 138 à 153 ms en médiane, vient de `/api/tags` et de `/api/version`.
- La place active est tenue pendant les lectures : leur durée s'ajoute à l'attente des demandes suivantes.
- L'inférence mesurée est courte. Pour une sortie plus longue, la part des lectures baisse ; leur durée n'en dépend pas.

## Mutation du code livré

Relevé du 29 décembre 2026, PIT 1.31.1 sur quatre fils, après le relevé sur Ollama et avant celui sur moteur simulé : 1 027 tests, 1 097 mutants détruits sur 1 140, soit 96 %, dont 74 par expiration. Seuil de 90 % tenu. Commande complète : 23 min 2 s.

| Paquet | Mutants détruits |
| --- | ---: |
| `domain` | 415 sur 425 (98 %) |
| `application` | 145 sur 165 (88 %) |
| `watchtower` | 60 sur 60 |
| `rest` | 239 sur 248 (96 %) |
| `ollama` | 238 sur 242 (98 %) |

- Classes nouvelles : `RuntimeRule`, `OutputCheck`, `ChatBody`, `ClientSettings`, `UsageSettings` et `ProfileSettings` n'ont aucun survivant. Aucune n'est exclue.
- Refus d'un gabarit : chaque mutant qui le retire est détruit. Le seul survivant de `SummaryPrompt`, ligne 27, change `position < 0` en `position <= 0` : équivalent, car un gabarit qui commence par `{text}` n'a pas de balise ouvrante et reste refusé.
- `EngineHttp` ligne 84 : ce mutant tombe ici par expiration et survivait à une autre exécution du même jour. Son issue dépend de la charge du poste, pas de H-50, qui ne modifie pas cette classe.

## Indéterminé

- Coût des lectures sous Compose, sous Linux et sur un dossier d'un autre nombre de modèles. L'effet du nombre de modèles sur `/api/tags` n'est pas mesuré.
- Coût pendant qu'une autre application charge un modèle.
- Trajet de la passerelle au relais, donc coût exact vu par la passerelle. Une lecture sans calcul, comme `/api/version`, prend déjà 8 à 12 ms en médiane : la part du relais et de l'horloge n'y est pas séparée.
- Runtime publié par Watchtower : les manifestes de l'essai sont synthétiques.
