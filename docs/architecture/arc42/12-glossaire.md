# 12. Glossaire

> **Version** : 1.1.1  
> **LastUpdate** : 2026-12-29  
> **But** : Fixer le vocabulaire employé dans la documentation d'architecture.

## Termes métier

| Terme | Définition | Ne pas confondre avec |
| --- | --- | --- |
| Client | Application authentifiée par HEIMDALL | L'utilisateur final |
| Espace | Regroupement d'utilisateurs dans ARGOS, porteur de quotas | Un espace vectoriel |
| Mode dégradé | Poursuite du métier sans résultat IA | Une panne du client |
| Consigne parasite | Instruction glissée dans un texte à résumer | Le prompt du système |

## Termes techniques

| Terme | Définition | Où il apparaît |
| --- | --- | --- |
| Admission | Décision d'exécuter, d'attendre ou de refuser une demande | §5, §6, §8.12 |
| Permis | Droit d'occuper une place de traitement | §5.3, §6 |
| Passerelle | Processus unique de HEIMDALL | §5, §7 |
| Route | Association approuvée entre client, tâche, fournisseur et modèle | §8.2 |
| Vecteur (embedding) | Représentation numérique d'une entrée | §3, §8.3 |
| Signature d'index | Modèle, dimension, normalisation, préparation, version de référence du moteur, découpage, préfixe de tâche et distance d'un index | DATA-001 (proposé) |
| Vecteur témoin | Vecteur d'un texte synthétique, recalculé pour qualifier une version du moteur | DATA-001 (proposé) |
| Digest | Empreinte identifiant un artefact précis | DATA-001 (proposé) |
| À froid, à chaud | Modèle non chargé, ou chargé et préchauffé | §10 |
| Candidat, témoin | Solution comparée en M0 ; Ollama direct sert de référence | §4.5 |

## Sigles

| Sigle | Signification dans ce projet |
| --- | --- |
| M0 à M3 | Jalons de la [feuille de route](../../ROADMAP.md) |
| H-xx | Tâche du [backlog](../../etude/backlog.md) |
| T01 à T10 | Essai de la [recette](../../etude/validation.md) |
| EVAL-xx | Exigence du banc de mesure |
| QS-xx, R-xx, D-xx | Scénario qualité, risque, dette |
| C-xx | Contrainte du chapitre 2 |
| p50, p95 | Durée au rang supérieur de 50 % et 95 % des succès triés |
