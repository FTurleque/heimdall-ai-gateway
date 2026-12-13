# 1. Introduction et objectifs

## Besoin

Plusieurs applications personnelles appellent un moteur IA local. HEIMDALL doit leur permettre de partager ce moteur, gouverner leurs accès et contrôler où transitent les données. Le projet peut s'arrêter si Ollama seul suffit.

Le premier usage est le résumé d'un article pour ARGOS. Une panne du résumé ne doit pas interrompre la collecte.

## Parties prenantes

| Rôle | Attente |
| --- | --- |
| Développeur | Un seul moteur utilisable sur le PC, sans NAS |
| Responsable d'une application | Maîtrise de ses données, de ses quotas et de son mode dégradé |
| Exploitant | Expliquer un refus sans lire les contenus |
| Propriétaire du projet | Accepter les décisions, arrêter le projet si le gain n'est pas démontré |

Une même personne tient aujourd'hui ces rôles. La distinction sert à attribuer les décisions.

## Objectifs qualité, par priorité

1. **Confidentialité** : aucun contenu hors du poste sans autorisation positive.
2. **Continuité métier** : l'application poursuit son travail sans résultat IA.
3. **Maîtrise de la charge** : attente et concurrence bornées.
4. **Simplicité d'exploitation** : peu de services permanents, retour rapide au fournisseur direct.

Les scénarios mesurables sont au [chapitre 10](10-exigences-de-qualite.md).
