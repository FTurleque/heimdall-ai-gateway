# Revue d'ARCH-002 et de SEC-001 à la fin de M1

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-16  
> **But** : Relire ARCH-002 et SEC-001 avec les preuves de H-10 et proposer leur révision au propriétaire.

[ARCH-002](../../architecture/adr/ARCH-002-frontiere-entre-metier-et-inference.md) et [SEC-001](../../architecture/adr/SEC-001-traitement-local-et-acces-distant.md) restent **Proposé**. Cette revue ne modifie ni l'un ni l'autre : elle liste ce que les preuves soutiennent, ce qu'elles ne soutiennent pas et le texte que le propriétaire peut adopter. Preuves : [Windows](qualification-windows.md), [Compose](qualification-compose.md), [recette avec ARGOS](recette-argos.md), [synthèse](qualification.md).

## ARCH-002 — Frontière entre métier et inférence

| Élément de l'ADR | Preuve | État |
| --- | --- | --- |
| Quotas par espace chez ARGOS | ARGOS applique ses quotas avant l'appel et rend le quota pour un refus antérieur à l'inférence ([ADR-0052 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/blob/main/docs/architecture/adr/0052-fournisseur-heimdall-pour-les-resumes.md)). La passerelle n'a aucun quota métier. | Soutenu |
| Opération étroite, identité serveur, erreurs stables | T01 à T03 sur les deux profils : un champ ajouté (`url`, `model`) est refusé en 400, le client vient du jeton (401, 403), les codes d'erreur sont stables. | Soutenu |
| Ne pas accepter modèle, URL, fournisseur ni identité | Cas I05 et I06 du corpus d'entrées invalides : 400, aucun appel au moteur. | Soutenu |
| Retour arrière par option de configuration | T10 côté passerelle : la passerelle coupée, le chemin direct répond et le moteur reçoit une seule demande ; une demande en vol n'est pas renvoyée. Côté ARGOS : `RetourOllamaTest`, non rejoué ici. | Soutenu côté passerelle, partiel côté ARGOS |
| « Le résumé et le calcul de vecteurs » | Seul le résumé existe. `POST /v1/vectors` est proposé dans le contrat, non réalisé ; DATA-001 reste proposé. | **Non soutenu** : la décision engage une opération sans preuve |
| Règle `contract-exposes-no-routing-choice` | Avertissement aujourd'hui ; bloquante à l'acceptation. | À activer avec la décision |
| Validation « mode dégradé ARGOS (T01, T03, T05, T10) » | T01, T03, T10 prouvés sur la passerelle ; T05 prouvé avec une ARGOS d'essai, collecte réelle et passerelle arrêtée. | Soutenu |

**Deux écarts que le texte actuel ne dit pas.**

1. Le champ `responseSchema` laisse le client choisir la forme de la sortie. Il reste dans l'esprit du contrat étroit parce qu'il est borné (4 096 octets, cinq niveaux, aucune référence), mais la section « Don't » ne le mentionne pas.
2. Seules trois des sept tâches d'IA d'ARGOS passent par la passerelle ; les quatre autres appellent Ollama directement, leurs consignes n'étant pas acceptées. Le critère de remise en cause de l'ADR (« plusieurs clients dont le contrat étroit ne couvre pas le besoin ») n'est pas atteint, mais c'est déjà le cas pour un client sur ses quatre tâches non résumées.

**Modification proposée** (au propriétaire de décider ; l'ADR n'est pas modifié) :

- *Decision* : remplacer « le résumé et le calcul de vecteurs » par « le résumé ; le calcul de vecteurs est proposé séparément (DATA-001, H-12) et ne devient une opération exposée qu'avec sa propre décision ».
- *Do's* : ajouter « Accepter un schéma de sortie du client seulement dans le sous-ensemble fermé et borné du contrat (aucune référence, 4 096 octets, cinq niveaux) ».
- *Consequences / Negative* : ajouter « Une application dont certaines tâches ont leurs propres consignes garde un chemin direct pour elles (ARGOS : quatre tâches sur sept) ».
- *Compliance* : garder la règle `contract-exposes-no-routing-choice` et la rendre bloquante à l'acceptation.
- *Validation* : T05 est prouvé avec une ARGOS d'essai ; préciser que l'installation d'ARGOS du porteur n'est pas essayée.

**Recommandation** : accepter ARCH-002 restreint au résumé, avec ces ajustements.

## SEC-001 — Traitement local et accès distant

| Élément de l'ADR | Preuve | État |
| --- | --- | --- |
| Refuser quand la politique est absente ou illisible | Aucun client déclaré : 401. Client sans droit : 403. Moteur dont le cloud n'est pas déclaré désactivé : 503, `/health/ready` à 503, aucun appel d'inférence. Sur les deux profils. | Soutenu |
| Démarrer le moteur avec `OLLAMA_NO_CLOUD=1` | Le moteur de recette déclare son cloud désactivé (`/api/status`, journal d'Ollama « cloud disabled: true » sous Compose). L'Ollama natif du poste, démarré sans cette variable, déclare `cloud.disabled=false` : la passerelle le refuse. | Soutenu ; le profil Windows exige de démarrer le moteur dans ce but |
| Adresse de boucle locale par défaut du moteur | `heimdall.engine.url` vaut `http://127.0.0.1:11434` par défaut ; la règle `engine-defaults-to-loopback` passe. Le profil Compose nomme `ollama` dans `HEIMDALL_ENGINE_ALLOWED_HOSTS`. | Soutenu, avec l'exception d'hôte nommé non écrite dans l'ADR |
| Ne pas basculer vers un service distant en cas de panne | Moteur arrêté : 503, aucune connexion non locale observée du processus (Windows) ni du conteneur (Compose). | Soutenu par observation |
| Acceptation « sans accès extérieur » | Aucune coupure du réseau n'est faite : les connexions sont observées, pas empêchées. Sur Compose, le réseau d'inférence est interne ; le réseau des clients, qui porte le port publié, n'a pas de NAT sortant. Aucune sonde de sortie n'est lancée, car elle viserait une destination hors de la boucle locale. | **Indéterminé** : preuve manquante, essai avec un pare-feu sortant ou un poste hors réseau |
| Permissions positives en M3 | Hors du périmètre de M1. | Sans objet |

**Ce que les essais ajoutent au texte.**

- L'exception d'hôte nommé de Compose (STATUS : « SEC-001 se tranche à H-10, avec l'exception d'hôte nommé ») existe dans le code (`EngineAddress`) mais pas dans l'ADR. Elle n'est sûre que si le nom désigne un conteneur d'un réseau Docker interne.
- Le jeton d'un client passe par une variable d'environnement : `docker inspect` le montre à quiconque pilote Docker sur le poste. Les logs et les réponses ne le contiennent pas (balayage des journaux : aucune fuite).
- La passerelle écoute en clair. ARGOS n'accepte `http` hors de la boucle locale que vers un hôte déclaré ([synthèse](qualification.md#adresse-découte-face-à-un-argos-en-conteneur)).

**Modification proposée** (l'ADR n'est pas modifié) :

- *Decision* : préciser que le moteur peut se trouver sur la boucle locale ou sur un hôte nommé d'un réseau de conteneurs interne, sans route sortante ; le nom figure dans une liste d'hôtes admis.
- *Do's* : ajouter « Joindre un moteur distant du processus de la passerelle seulement par un hôte nommé d'un réseau interne », et « Garder le clair (http) sur la boucle locale ou un réseau interne ».
- *Don'ts* : ajouter « Publier le port du moteur » et « Mettre un jeton dans un fichier versionné ».
- *Consequences / Negative* : ajouter « Le jeton d'un client est lisible par quiconque pilote Docker sur le poste ».
- *Validation* : demander l'essai avec accès extérieur coupé, aujourd'hui indéterminé, ou en prendre acte comme dette (voir [D-05](../../architecture/risks/register.md#d-05)).
- *Séparation* : l'engagement de M3 (permissions positives par client, tâche, catégorie, fournisseur) peut devenir un ADR distinct au démarrage de H-16 ; il n'a aucune preuve en M1.

**Recommandation** : accepter SEC-001 pour M1 avec ces ajustements, et garder la partie M3 proposée.

## Ce que cette revue ne tranche pas

L'acceptation de chaque ADR revient au propriétaire. Tant qu'il ne l'a pas écrite, les deux restent « Proposé ».
