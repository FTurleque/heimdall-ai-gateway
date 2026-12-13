# 2. Contraintes

## Matériel

| Contrainte | Valeur | Source |
| --- | --- | --- |
| Profil minimal visé | PC Windows de 24 Go, partagé avec IntelliJ, Docker Desktop et WSL | cahier des charges |
| Poste de mesure M0 | 48 Go de RAM, GPU NVIDIA de 12 Go | [manifeste](../../benchmarks/m0/manifest.json) |
| NAS | Synology DS1522+, facultatif, non mesuré | cahier des charges |

Le poste de mesure est plus généreux que le profil minimal. Les résultats M0 ne prouvent donc pas la tenue sur 24 Go ; la mémoire additionnelle de chaque candidat est publiée pour permettre l'extrapolation.

## Technique

- Le PC fonctionne seul, sans NAS ni service distant.
- Une instance de passerelle et un moteur suffisent. Aucune haute disponibilité, aucun quota distribué.
- Java 21 et Maven pour un éventuel développement spécifique.
- Windows est la cible de référence ; les commandes ont un équivalent Linux pour la CI.

## Organisation

- Documentation et commits en français ; identifiants, commentaires de code et Javadoc en anglais.
- Les dépôts clients évoluent par des PR séparées.
- Aucun service payant, aucun contenu métier et aucune exposition publique en M0.
- La licence de HEIMDALL reste à décider.
