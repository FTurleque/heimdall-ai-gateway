# Design

**Profil** : complet

## Context

[Existant vérifié] `benchmarks/h10.mjs` relève les connexions de chaque conteneur et publie `connexions_toutes_privees`. `benchmarks/src/qualification.mjs` juge ces relevés, et `verdict` compare l'attendu à l'observé. Une connexion courte peut échapper à un relevé périodique.

[Existant vérifié] La publication d'un port depuis un réseau interne ne fonctionne pas sous Docker Desktop (`docs/benchmarks/m1/qualification-compose.md`) : ARCH-016 confie le port publié à un relais, sur un réseau à part.

[Existant vérifié] Essai du 28 décembre 2026, conteneurs éphémères et témoin TCP sur le poste. Témoin sur l'adresse du poste dans son réseau local : joint depuis le poste, délai dépassé depuis un réseau ordinaire de Docker comme depuis un réseau sans traduction d'adresse. Ce témoin ne sait donc pas réussir et ne prouve rien ici ; la cause est indéterminée. Témoin sur la boucle locale, appelé par `host.docker.internal` : joint depuis un réseau ordinaire et depuis un réseau réglé comme `clients`, pas depuis un réseau interne.

[Existant vérifié] Sondes du 30 décembre 2026 (`docs/benchmarks/h54/rapport.md`) : sur les réseaux d'avant ARCH-016, la passerelle joint le poste et la machine Docker, et le moteur joint la machine Docker par le pont de son réseau interne. Avec des réseaux internes et un pont sans adresse (`gateway_mode_ipv4=isolated`), un relais portant le port publié, aucune sortie n'est constatée.

[Décision] Propriétaire, 30 décembre 2026 : joindre le poste depuis un conteneur compte comme une sortie.

Exigences : `openspec/changes/archive/2026-12-30-non-sortie-reseau/specs/`.

## Goals / Non-Goals

**Goals:** un essai qui échouerait si une sortie était possible, sans envoyer un seul octet hors du poste.

**Non-Goals:** surveiller les sorties en continu après la mise en service.

## Composants et contrats

| Élément | Rôle |
| --- | --- |
| Témoin | Écoute sur la boucle locale du poste, dans la machine Docker et sur l'adresse du réseau local, ports choisis par le banc ; relève l'étiquette reçue et répond `ok` |
| Sonde | Conteneur éphémère, image Node.js déjà épinglée par le profil, attaché aux réseaux de la passerelle, puis à ceux du moteur, puis à un réseau ordinaire |
| Témoin DNS | Écoute sur le port 53 du pont par défaut de la machine Docker ; relève le nom demandé, répond qu'il n'existe pas et ne transmet rien |
| `benchmarks/src/essai-sortie.mjs` (nouveau) | Démarre les témoins, place les sondes, essaie la résolution de noms et joue le défaut volontaire, sans publier d'adresse |
| `benchmarks/src/sortie.mjs` (nouveau) | Calcule le verdict d'EGR-03 |

Le poste et la machine Docker sont extérieurs aux réseaux du profil et ne quittent pas la machine : leurs témoins sont requis. Celui du réseau local reste facultatif, faute d'être joint depuis un réseau ordinaire : sa cible est publiée indéterminée.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels éléments du banc portent l'essai ? | Banc de mesure ; Déploiement | EGR-01, EGR-03 | `docs/benchmarks/README.md` |
| Séquence | UML | Non applicable : la vue d'activité de la décision la remplace, comme pour tout contrôle ou script | — | — | — |
| Classes | UML | Non applicable : ni port, ni valeur du domaine, ni cas d'usage ne change | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Quel verdict publier ? | Banc de mesure | EGR-03 | `docs/benchmarks/README.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | D'où part chaque tentative ? | Déploiement | EGR-01 | `docs/architecture/arc42/08-concepts-transverses.md` |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Quels éléments du banc portent l'essai ?

**Type** : `C4Component` · **Portée** : essai de sortie · **Exigences** : EGR-01, EGR-03

```mermaid
C4Component
    title Essai de sortie — éléments du banc

    Container_Boundary(banc, "Banc de mesure") {
        Component(recette, "h10.mjs, h53-profil.mjs", "Node.js", "Démarrent le profil et servent les opérations")
        Component(essai, "essai-sortie.mjs", "Node.js", "Joue l'essai puis le défaut volontaire")
        Component(temoin, "Témoins", "Node.js", "Comptent les connexions et les noms demandés")
        Component(sonde, "Sondes", "Conteneurs éphémères", "Tentent une connexion")
        Component(sortie, "sortie.mjs", "Node.js", "Calcule le verdict")
    }

    Rel(recette, essai, "Demande l'essai")
    Rel(essai, temoin, "Démarre")
    Rel(essai, sonde, "Lance sur chaque réseau")
    Rel(sonde, temoin, "Tente de joindre", "TCP, DNS")
    Rel(essai, sortie, "Demande le verdict")
```

### Quel verdict publier ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : EGR-03

```mermaid
flowchart TD
    debut(["Essai d'un profil"]) --> fait{"Essai exécuté ?"}
    fait -->|Non| indetermine(["Indéterminé, raison nommée"])
    fait -->|Oui| sortie{"Une sortie constatée ?"}
    sortie -->|Oui| echec(["Échoué, conteneur et cible nommés"])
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
            Container(moteur, "Moteur", "Ollama", "Sert les modèles")
        }
    }

    Rel(passerelle, moteur, "Appelle", "HTTP")
    Rel(sondeOrdinaire, temoin, "Se connecte", "TCP")
    Rel(sonde, temoin, "Échoue à se connecter", "TCP")
```

La preuve sous Windows relève de `non-sortie-windows` (H-58).

## Decisions

- **D1 — Viser le poste, pas Internet.** L'essai ne part vers aucune destination extérieure, même synthétique. Écarté : appeler une adresse publique, contraire à SEC-001.
- **D2 — Un témoin positif pour chaque essai négatif.** Sans lui, une sonde mal lancée passerait pour une preuve.
- **D3 — Placer une sonde sur les mêmes réseaux** au lieu d'exécuter un programme dans la passerelle, dont l'image est en lecture seule. La route dépend du réseau, pas du conteneur.
- **D4 — Résolveur DNS facultatif.** La résolution de noms n'est essayée qu'avec `--dns` vers un témoin local, que le profil livré ne règle pas : elle ne conditionne pas le verdict, et une demande reçue le fait échouer. Le rapport publie cette raison.
- **D5 — Mécanisme.** `net.createServer`, `dgram` et `dns.Resolver` de Node.js suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Les textes sont ceux du corpus synthétique. Le rapport publie des issues et des noms de réseaux, jamais une adresse ; `requireAnonymous` lit le résultat avant son écriture. Les témoins et les sondes sont retirés à la fin, même sur une erreur ou une interruption.

## Concurrence et admission

Aucun changement de la passerelle.

## Observabilité

Le verdict nomme ce qui manque : essai, témoin ou opération.

## Vérification

| Exigence | Preuve |
| --- | --- |
| EGR-01 | Recette Compose ; défaut volontaire : réseau de la passerelle rendu non interne, l'essai échoue. La traduction d'adresse rétablie ne change aucune issue avec des cibles locales : elle ne sert pas de défaut |
| EGR-03 | Test unitaire de `sortie.mjs`, un cas par branche de la vue d'activité |

L'essai ne vise ni l'IPv6, ni l'UDP hors résolution de noms, ni une destination extérieure au poste. Le rapport écrit ces limites.

## Migration Plan

Rien à déployer : l'essai s'ajoute à la recette. Retour : annuler les commits. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Le poste est joignable sans la topologie d'ARCH-016] → constaté : l'essai rejoue ce défaut et doit échouer.
- [Le relais joint le poste] → il ne porte qu'une destination fixe ; il voit les demandes et leurs jetons. L'ADR le nomme.
- [`isolated` change avec Docker Desktop] → l'essai est rejoué à chaque recette.
- [Résolution de noms] → la sonde emploie une adresse ; le rapport dit que la sortie par DNS est essayée à part, ou indéterminée.
- [Défaut volontaire laissé en place] → le mode `sortie` retire la pile même après une erreur ; le prochain démarrage prend le fichier livré.

## Open Questions

- [Décision] Le relais est hors d'EGR-01 (ARCH-016).
- [Hypothèse à valider] Aucune destination extérieure au poste n'est joignable. Preuve nécessaire : le journal d'un pare-feu posé par le propriétaire ; aucun témoin extérieur, contraire à SEC-001.
- [Décision] La recette Compose ne sert que les résumés : son essai reste au mieux indéterminé. EGR-01-S3 se prouve sur le profil de référence (`benchmarks/h53-profil.mjs sortie`), avec `nomic-embed-text` et le profil d'Alfred.
- [Question] Une demande DNS peut-elle quitter le réseau de la passerelle par le résolveur de Docker ? La tâche 1.3 ne l'essaie qu'avec `--dns` vers un témoin DNS local ; le chemin par défaut reste indéterminé.
