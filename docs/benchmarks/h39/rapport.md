# Bornes d'un usage de raisonnement (H-39)

> **Version** : 1.3.0  
> **LastUpdate** : 2026-12-28  
> **But** : Vérifier qu'une échéance et une longueur réglées pour un usage servent des sorties que les bornes communes refusent, et ce que cela coûte aux autres applications.

Changement [`bornes-par-usage`](../../../openspec/changes/archive/2026-12-25-bornes-par-usage/proposal.md), décision [ARCH-010](../../architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md). Réglage : [exploitation](../../etude/exploitation.md#bornes-dun-usage). Données : [`bornes-simule.json`](bornes-simule.json) et [`bornes-reel.json`](bornes-reel.json) (codes, durées et longueurs seulement).

**Conclusion**

- **Bornes communes** (30 s, 4 000 points de code) : Brainiac sert 2 demandes sur 12 ; les 10 autres finissent en `TIMEOUT`.
- **Bornes réglées pour l'usage** (240 s, 8 000 points de code) : 10 servies sur 12, aucun `TIMEOUT`. Les 2 `BAD_RESPONSE` viennent de la borne de jetons du profil, pas de la longueur.
- **Ce que les bornes expliquent** : six des huit demandes servies en plus, celles de R03, R04 et R06. Leurs sorties, de 4 862 à 6 460 points de code, dépassent la longueur commune : ces bornes les refusent à tout débit. Pour les deux demandes de R02, la cause est **indéterminée** : le moteur rend ses sorties [plus lentement](#débit-des-deux-séries) pendant la série des bornes communes.
- **Manifeste publié de Brainiac** : aucune demande servie, quelles que soient ces bornes. La passerelle les refuse par `CONTEXT_LIMIT` avant l'inférence. Les deux séries ci-dessus emploient un manifeste d'essai.
- **Statut** : Brainiac `0.1.0` porte le statut `design`, que la passerelle refuse au démarrage (PID-01, [H-35](../h35/rapport.md)). Ces mesures viennent d'une passerelle sans ce contrôle ; la série réelle demande un profil au statut admis.
- **Choix des bornes** : il revient au propriétaire. Les valeurs de l'essai ne sont pas une recommandation, et les valeurs par défaut de la passerelle restent 30 s et 4 000 points de code.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h39.mjs
node benchmarks/h39.mjs reel <manifeste>
```

- **Passerelle** : jar du prototype, son empreinte est dans les données, la même pour les deux fichiers. Une application, un usage `raisonnement`.
- **Demandes** : les six de [`raisonnement.json`](../../../benchmarks/corpus/raisonnement.json), synthétiques, de trois ampleurs ; chacune en réponse entière puis en flux, une à la fois.
- **Moteur réel** : Ollama 0.40.25 lancé par le banc sur `127.0.0.1:11500`, cloud désactivé, sans élagage. Aucun modèle téléchargé ni modifié.
- **Cause d'un refus** : chaque demande est d'abord posée au moteur seul. Sa longueur et son motif d'arrêt départagent la longueur et la borne de jetons, que la passerelle rend par le même code.
- **Poste** : Windows, Node 24.18.0, GeForce RTX 3060 de 12 Gio, modèle entièrement en mémoire graphique.

**Carte graphique partagée** : une autre application graphique du poste l'occupait, à 57 % au lancement. C'est une observation manuelle (`nvidia-smi`), absente des fichiers de données. Le débit du moteur seul varie de 5,5 à 25,8 jetons par seconde. Les durées montrent ce que les bornes laissent passer ; elles ne qualifient pas la vitesse du modèle.

## Runtime mesuré

| Élément | Valeur |
| --- | --- |
| Modèle | `jarvis-brainiac:0.1.0`, stratégie `EMBEDDED` |
| Condensé lu dans le moteur | `26c771e715cc…` |
| Condensé déclaré par le manifeste de Watchtower | `460cdfccc958…` |

Les deux condensés diffèrent : **ce runtime n'est pas celui que Watchtower a qualifié**. Les longueurs relevées ne valent que pour lui.

## Manifeste publié : aucune demande servie

Les 12 demandes reçoivent 422 `CONTEXT_LIMIT` en moins de 130 ms. La passerelle refuse ce qui *peut* dépasser le contexte et compte un jeton par octet :

| Élément | Jetons comptés |
| --- | --- |
| Instruction du runtime | 8 066 (octets) |
| Sortie réservée (`num_predict`) | 1 536 |
| Gabarit | 64 |
| **Total, sans le texte** | **9 666**, pour un contexte de 8 192 |

Le moteur compte de 1 720 à 1 761 jetons pour l'instruction et la demande : avec la sortie réservée, au plus 3 297 sur 8 192. Le refus vient donc de la borne haute, conforme à GNR-06 et PRS-07, pas d'un vrai dépassement. La passerelle fait compter cette instruction par le moteur (H-43) ([rapport](../h43/rapport.md)).

Pour atteindre le moteur, les mesures emploient un manifeste d'essai : même modèle, même stratégie, même sortie réservée, contexte déclaré de 16 384. Il ne porte ni statut, ni condensé, ni version minimale : la passerelle mesurée ne les lit pas. Le script présent y copie aussi ces trois champs du profil publié, sans lesquels la passerelle ne démarre pas ou ne compare rien ; il n'a produit aucune mesure réelle de ce rapport. Ce nombre ne sert qu'au contrôle de la passerelle, qui n'envoie aucune option à un profil `EMBEDDED` : le moteur garde 8 192 jetons.

## Moteur seul

| Demande | Ampleur | Durée | Points de code | Jetons | Arrêt |
| --- | --- | --- | --- | --- | --- |
| R01 | brève | 39,7 s | 386 | 79 | normal |
| R02 | brève | 29,2 s | 739 | 164 | normal |
| R03 | développée | 76,1 s | 6 143 | 1 432 | normal |
| R04 | développée | 53,0 s | 5 470 | 1 340 | normal |
| R05 | exhaustive | 60,6 s | 6 333 | 1 536 | borne de jetons |
| R06 | exhaustive | 141,2 s | 6 022 | 1 432 | normal |

Les quatre demandes développées ou exhaustives dépassent 4 000 points de code : relever la seule échéance les ferait finir en `BAD_RESPONSE`.

## Les deux séries

La série des bornes réglées suit celle des bornes communes.

| Issue | Bornes communes | Bornes réglées |
| --- | --- | --- |
| `OK` | 2 | 10 |
| `TIMEOUT` | 10 | 0 |
| `BAD_RESPONSE` | 0 | 2 |

| Demande | Communes, entière / flux | Réglées, entière / flux | Points de code servis |
| --- | --- | --- | --- |
| R01 | 28,9 s / 24,5 s | 10,7 s / 7,6 s | 359 / 360 |
| R02 | `TIMEOUT` / `TIMEOUT` | 26,0 s / 17,7 s | 679 / 680 |
| R03 | `TIMEOUT` / `TIMEOUT` | 179,3 s / 49,5 s | 5 615 / 5 196 |
| R04 | `TIMEOUT` / `TIMEOUT` | 40,4 s / 37,5 s | 4 948 / 4 862 |
| R05 | `TIMEOUT` / `TIMEOUT` | `BAD_RESPONSE` / `BAD_RESPONSE` | — |
| R06 | `TIMEOUT` / `TIMEOUT` | 47,7 s / 41,4 s | 6 460 / 5 569 |

- **R02** : elle dépasse 30 s aux bornes communes et tient en 26,0 s et 17,7 s dans la série suivante, sous l'échéance commune. `Hypothèse à valider` : la charge de la carte explique cet écart. Preuve nécessaire : les deux réglages alternés sous le même moteur.
- **R05** : le moteur coupe la sortie à 1 536 jetons (`num_predict` du profil). Ni l'échéance ni la longueur n'y peuvent rien ; il faudrait une demande moins large ou un autre profil.
- **Écart entre deux réponses** : R03 dure 179 s puis 49 s. Une échéance réelle demande des mesures sur la machine cible, dans sa charge habituelle.

### Débit des deux séries

Fragments reçus par seconde après le premier fragment, pour les demandes en flux ; `node benchmarks/h39.mjs debits` les tire de [`bornes-reel.json`](bornes-reel.json). Un fragment vaut environ un jeton : R05, arrêtée à 1 536 jetons, en rend 1 536. Pour un flux arrêté à l'échéance, la durée va jusqu'à l'arrêt.

| Demande | Bornes communes | Bornes réglées |
| --- | --- | --- |
| R01 | 3,1 | 10,4 |
| R02 | 3,1 | 8,8 |
| R03 | 7,7 | 24,4 |
| R04 | 3,8 | 32,6 |
| R05 | 2,9 | 33,3 |
| R06 | 11,4 | 33,0 |

Le débit est plus haut pour chacune des six demandes dans la seconde série. Les bornes n'agissent pas sur lui : la passerelle n'envoie aucune option au moteur. Les durées des deux séries ne se comparent donc pas. Le script présent alterne les deux réglages ; cette série alternée est **indéterminée** sur moteur réel ([séries à rejouer](../README.md#séries-réelles-à-rejouer)).

## Moteur simulé

Les 18 demandes ont l'issue attendue, avec un seul appel au moteur chacune. Échéance d'essai : 90 s.

| Cas | Bornes communes | Bornes réglées |
| --- | --- | --- |
| Moteur muet 35 s, entière ou en flux | `TIMEOUT` à 30 s | `OK` à 35 s |
| Flux de 80 fragments, un toutes les 0,5 s | `TIMEOUT` à 30 s, après des fragments | `OK` à 40 s |
| Sortie de 4 000 points de code | `OK` | `OK` |
| Sortie de 4 001 | `BAD_RESPONSE` | `OK` |
| Sortie de 8 000, entière ou en flux | `BAD_RESPONSE` | `OK` |
| Sortie de 8 001, entière ou en flux | `BAD_RESPONSE` | `BAD_RESPONSE` |

Ni un silence de 35 s ni un flux de 40 s ne sont coupés par le serveur HTTP : son délai d'inactivité est de 5 min, et la passerelle ne démarre pas si un plafond d'échéance l'atteint.

## Coût pour une application voisine

Pendant qu'un usage long occupe le moteur 35 s, le résumé d'une autre application reçoit `BUSY` après 10 s d'attente ; la demande longue est servie. L'attente commune ne s'allonge pas avec l'échéance d'un usage. Avec une échéance de 240 s, une voisine peut donc être refusée pendant 4 min : c'est ce que le plafond d'échéance borne ([R-07](../../architecture/risks/register.md#r-07)).

## Limites

- **Centiles** : aucun, 12 demandes par série n'en permettent pas.
- **Qualité des sorties** : non jugée. Aucun texte n'est gardé.
- **Runtime qualifié de Brainiac** (`460cdfccc958…`) : indéterminé, il est absent du poste.
- **Coût pour une voisine sur moteur réel** : indéterminé, mesuré sur moteur simulé seulement.
- **Usage réel de JARVIS** : ses demandes, leur longueur et sa charge sont `Non déterminé` (H-14).
