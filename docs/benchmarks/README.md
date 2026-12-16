# Banc de mesure M0

Le banc compare Ollama direct, LiteLLM Proxy, Portkey Gateway et un prototype Quarkus, sur un corpus synthétique et un même moteur. Tout reste en boucle locale, sans service payant.

| Résultat | Fichier |
| --- | --- |
| Conclusions | [Rapport M0](m0/rapport-m0.md) |
| Tableaux générés | [Synthèse](m0/synthese.md), `m0/synthese.json` |
| Lignes brutes | `m0/mesures.csv`, au format de [la grille](../etude/mesures.csv) |
| Contrôles éliminatoires | `m0/controls.json` |
| Poste, versions et empreintes | `m0/manifest.json` |
| Licences | [Relevé](m0/licences.md) |

## Reproduire

Prérequis : Node.js 22+, Java 21, Maven 3.9+, uv, npm, Ollama et le modèle `granite4:7b-a1b-h` déjà présent. `preparer` télécharge environ 550 Mo dans `.cache/` et `node_modules/` ; les autres commandes n'utilisent pas le réseau.

| Étape | PowerShell | Linux | Durée relevée |
| --- | --- | --- | --- |
| Installer les candidats | `./benchmarks/run.ps1 preparer` | `benchmarks/run.sh preparer` | selon le réseau |
| Décrire le poste et geler | `./benchmarks/run.ps1 manifeste` | `benchmarks/run.sh manifeste` | 15 s |
| Contrôles éliminatoires | `./benchmarks/run.ps1 controles` | `benchmarks/run.sh controles` | 4 min |
| Essai court | `./benchmarks/run.ps1 essai` | `benchmarks/run.sh essai` | 8 min |
| Campagne simulée | `./benchmarks/run.ps1 simule` | `benchmarks/run.sh simule` | voir le rapport |
| Campagne réelle | `./benchmarks/run.ps1 reel` | `benchmarks/run.sh reel` | voir le rapport |
| Exporter | `./benchmarks/run.ps1 exporter` | `benchmarks/run.sh exporter` | 1 s |

**Arrêter** : Ctrl+C, ou créer `benchmarks/work/ARRET`. Relancer la même commande reprend aux séries manquantes. Le banc s'arrête seul sous 2 Gio de mémoire libre.

Le banc M0 règle le gabarit du message de la passerelle sur `{text}` et son contexte sur la valeur du manifeste : tous les chemins envoient le même message au moteur.

**Recommencer** : déplacer `benchmarks/work/m0`. Un corpus, un prompt, un modèle ou un paramètre modifié bloque la reprise.

Le banc démarre son propre Ollama sur `127.0.0.1:11500`, cloud désactivé. Il lit le dossier désigné par `OLLAMA_MODELS`, sinon celui par défaut : l'application Ollama du poste peut en utiliser un autre. Il refuse un port déjà occupé et n'arrête que ses processus.

## Lire les mesures

- `total_ms` est mesuré par le client. Un percentile porte sur les seuls succès, au rang supérieur de p × N.
- `attente_ms` et `fournisseur_ms` restent vides quand le candidat ne les restitue pas.
- `rss_additionnelle_mio` somme les mémoires résidentes de l'arbre de processus ; les pages partagées y comptent plusieurs fois. Le témoin vaut zéro : il n'ajoute aucun processus.
- `vram_mio` est globale et inclut les applications du poste.
- `sorties_externes` compte les connexions hors boucle locale vues par échantillonnage, toutes les cinq secondes environ. Zéro n'exclut pas une connexion plus brève.
- `faits_corrects` vient d'expressions régulières. `invention_critique` reste vide dans le CSV : le jugement humain est dans la [relecture](m0/relecture.md).
- Un démarrage « à froid » décharge le modèle du GPU ; le fichier des poids reste dans le cache disque de Windows.

## Mesurer la passerelle (M1)

`node benchmarks/m1.mjs`, après `mvn -f prototypes/quarkus-gateway/pom.xml package`, rejoue pannes, résumés, charge et disponibilité sur un moteur dédié. Résultats : [mesures M1](m1/mesures-passerelle.md).

## Qualifier un profil (H-10)

```powershell
node benchmarks/h10.mjs windows
node benchmarks/h10.mjs compose
```

Après `mvn -f prototypes/quarkus-gateway/pom.xml package`. Le profil `windows` démarre un Ollama dédié sur `127.0.0.1:11500` (variables du profil, cloud désactivé) et des passerelles locales. Le profil `compose` construit l'image, copie le modèle de l'hôte vers un volume (rien n'est téléchargé), démarre la pile de [`compose.yaml`](../../prototypes/quarkus-gateway/deploiement/compose.yaml) avec ses profils `simulateur` et `negatif`, puis l'arrête. Chaque exécution rejoue T01 à T06 et T10, des avis hostiles synthétiques, la réponse aux envois volumineux et les sondes d'adresse d'écoute depuis un conteneur. Rapports : [synthèse](m1/qualification.md), [Windows](m1/qualification-windows.md), [Compose](m1/qualification-compose.md) ; `qualification-<profil>.json` ne contient que des statuts, des compteurs et des durées. La [recette avec ARGOS](m1/recette-argos.md) (`benchmarks/recette-argos.mjs`) joue les trois résumés d'une ARGOS d'essai puis sa collecte passerelle arrêtée. La variable `H10_AFFICHER=1` écrit dans la console seule les résumés des avis hostiles suivis, sans les conserver.

## Tester le banc

```powershell
node --test "benchmarks/tests/*.test.mjs"
```
