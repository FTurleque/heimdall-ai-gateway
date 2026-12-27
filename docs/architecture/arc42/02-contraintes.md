# 2. Contraintes

> **Version** : 1.2.1  
> **LastUpdate** : 2026-12-27  
> **But** : Recenser ce qui limite les choix d'architecture et distinguer l'imposé du préféré.

**Imposée** : non négociable sans arbitrage du propriétaire. **Préférence** : révisable par un ADR.

## 2.1 Contraintes métier

| # | Contrainte | Nature | Imposée par | Conséquence architecturale |
| --- | --- | --- | --- | --- |
| C-01 | Une panne du résumé n'interrompt pas la collecte | Imposée | ARGOS | Erreurs stables, aucune répétition automatique |
| C-02 | Les quotas par espace restent dans ARGOS | Préférence | [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md) | HEIMDALL ne connaît que l'application |

## 2.2 Contraintes techniques

| # | Contrainte | Nature | Imposée par | Conséquence architecturale |
| --- | --- | --- | --- | --- |
| C-03 | Fonctionner sur un PC Windows de 24 Go partagé avec IntelliJ, Docker Desktop et WSL | Imposée | Propriétaire | Un seul processus, mémoire additionnelle mesurée |
| C-04 | Fonctionner sans NAS ni service distant | Imposée | Propriétaire | Moteur local, aucun repli distant |
| C-05 | Ollama n'authentifie pas ses clients | Imposée | [Ollama](https://docs.ollama.com/api/authentication) | L'identité se contrôle avant le moteur |
| C-06 | Java 21 et Maven pour un développement spécifique | Préférence | Propriétaire | Prototype Quarkus |
| C-07 | Une instance de passerelle et un moteur | Préférence | Étude | Ni haute disponibilité, ni quota distribué |

## 2.3 Contraintes réglementaires

| # | Contrainte | Nature | Imposée par | Conséquence architecturale |
| --- | --- | --- | --- | --- |
| C-08 | Respecter les licences du moteur, des poids et des dépendances | Imposée | Éditeurs | Relevé des licences avant toute redistribution : [candidats et poids](../../benchmarks/m0/licences.md), [composants d'une version](../../benchmarks/h42/licences.md) |
| C-09 | Données personnelles contenues dans les articles | `Non déterminé` | À qualifier avec ARGOS | Aucun corps conservé ni journalisé, par précaution |

## 2.4 Contraintes organisationnelles

| # | Contrainte | Nature | Imposée par | Conséquence architecturale |
| --- | --- | --- | --- | --- |
| C-10 | Aucun service payant, contenu métier ou exposition publique en M0 | Imposée | Propriétaire | Corpus synthétique, boucle locale |
| C-11 | Les dépôts clients évoluent par des PR séparées | Imposée | Propriétaire | Contrat versionné |
| C-12 | Documentation et commits en français, code en anglais | Préférence | Propriétaire | [Contribuer](../../../CONTRIBUTING.md) |

### Traçabilité

| Élément | Preuve | Hypothèse | Question ouverte | Risque |
| --- | --- | --- | --- | --- |
| C-03 | [Manifeste](../../benchmarks/m0/manifest.json) : mesures sur 48 Go | Hypothèse à valider : la mémoire mesurée tient aussi sur 24 Go. Preuve nécessaire : essai sur un poste de 24 Go (non fait en H-10) | — | [R-02](../risks/register.md#r-02) |
| Licence de HEIMDALL | [`LICENSE`](../../../LICENSE) : tous droits réservés | — | — | — |
