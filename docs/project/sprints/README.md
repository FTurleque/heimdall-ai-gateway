# Sprints des campagnes FURY

Une campagne regroupe des changements OpenSpec en sprints. Un sprint donne une seule pull request.

| Fichier | Ce qu'il prouve |
| --- | --- |
| `campaigns/<campagne>.json` | Le plan et les décisions du propriétaire. `"approved": true` vaut son accord ([gouvernance](../../../.claude/rules/gouvernance.md#livraison)) |
| `<sprint>/SUIVI.md` | L'état local au moment du push : changements intégrés et tâches cochées. Il ne prouve ni la CI ni la fusion |

FURY écrit un suivi avant l'ouverture de la pull request. « CI et fusion non vérifiées » s'y lit donc aussi pour un sprint fusionné. L'état livré se lit dans la pull request du sprint et dans le [backlog](../../etude/backlog.md#suivi-openspec).

Un suivi dont l'état porte le lien d'une pull request a été clos après la fusion.
