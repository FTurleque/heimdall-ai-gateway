---
id: ARCH-016
title: Moteur hors de portée des applications
domain: architecture
rules: false
---

# Moteur hors de portée des applications

> **En clair**
>
> - **Le problème.** Une application en conteneur peut appeler Ollama sans passer par la passerelle : ni jeton, ni droits, ni file, ni quota. Elle peut aussi joindre ton poste.
> - **La proposition.** Mettre Ollama et la passerelle dans le même projet Compose, sur des réseaux fermés. Un petit relais ouvre le seul port de la passerelle. L'Ollama installé sur Windows est arrêté.
> - **Ce que cela coûte.** Un résumé prend 809 ms au lieu de 643 ms (médianes, versions d'Ollama différentes). Tout ce qui utilise aujourd'hui l'Ollama de Windows cesse de fonctionner tant qu'il est arrêté. Les modèles sont copiés une seconde fois.
> - **Ce qui n'est pas encore prouvé.** La vraie passerelle derrière le relais, et tes profils réels (dont Alfred) sous Compose. La décision n'est appliquée qu'après cet essai.
> - **Ce que tu dois savoir.** La règle de pare-feu, qui éviterait ce déplacement, n'a pas été essayée. Tu peux accepter sans cet essai, ou le demander d'abord : il demande ta présence.

## Context

[ARCH-009](ARCH-009-moteur-mutualise-et-generation.md) retient un Ollama natif en boucle locale et une passerelle native. Depuis un conteneur Docker Desktop, `host.docker.internal` atteint ce moteur, qui ne demande aucune authentification : un appel direct échappe aux droits, à la file et aux quotas, et peut évincer un modèle en cours d'emploi ([R-19](../risks/register.md#r-19)). L'exigence MOT-08 du changement `reserver-moteur` demande de fermer cet accès. Le propriétaire retient aussi la lecture stricte d'EGR-01 : joindre le poste est une sortie réseau.

Relevés du 30 décembre 2026 ([H-53](../../benchmarks/h53/rapport.md), [H-54](../../benchmarks/h54/rapport.md)), sur un poste et une pile d'essai :

| Constat | Valeur |
| --- | --- |
| Conteneur ordinaire vers le moteur natif et vers l'Ollama du poste | 200 |
| Conteneur ordinaire vers un moteur Compose sur réseau interne | Aucune réponse, rien au journal du moteur |
| Sortie, réseaux livrés | La passerelle joint le poste et la machine Docker ; le moteur joint la machine Docker |
| Même sortie, réseaux internes `isolated` et relais | Aucune sortie constatée ; port publié à 200 |
| Résumé, médiane : natif 0.40.26 / Compose 0.40.21 | 643 ms / 809 ms |
| Lot de vecteurs, médiane : natif / Compose | 146 ms / 154 ms |
| Premier résumé, moteur Compose sur un volume vide | 208 s ([données](../../benchmarks/h53/moteur-gpu.json)) ; non comparable au natif, qui lit le dossier du poste |

### Critères de décision

- Aucune application en conteneur n'obtient de réponse du moteur (MOT-08). Ce critère prime.
- Ni la passerelle ni le moteur ne joignent le poste ou l'extérieur (EGR-01).
- Le moyen tient dans le dépôt, sans règle posée à la main sur le poste, et son contrôle se rejoue.
- Le surcoût d'inférence reste supportable.

### Alternatives

| Option | MOT-08 | Coût | État de la preuve |
| --- | --- | --- | --- |
| A — Moteur du profil Compose, réseaux internes `isolated` et relais | Tenue si l'Ollama du poste est arrêté | Résumé plus lent, poids en double, un composant de plus | Réseau essayé avec un bouchon ; opérations non servies |
| A' — Moteur du profil Compose sur les réseaux livrés | Tenue à la même condition | Aucun relais | EGR-01 échoue : non recevable |
| B — Règle de pare-feu vers le port du moteur natif | Indéterminée | Règle Windows à tenir, avec élévation, hors du dépôt | Non essayée ; filtrage de la boucle locale non documenté pour Windows 10 |
| C — Réglage de Docker Desktop | Indéterminée | Abonnement Docker Business (air-gapped containers) | Non essayée ; aucun autre réglage trouvé |
| D — Suivi du journal du moteur | Non tenue | Relevé périodique | Détecte sans empêcher |
| Ne rien faire | Non tenue | Aucun | R-19 reste ouvert |

Le changement `reserver-moteur` propose d'essayer B puis C si Compose n'égale pas le natif à la dispersion près. Compose est plus lent sur le résumé, avec une version d'Ollama différente, et B n'est pas essayée. Accepter l'option A vaut renoncement à cet essai ; le demander d'abord suppose une règle de pare-feu posée par le propriétaire (tâche 1.3).

## Decision

**Statut : Proposé (2026-12-30).** Décideur : propriétaire du projet. Aucune tâche de réalisation ne commence avant son acceptation.

Retenir l'option A.

- **Moteur** : Ollama vit dans le projet Compose de HEIMDALL, sur un réseau interne, sans port publié. La passerelle est seule à l'appeler. L'exploitant l'administre par `docker compose exec`.
- **Passerelle** : elle vit dans le même projet, sur des réseaux internes dont les ponts n'ont pas d'adresse (`gateway_mode_ipv4=isolated`).
- **Relais** : un conteneur à destination unique et fixe, la passerelle, publie le port sur `127.0.0.1:8085`. Il ne conserve ni ne journalise rien. Les applications gardent `host.docker.internal:8085`.
- **Relais et EGR-01** : le relais joint le poste et voit passer demandes et jetons. Il est le seul composant hors d'EGR-01, et cette exception est nommée ici.
- **Ollama du poste** : il est arrêté pendant le service. C'est un geste du propriétaire.
- **Condition de mise en œuvre** : avant la bascule, sous Compose et derrière le relais, les modèles et les profils du profil de référence sont servis, les trois opérations passent (EGR-01-S3), la charge commune (MOT-07) est rejouée et MOT-08-S1 à S4 passent sur le port réel. Sinon, la décision revient au propriétaire.
- **Portée sur ARCH-009** : ce point remplace « un Ollama natif sur le PC de référence, en boucle locale, et une passerelle native » de sa puce « Moteur unique ». Le reste d'ARCH-009 s'applique.

## Do's and Don'ts

### Do

- Rejouer le contrôle d'accès à chaque mise à jour de Docker Desktop, d'Ollama ou du profil.
- Qualifier la version d'Ollama de l'image sur les témoins vectoriels avant de servir un index ([DATA-001](DATA-001-compatibilite-vectorielle.md), proposé).
- Écrire et essayer le retour au profil natif avant la bascule.

### Don't

- Publier un port du moteur.
- Relier le conteneur d'une application au réseau du moteur.
- Donner au relais une destination choisie par la demande.

## Consequences

### Positive

- Le contournement de la passerelle par une application en conteneur est fermé par le réseau, sans règle hors du dépôt.
- La passerelle et le moteur ne joignent plus le poste.

### Negative

- Résumé médian plus long de 166 ms sur ce poste.
- Premier démarrage sur un volume vide : la passerelle se déclare prête après 3 à plus de 6 minutes ([exploitation](../../etude/exploitation.md)).
- Les jetons des clients sont lisibles par quiconque pilote Docker ([SEC-001](SEC-001-traitement-local-et-acces-distant.md)).
- Le moteur ne télécharge rien : un modèle neuf vient du poste, ce qui peut demander de relancer l'Ollama de Windows et rouvre alors l'accès.
- Les programmes du poste qui emploient l'Ollama de Windows le perdent tant qu'il est arrêté.
- Les modèles occupent un volume Docker en plus du dossier d'Ollama du poste.
- Le relais est un composant à tenir et à relire, sur le chemin des jetons.
- La passerelle native ne sert plus les applications.

### Neutral

- Ollama reste le moteur ; contrat, clients et adaptateurs ne changent pas.

### Risks

- **Passerelle réelle derrière le relais** — `Hypothèse à valider`. Preuve nécessaire : EGR-01-S3.
- **Profil de référence sous Compose** — `Non déterminé`. La comparaison porte sur `granite4:7b-a1b-h` et `nomic-embed-text` seuls ; Alfred, les trois modèles ensemble, les manifestes de profils et la limite de mémoire du moteur restent à essayer.
- **Flux au fil de l'eau et délais à travers le relais** — `Non déterminé`. Preuve nécessaire : recettes de conversation et d'annulation.
- **Sortie vers le réseau local et l'extérieur, DNS, IPv6, UDP** — `Non déterminé` ; suivi par H-54.
- **Ollama natif relancé** (démarrage de session, mise à jour) — il rouvre l'accès. Réduit par le contrôle rejoué, qui le nomme.
- **Réévaluation** : un moyen documenté de fermer l'accès au moteur natif, une latence inacceptable, ou un essai de condition qui échoue.

### Réversibilité

Arrêter le profil Compose, relancer l'Ollama du poste et la passerelle native. Les applications ne changent rien, l'adresse de la passerelle restant la même. MOT-08 n'est alors plus tenue.

## Compliance and Enforcement

### Automated Enforcement

- Aucune règle Archgate. Le contrôle d'accès de la recette (tâche 3.2 de `reserver-moteur`) échoue en nommant l'adresse atteinte.

### Manual Enforcement

- Vérifier en revue qu'aucun port du moteur n'est publié et que le relais a une destination fixe.
- Preuve de réussite : MOT-08-S1 à S4, EGR-01-S1 à S3.

## References

- Changements OpenSpec : `reserver-moteur` (H-53) · `non-sortie-reseau` (H-54) · `moteur-unique` (H-33)
- Vues arc42 : [§7 Vue de déploiement](../arc42/07-vue-deploiement.md) · Risques : [R-19](../risks/register.md#r-19), [D-05](../risks/register.md#d-05)
- Décisions liées : [ARCH-009](ARCH-009-moteur-mutualise-et-generation.md) · [ARCH-015](ARCH-015-chargement-des-modeles.md) · [SEC-001](SEC-001-traitement-local-et-acces-distant.md) · [DATA-001](DATA-001-compatibilite-vectorielle.md) (proposé)
- Remplace : un point d'ARCH-009, à l'acceptation · Remplacé par : —
