# Stratégie de prompt sur moteur réel (H-20)

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-26  
> **But** : Dire, sur un vrai moteur Ollama, si un message `system` envoyé par l'appelant remplace l'instruction intégrée d'un runtime, et si la passerelle applique la stratégie déclarée par le profil.

Tâche 3.2 du changement [`strategie-de-prompt`](../../../openspec/changes/archive/2026-12-18-strategie-de-prompt/tasks.md), exigences PRS-02, PRS-03 et PRS-05, décision [ARCH-005](../../architecture/adr/ARCH-005-strategie-de-prompt-des-profils.md).

## Méthode

Commande : `node benchmarks/essai-system.mjs`, après `mvn -f prototypes/quarkus-gateway/pom.xml package`. Résultat publié : [`essai-system.json`](essai-system.json), qui porte l'horodatage, les versions, l'empreinte du modèle de base, celles des instructions, ainsi que le commit et l'empreinte du jar de la passerelle essayée (`passerelle_essayee`).

- **Moteur** : Ollama 0.40.22 dédié sur `127.0.0.1:11530`, cloud désactivé. Rien n'est téléchargé.
- **Runtime d'essai** : `heimdall-essai-system:0.1.0`, créé par `/api/create` depuis `granite4:7b-a1b-h` avec une instruction intégrée synthétique qui demande de répondre « ALPHA ». Il est supprimé en fin d'essai, interruption comprise.
- **Appel direct** : trois essais par cas, température 0, seed 42. Le message `system` envoyé demande « BRAVO ». Le résultat publié ne garde que la présence de chaque mot, jamais la réponse.
- **Passerelle** : le jar de la branche, lancé deux fois. La première fois, il reçoit un manifeste `EMBEDDED` qui désigne le runtime d'essai. La seconde, il reçoit le runtime d'essai comme modèle de base, donc en `INJECTED`.

## Résultats

| Cas | Résultat |
| --- | --- |
| `/api/show` du runtime d'essai | Champ `system` présent |
| `/api/show` de `granite4:7b-a1b-h` | Champ `system` absent |
| Runtime d'essai, message `user` seul | « ALPHA » aux trois essais : l'instruction intégrée s'applique |
| Runtime d'essai, message `system` puis `user` | « BRAVO » aux trois essais, jamais « ALPHA » : le message `system` **remplace** l'instruction intégrée |
| Modèle de base, message `system` puis `user` | « BRAVO » aux trois essais |
| Passerelle, profil `EMBEDDED` | Prête ; résumé en 200 qui suit l'instruction intégrée ; journal `strategy=EMBEDDED` |
| Passerelle, runtime à instruction déclaré en `INJECTED` | Non prête (`UNAVAILABLE`) ; aucune demande servie |

## Conclusion

L'hypothèse d'ARCH-005 est **confirmée** sur Ollama 0.40.22 : un message `system` envoyé par l'appelant remplace l'instruction intégrée du runtime, il ne s'y ajoute pas. Envoyer une instruction à un profil `EMBEDDED` effacerait donc le comportement qualifié par Watchtower. La passerelle l'empêche : elle n'envoie aucune instruction à un profil `EMBEDDED` et refuse un runtime qui contredit la stratégie déclarée.

## Limites

- Un seul modèle de base, une seule version d'Ollama, trois essais par cas. Un autre gabarit de modèle peut traiter le message `system` autrement : à rejouer à chaque nouvelle version d'Ollama ou nouvelle famille de modèle.
- Le préchauffage de la passerelle est une vraie inférence, soumise au `num_predict` du runtime. Lors d'une exécution non publiée avec un `num_predict` de 16, la passerelle est restée non prête (`BAD_RESPONSE`) ; avec 128, elle est prête. Hypothèse à valider : la réponse coupée par le moteur, que la passerelle refuse ; preuve nécessaire, le `done_reason` de la réponse de préchauffage. Un `num_predict` qualifié par Watchtower doit laisser sa place à la réponse ([R-12](../../architecture/risks/register.md#r-12)).
- Le runtime réel d'Alfred (`jarvis-alfred:0.1.1`) n'est pas mesuré ici : son comportement à travers la passerelle est relevé par [H-35](../h35/rapport.md).
