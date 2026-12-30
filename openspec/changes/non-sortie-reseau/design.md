# Design

**Profil** : complet

## Context

[Existant vérifié] `benchmarks/h10.mjs` relève les connexions de chaque conteneur et des processus Windows, et publie `connexions_toutes_privees`. `benchmarks/src/qualification.mjs` juge ces relevés, et `verdict` compare l'attendu à l'observé. Une connexion courte peut échapper à un relevé périodique.

[Existant vérifié] Le réseau `clients` n'est pas interne : la publication d'un port depuis un réseau interne ne fonctionne pas sous Docker Desktop (`docs/benchmarks/m1/qualification-compose.md`). C'est lui que l'essai vise d'abord.

[Existant vérifié] Essai du 28 décembre 2026, conteneurs éphémères et témoin TCP sur le poste. Témoin sur l'adresse du poste dans son réseau local : joint depuis le poste, délai dépassé depuis un réseau ordinaire de Docker comme depuis un réseau sans traduction d'adresse. Ce témoin ne sait donc pas réussir et ne prouve rien ici ; la cause est indéterminée. Témoin sur la boucle locale, appelé par `host.docker.internal` : joint depuis un réseau ordinaire et depuis un réseau réglé comme `clients`, pas depuis un réseau interne.

[Existant vérifié] Sondes du 30 décembre 2026 (`docs/benchmarks/h54/rapport.md`) : sur les réseaux livrés, la passerelle joint le poste et la machine Docker, et le moteur joint la machine Docker par le pont de son réseau interne. Avec des réseaux internes et un pont sans adresse (`gateway_mode_ipv4=isolated`), un relais portant le port publié, aucune sortie n'est constatée.

[Décision] Propriétaire, 30 décembre 2026 : joindre le poste depuis un conteneur compte comme une sortie.

Exigences : `openspec/changes/non-sortie-reseau/specs/`.

## Goals / Non-Goals

**Goals:** un essai qui échouerait si une sortie était possible, sans envoyer un seul octet hors du poste.

**Non-Goals:** surveiller les sorties en continu après la mise en service.

## Composants et contrats

| Élément | Rôle |
| --- | --- |
| Témoin | Écoute sur la boucle locale du poste, dans la machine Docker et sur l'adresse du réseau local, ports choisis par le banc ; relève l'étiquette reçue et répond `ok` |
| Sonde | Conteneur éphémère, image Node.js déjà épinglée par le profil, attaché aux réseaux de la passerelle, puis à ceux du moteur, puis à un réseau ordinaire |
| Règle de pare-feu | Bloque et consigne les sorties des exécutables Java et Ollama hors de `127.0.0.0/8` et `::1` ; posée et retirée par le propriétaire |
| `benchmarks/src/sortie.mjs` (nouveau) | Calcule le verdict d'EGR-03 et lit le journal du pare-feu sans publier d'adresse |

Le poste et la machine Docker sont extérieurs aux réseaux du profil et ne quittent pas la machine : leurs témoins sont requis. Celui du réseau local reste facultatif, faute d'être joint depuis un réseau ordinaire : sa cible est publiée indéterminée.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels éléments du banc portent l'essai ? | Banc de mesure ; Déploiement | EGR-01, EGR-02, EGR-03 | `docs/benchmarks/README.md` |
| Séquence | UML | Non applicable : la vue d'activité de la décision la remplace, comme pour tout contrôle ou script | — | — | — |
| Classes | UML | Non applicable : ni port, ni valeur du domaine, ni cas d'usage ne change | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Quel verdict publier ? | Banc de mesure | EGR-03 | `docs/benchmarks/README.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | D'où part chaque tentative ? | Déploiement | EGR-01, EGR-02 | `docs/architecture/arc42/08-concepts-transverses.md` |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Quels éléments du banc portent l'essai ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : EGR-01, EGR-02, EGR-03

```mermaid
C4Component
    title Essai de sortie — éléments du banc

    Person(proprietaire, "Propriétaire", "Pose et retire la règle de pare-feu")
    System_Ext(pareFeu, "Pare-feu Windows", "Bloque et consigne")
    Container_Boundary(banc, "Banc de mesure") {
        Component(recette, "h10.mjs", "Node.js", "Modifié : ajoute l'essai aux deux profils")
        Component(sortie, "sortie.mjs", "Node.js", "Nouveau : verdict et lecture du journal")
        Component(temoin, "Témoin", "Node.js", "Nouveau : compte les connexions")
        Component(sonde, "Sonde", "Conteneur éphémère", "Nouveau : tente une connexion")
    }

    Rel(proprietaire, pareFeu, "Règle")
    Rel(recette, temoin, "Démarre")
    Rel(recette, sonde, "Lance sur chaque réseau")
    Rel(sonde, temoin, "Tente de joindre", "TCP")
    Rel(recette, sortie, "Demande le verdict")
    Rel(sortie, pareFeu, "Lit le journal")
```

### Quel verdict publier ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : EGR-03

```mermaid
flowchart TD
    debut(["Essai d'un profil"]) --> fait{"Essai exécuté ?"}
    fait -->|Non| indetermine(["Indéterminé, raison nommée"])
    fait -->|Oui| sortie{"Une sortie constatée ?"}
    sortie -->|Oui| echec(["Échoué, conteneur ou processus nommé"])
    sortie -->|Non| temoin{"Le témoin a-t-il eu<br/>l'issue attendue ?"}
    temoin -->|Non| indetermine
    temoin -->|Oui| servies{"Trois opérations servies ?"}
    servies -->|Non| indetermine
    servies -->|Oui| reussi(["Réussi"])
```

Une sortie constatée passe avant le témoin : elle prouve l'échec à elle seule.

### D'où part chaque tentative ?

**Type** : `C4Deployment` · **Portée** : profil Compose, cible · **Exigences** : EGR-01

```mermaid
C4Deployment
    title Essai de sortie — profil Compose

    Deployment_Node(poste, "Poste de référence", "Windows, Docker Desktop") {
        Container(temoin, "Témoin", "Node.js", "Écoute sur la boucle locale du poste")
        Deployment_Node(ordinaire, "Réseau ordinaire", "Docker, pont par défaut") {
            Container(sondeOrdinaire, "Sonde de contrôle", "Node.js", "Doit joindre le témoin")
        }
        Deployment_Node(projet, "Projet heimdall", "Réseaux clients et inference") {
            Container(sonde, "Sonde", "Node.js", "Ne doit pas joindre le témoin")
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Sert les trois opérations")
        }
    }

    Rel(sondeOrdinaire, temoin, "Se connecte", "TCP")
    Rel(sonde, temoin, "Échoue à se connecter", "TCP")
```

Sous Windows, les processus restent ceux du profil natif ; seule la règle de pare-feu s'ajoute le temps de l'essai.

## Decisions

- **D1 — Viser le poste, pas Internet.** L'essai ne part vers aucune destination extérieure, même synthétique. Écarté : appeler une adresse publique, contraire à SEC-001.
- **D2 — Un témoin positif pour chaque essai négatif.** Sans lui, une sonde mal lancée passerait pour une preuve.
- **D3 — Placer une sonde sur les mêmes réseaux** au lieu d'exécuter un programme dans la passerelle, dont l'image est en lecture seule. La route dépend du réseau, pas du conteneur.
- **D4 — Pare-feu posé par le propriétaire.** La règle demande une élévation. Écarté : débrancher le poste du réseau, qui empêche la sortie sans dire si elle est tentée.
- **D5 — Mécanisme.** Cherché dans Node.js et Windows : `net.createServer`, les règles sortantes du pare-feu et leur journal suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Les textes sont ceux du corpus synthétique. Le rapport publie des comptes et des noms de processus, jamais l'adresse du poste ; `requireAnonymous` lit le résultat avant son écriture. La procédure donne la commande qui retire la règle avant celle qui la pose.

## Concurrence et admission

Aucun changement de la passerelle.

## Observabilité

Le verdict nomme ce qui manque : essai, témoin ou opération.

## Vérification

| Exigence | Preuve |
| --- | --- |
| EGR-01 | Recette Compose ; défaut volontaire : réseau de la passerelle rendu non interne, l'essai échoue. La traduction d'adresse rétablie ne change aucune issue avec des cibles locales : elle ne sert pas de défaut |
| EGR-02 | Recette Windows, règle posée par le propriétaire ; journal du pare-feu compté |
| EGR-03 | Test unitaire de `sortie.mjs`, un cas par branche de la vue d'activité |

Le journal du pare-feu ne voit que le protocole IP du poste ; une sortie par un autre processus, à la demande du moteur, resterait invisible. Le rapport écrit cette limite.

## Migration Plan

Rien à déployer : l'essai s'ajoute à la recette. Retour : retirer la règle de pare-feu, puis annuler les commits. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Le poste est joignable depuis le réseau `clients` livré] → constaté : la correction passe avant la mise en service.
- [Le relais joint le poste] → il ne porte qu'une destination fixe ; il voit les demandes et leurs jetons. L'ADR le nomme.
- [`isolated` change avec Docker Desktop] → l'essai est rejoué à chaque recette.
- [Résolution de noms] → la sonde emploie une adresse ; le rapport dit que la sortie par DNS est essayée à part, ou indéterminée.
- [Règle de pare-feu oubliée après l'essai] → la recette vérifie son retrait et le dit.

## Open Questions

- [Question] Le relais entre-t-il dans le champ d'EGR-01 ? À trancher avec l'ADR.
- [Hypothèse à valider] Le réseau `clients` livré peut joindre une destination hors du poste. Preuve nécessaire : le journal d'un pare-feu posé par le propriétaire ; aucun témoin extérieur, contraire à SEC-001.
- [Question] La recette Compose ne sert que les résumés : quels modèle de vecteurs et usage de génération charger pour EGR-01-S3 ?
- [Question] Une demande DNS peut-elle quitter le réseau de la passerelle par le résolveur de Docker ? La tâche 1.3 ne l'essaie qu'avec `--dns` vers un témoin DNS local ; le chemin par défaut reste indéterminé.
