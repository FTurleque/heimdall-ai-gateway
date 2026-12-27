# Contrôles

GitHub Actions rejoue les commandes locales. [`controles.yml`](../../.github/workflows/controles.yml) s'exécute à chaque pull request et sur `main` ; [`planifie.yml`](../../.github/workflows/planifie.yml) s'exécute chaque semaine et à la demande ; [Dependabot](../../.github/dependabot.yml) passe chaque semaine ; [`publication.yml`](../../.github/workflows/publication.yml) ne s'exécute qu'à une [étiquette de version](#publication-dune-version). La colonne « Livraison » donne les contrôles dont la publication exige la réussite.

| Contrôle | Local | Chaque PR | Planifié | Livraison |
| --- | :---: | :---: | :---: | :---: |
| `scripts/foundation/verify` et ses tests négatifs | oui | oui | | oui |
| `node --test "benchmarks/tests/*.test.mjs"` | oui | oui | | oui |
| `node --test ".claude/hooks/tests/*.test.mjs"` : [garde-fous des assistants](../../.claude/README.md), job « Fondations » | oui | oui | | oui |
| `node --test "scripts/publication/tests/*.test.mjs"` : [règles de publication](#publication-dune-version), job « Fondations » | oui | oui | | oui |
| `mvn verify` de la passerelle et du [client de référence](versions.md#client-de-référence) : JUnit, ArchUnit, JaCoCo, SpotBugs | oui | oui | | oui |
| Image de la passerelle : construction, puis attente de l'état sain, job « Prototype » | oui | oui | | oui |
| `mvn verify -Pmutation` : PIT sur `domain`, `application` et `watchtower` de la passerelle, et sur le client de référence | oui | oui | oui | oui |
| `mvn package -Psbom` : CycloneDX | oui | | oui | |
| Gitleaks | oui | oui | | oui |
| Revue des dépendances modifiées par la PR | | oui | | oui |
| OWASP Dependency-Check, base à jour | | | oui | |
| Dependabot : Maven, npm, pip, actions, images du Dockerfile et du Compose | | | oui | |
| Campagne sur moteur réel, runner maîtrisé | oui | | sur demande | |
| `node benchmarks/h41.mjs reel` : [pièges servis à un modèle réel](../benchmarks/README.md#mesurer-la-résistance-aux-consignes-parasites-h-41) | à chaque changement de modèle, de consigne ou de profil | | | |

Pas de serveur SonarQube : SpotBugs, JaCoCo et PIT couvrent le prototype, et un serveur de plus ne se justifie pas à cette taille. Une analyse indisponible a le statut « indéterminé », jamais « réussi ». Aucune inférence GPU ni dépense en CI par défaut : pour les pièges, les tests du job « Banc » vérifient les décomptes sur moteur simulé, derrière une passerelle de substitution, car ce job ne construit pas le jar. Le relevé [`pieges-simule.json`](../benchmarks/h41/pieges-simule.json), produit sur le poste, prouve les mêmes décomptes à travers la vraie passerelle. Le taux d'un modèle réel se relève aussi sur le poste.

## Contrôles de pull request

« Fondations (Windows) », « Fondations (Linux) », « Banc », « Prototype », « Mutation », « Dépendances » et « Secrets ». Ces noms sont ceux qu'exige la règle de la branche `main` : renommer un job impose de modifier la règle. Aucun secret n'est lu. Gitleaks lit `.gitleaks.toml` : la seule exception écarte les `apiTagsDigest` de `docs/benchmarks/m2/signature-vectorielle.json`, condensés publics de manifestes de modèles que la règle `generic-api-key` prend pour des clés.

- « Prototype » exige au moins 85 % des lignes et 75 % des branches sur l'ensemble du code, et 85 % des branches dans `domain` et dans `application`, chacun pris séparément. Pour le client de référence, il exige 85 % des lignes et des branches. Il construit ensuite l'[image](../../prototypes/quarkus-gateway/Dockerfile) et lui laisse environ 90 secondes pour devenir saine, sans réseau ni moteur : seule la vivacité est vérifiée, pas l'inférence. En cas d'échec, il affiche le journal du conteneur. L'image de base vient de Docker Hub, qui limite les téléchargements anonymes : un refus fait échouer le job, à relancer.
- « Mutation » applique le [seuil de mutation](#périmètre-de-la-mutation).
- « Dépendances » refuse une PR qui introduit une dépendance de vulnérabilité connue haute ou critique. Il compare les manifestes de la PR à ceux de `main` : une vulnérabilité déjà présente ne le fait pas échouer. Il lit le graphe de dépendances de GitHub, qui ne résout pas les dépendances transitives de Maven : OWASP Dependency-Check les couvre chaque semaine. Il ne s'exécute pas sur `main`.

La règle de `main` exige aussi une branche à jour avec `main` et des conversations résolues ; elle interdit le force-push et la suppression. Chaque commit de `main` garde sa propre exécution ; sur une PR, un nouveau commit annule l'exécution précédente.

## Versions figées

| Élément | Version | Où la changer |
| --- | --- | --- |
| Images de runner | `ubuntu-26.04`, `windows-2025` | `controles.yml`, `planifie.yml`, `publication.yml` |
| JDK | Temurin 21.0.13 | `controles.yml`, `planifie.yml`, `publication.yml` |
| Maven | Celle de [`maven-wrapper.properties`](../../prototypes/quarkus-gateway/.mvn/wrapper/maven-wrapper.properties), empreinte SHA-256 vérifiée par le wrapper | `prototypes/quarkus-gateway/.mvn/wrapper/maven-wrapper.properties` |
| Node.js | 24.24.0 | `controles.yml`, `publication.yml` |

Le poste demande Node.js 24 ou plus récent : `setup` et `tools/foundation/package.json` portent ce minimum.

La CI appelle `prototypes/quarkus-gateway/mvnw`. En local, `mvnw` donne la même version qu'elle ; un Maven installé convient de 3.9 à 4 exclu, borne contrôlée par `maven-enforcer-plugin`. GitHub renouvelle le contenu d'une image de runner sans changer son nom. Une image ou un JDK retiré fait échouer le job : la montée est manuelle.

## Périmètre de la mutation

PIT modifie le code de `domain`, `application` et `watchtower`, avec un seuil de 75 % de mutants détectés. Il n'exécute que les classes listées dans `targetTests` du [`pom.xml`](../../prototypes/quarkus-gateway/pom.xml) : les tests JUnit sans `@QuarkusTest`. `MutationScopeTest` échoue si l'un d'eux manque à la liste ; il écarte `ArchitectureTest` et lui-même, qui contrôlent la structure et non le comportement.

Le client de référence a sa propre exécution, au même seuil, sur tout son paquet. Elle emploie quatre fils, parce qu'un mutant y fait souvent attendre une réponse, et la commande complète dure moins de trois minutes sur le poste. Le job « Mutation » enchaîne les deux dans une limite de 40 minutes.

## Versions du contrat, du service et du client

`verify --only=versions` compare la version du contrat à celle de projet des deux `pom.xml` et nomme les deux valeurs et leurs fichiers quand elles diffèrent. Un fichier sans version lisible fait échouer le contrôle. [Règle de version](versions.md#règle-de-version).

## Publication d'une version

Une étiquette `v*` lance [`publication.yml`](../../.github/workflows/publication.yml), et rien d'autre ([ARCH-014](../architecture/adr/ARCH-014-publication-des-artefacts.md)). Son premier job, en lecture seule, appelle [`check.mjs`](../../scripts/publication/check.mjs) avant toute construction. Le second, seul à pouvoir écrire, n'exécute aucun code du dépôt : il publie ce que le premier a contrôlé, après avoir vérifié les empreintes. [Le geste du propriétaire](versions.md#publier-une-version).

| Règle | Lecture | Refus |
| --- | --- | --- |
| Étiquette | `v` suivi de la version du contrat, posée sur le commit construit | Autre nom, ou étiquette déplacée |
| Versions | Contrat et deux `pom.xml` | Une valeur différente ou illisible |
| Branche | Le commit est un ancêtre de `main`, ou sa tête | Autre commit |
| Six contrôles obligatoires | Exécutions de GitHub Actions sur le commit étiqueté, la plus récente de chaque nom | Absent, ignoré, en cours, non réussi ou illisible |
| « Dépendances » | Dernière tête de la pull request dont la fusion a créé le commit | Les mêmes cas, ou aucune pull request |
| Numéro neuf | Versions GitHub et versions de l'image | Numéro déjà publié |

Une réponse de l'API absente, incomplète ou autre que 200 vaut refus. Tous les motifs s'affichent en une fois. SBOM et OWASP Dependency-Check sont planifiés : la publication ne les exige pas.

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : une étiquette, de sa réception à la publication · **Exigence** : REL-02

```mermaid
flowchart TD
    debut(["Étiquette de version poussée"]) --> egale{"Étiquette égale à la version du contrat ?"}
    egale -->|Non| refus(["Échec, rien n'est publié"])
    egale -->|Oui| pom{"Versions des deux pom.xml égales à celle du contrat ?"}
    pom -->|Non| refus
    pom -->|Oui| branche{"Commit de main, numéro jamais publié ?"}
    branche -->|Non ou illisible| refus
    branche -->|Oui| verts{"Sept contrôles obligatoires réussis ?"}
    verts -->|Non, absents ou illisibles| refus
    verts -->|Oui| construire["Construire l'archive, le jar du client et l'image"]
    construire --> saine{"Image saine ?"}
    saine -->|Non| refus
    saine -->|Oui| intacte{"Empreintes intactes après transfert ?"}
    intacte -->|Non| refus
    intacte -->|Oui| publier(["Publier l'image, puis la version GitHub et ses empreintes SHA-256"])
```

Les tests jouent chaque refus sur des réponses synthétiques, comparent les sept noms aux jobs de `controles.yml`, et lisent `publication.yml` : un autre déclencheur, une action non figée, un droit d'écriture hors du job qui publie ou une expression `${{ }}` dans un script les fait échouer. La publication réelle est indéterminée avant la première étiquette ([répétition locale](../benchmarks/h42/rapport.md#répétition-locale-du-workflow)).

## Documents contrôlés

`documents()` de [`verify.mjs`](../../scripts/foundation/verify.mjs) donne aux contrôles `links` et `mermaid` la même liste de fichiers Markdown : ceux de la racine, de `docs/`, `openspec/`, `prototypes/`, `benchmarks/`, `.github/`, `.archgate/` et `.claude/`. `.claude/worktrees/` est écarté : il contient des copies du dépôt, dont les défauts sont ceux d'une autre branche. `links` écarte aussi les gabarits de `openspec/schemas/`.

**Type** : `C4Component` · **Portée** : contrôles de la documentation

```mermaid
C4Component
    title Contrôles de la documentation

    Container_Boundary(verify, "scripts/foundation/verify.mjs") {
        Component(documents, "documents()", "Node.js", "Liste les fichiers Markdown")
        Component(links, "Contrôle links", "Node.js", "Liens relatifs et ancres")
        Component(mermaid, "Contrôle mermaid", "Node.js", "Syntaxe des diagrammes")
    }
    Component(negatifs, "negative.test.mjs", "Node.js", "Un lien cassé dans .claude/ doit échouer")
    Container_Ext(docs, "docs, openspec, prototypes, benchmarks, .github, .archgate", "Markdown", "Documents du projet")
    Container_Ext(claude, ".claude", "Markdown", "Documents des assistants, sauf worktrees")

    Rel(links, documents, "Demande la liste")
    Rel(mermaid, documents, "Demande la liste")
    Rel(documents, docs, "Parcourt")
    Rel(documents, claude, "Parcourt")
    Rel(negatifs, links, "Provoque un échec")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : un fichier Markdown, du parcours au verdict

```mermaid
flowchart TD
    debut(["Fichier .md du dépôt"]) --> racine{"À la racine ou dans<br/>un dossier déclaré ?"}
    racine -->|Non| ignore(["Non contrôlé"])
    racine -->|Oui| exclu{"node_modules, target, work<br/>ou .claude/worktrees ?"}
    exclu -->|Oui| ignore
    exclu -->|Non| lien{"Liens et ancres résolus ?"}
    lien -->|Non| echec(["Échec, fichier et lien nommés"])
    lien -->|Oui| schema{"Diagrammes lisibles ?"}
    schema -->|Non| echec
    schema -->|Oui| conforme(["Conforme"])
```

## Variables documentées

`verify --only=configuration` compare les couples variable `HEIMDALL_*` et clé d'[`application.properties`](../../prototypes/quarkus-gateway/src/main/resources/application.properties) à ceux du tableau « [Variables de la passerelle](../etude/exploitation.md#variables-de-la-passerelle) ». Un couple présent d'un seul côté est nommé et fait échouer le contrôle. Une ligne commentée du fichier, une ligne du tableau en commentaire HTML ou dans un bloc de code ne comptent pas. Il ne compare ni les défauts ni les effets. Les variables des clients et du Compose, absentes du fichier de propriétés, ont leurs propres sections, hors de la comparaison.

**Type** : `C4Component` · **Portée** : sources de la référence de configuration et leur contrôle

```mermaid
C4Component
    title Référence de configuration — sources et contrôle

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")

    Container_Boundary(depot, "Dépôt") {
        Component(proprietes, "application.properties", "Quarkus", "Clés, variables HEIMDALL_* et défauts")
        Component(gatewayConfig, "GatewayConfig", "Java", "Déclare les clés heimdall.* et leurs types")
        Component(exploitation, "exploitation.md", "Markdown", "Clé, variable, défaut et effet")
        Component(couverture, "Contrôle configuration", "Node.js", "Compare les deux listes de couples variable et clé")
    }

    Rel(proprietes, gatewayConfig, "Fournit les valeurs, lues par Quarkus")
    Rel(couverture, proprietes, "Relève les couples variable et clé")
    Rel(couverture, exploitation, "Relève les couples variable et clé")
    Rel(exploitant, exploitation, "Consulte")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : les couples variable et clé, du relevé au verdict

```mermaid
flowchart TD
    debut(["Relever les couples variable et clé,<br/>hors commentaires et blocs de code"]) --> vide{"Liste vide ?"}
    vide -->|Oui| echec(["Échec : le relevé ne lit rien"])
    vide -->|Non| manque{"Couple absent de la page ?"}
    manque -->|Oui| nomme(["Échec, couple nommé"])
    manque -->|Non| surplus{"Couple de la page<br/>inconnu du fichier ?"}
    surplus -->|Oui| nomme
    surplus -->|Non| conforme(["Conforme"])
```

## Confidentialité

`verify --only=privacy` lit tous les fichiers texte suivis ou non ignorés par Git, sans exclusion de dossier. Il refuse les chemins personnels, le nom de session, les clés privées et les jetons `gh?_`, `github_pat_`, `sk-`, `AKIA` et `xox?-`. Le hook d'édition des assistants refuse les mêmes formats, nom de session excepté ; les tests négatifs comparent les deux verdicts.

## Fins de ligne

`verify --only=eol` lit les fins de ligne que Git enregistre (`git ls-files --eol`), pas celles de l'arbre de travail. Il refuse un fichier texte enregistré en CRLF ou avec des fins de ligne mixtes, y compris un `.cmd` que Git extrait en CRLF. Corriger : `git add --renormalize <fichier>`, puis committer.

## Essai des défauts volontaires

Essais du 14 décembre 2026, et du 22 décembre 2026 pour « Dépendances » : une PR en brouillon par contrôle, un seul défaut chacune, fermée sans fusion.

| Défaut | Contrôle en échec | Autres contrôles | Preuve |
| --- | --- | --- | --- |
| Lien Markdown cassé | Fondations (Windows et Linux) | réussis | [PR 6](https://github.com/FTurleque/heimdall-ai-gateway/pull/6) |
| Test du banc en échec | Banc | réussis | [PR 7](https://github.com/FTurleque/heimdall-ai-gateway/pull/7) |
| Test Java en échec | Prototype | réussis | [PR 8](https://github.com/FTurleque/heimdall-ai-gateway/pull/8) |
| Valeur secrète fictive | Secrets | réussis ; SonarCloud la signale aussi | [PR 9](https://github.com/FTurleque/heimdall-ai-gateway/pull/9) |
| Dépendance vulnérable, `commons-text` 1.9 | Dépendances | réussis, SonarCloud compris | [PR 70](https://github.com/FTurleque/heimdall-ai-gateway/pull/70) |

L'analyse SonarCloud, activée sur le dépôt hors de ces workflows, commente chaque PR. Elle ne fait pas partie des contrôles exigés.

## Contrôles planifiés

- OWASP Dependency-Check échoue à partir d'un score CVSS de 7, et aussi quand sa base est absente ou ne peut pas être mise à jour. Le secret `NVD_API_KEY` est nécessaire en pratique : sans lui, la base NVD refuse les téléchargements (HTTP 429) et le travail échoue.
- GitHub suspend les workflows planifiés d'un dépôt public après 60 jours sans activité. Les relancer : `gh workflow enable planifie.yml`.
- OWASP Dependency-Check analyse la passerelle, puis le client de référence, avec la même base. Le SBOM ne porte que la passerelle ; les bibliothèques du client sont dans le [relevé des licences](../benchmarks/h42/licences.md).
- Dependabot suit les deux modules Maven dans un même groupe, pour que leurs plugins montent ensemble.
- Dependabot ne propose aucune montée de version pour LiteLLM et Portkey, figés par les mesures M0. Leurs correctifs de sécurité arrivent par les mises à jour de sécurité Dependabot, activées dans les réglages du dépôt. Il ne propose pas non plus Ollama, ni une version majeure de Java ou, pour le Compose, de Node ([images](../etude/exploitation.md#docker-compose--profil-isolé)).
- Dependabot ne propose pas de version majeure de Quarkus : elle change aussi Jackson et l'analyseur YAML. La passerelle suit une version à support long ; le passage à Quarkus 4 se prépare et se lance à la main, avant la fin du support de la 3.40, fin septembre 2027 ([annonce](https://quarkus.io/blog/quarkus-4-0-released/)).

Les rapports sont conservés 14 jours.

### Échec d'un contrôle planifié

GitHub [avertit un seul compte](https://docs.github.com/en/actions/concepts/workflows-and-actions/notifications-for-workflow-runs) : celui qui a créé le workflow, ou le dernier à avoir modifié sa ligne `cron`. Si le workflow est suspendu puis réactivé, c'est le compte qui l'a réactivé. Une exécution à la demande avertit le compte qui l'a lancée. Aucun ticket n'est ouvert.

L'avertissement dépend des réglages de ce compte : page [Notifications](https://github.com/settings/notifications), section « System », ligne « Actions ». Choisir le courriel ou le web ; « Only notify for failed workflows » limite l'envoi aux échecs. Avec « Don't notify », rien n'est envoyé.

Le compte averti :

1. Lit la dernière exécution planifiée, même sans notification : `gh run list --workflow planifie.yml --event schedule --limit 1`.
2. Ouvre le journal des travaux en échec : `gh run view <identifiant> --log-failed`. Les rapports sont joints à l'exécution.
3. Corrige la cause par une PR, sans abaisser de seuil. Une base NVD indisponible laisse l'analyse des dépendances indéterminée.
4. Relance les trois travaux sur `main` : `gh workflow run planifie.yml`.

Les résultats obtenus sont dans l'[état du projet](../project/STATUS.md).
