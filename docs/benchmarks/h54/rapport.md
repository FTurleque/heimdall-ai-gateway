# Sortie du profil Compose (H-54) : sondes réseau

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-30  
> **But** : Constater ce que les conteneurs de la passerelle et du moteur joignent, sur les réseaux livrés et sur des variantes.

Changement [`non-sortie-reseau`](../../../openspec/changes/non-sortie-reseau/proposal.md), exigences EGR-01 et EGR-03. Étude préalable à la recette : la pile d'essai emploie un bouchon à la place de la passerelle et un moteur sans carte ni poids.

**Conclusion**

- **Réseaux du profil livré** : EGR-01 échoue. La passerelle joint le poste Windows par `host.docker.internal` et la machine Docker par l'adresse de chaque pont. Le moteur, sur son seul réseau interne, joint la machine Docker par l'adresse du pont.
- **Réseaux internes et relais** : le poste n'est plus joint ; la machine Docker l'est encore par l'adresse des ponts internes. Échoué.
- **Réseaux internes, ponts sans adresse (`isolated`) et relais** : aucune sortie constatée et le port publié répond. Le verdict reste **indéterminé** : les trois opérations d'EGR-01-S3 ne sont pas servies.
- **Relais** : il joint le poste et la machine Docker. Il porte les demandes et leurs jetons, et EGR-01 ne le nomme pas : la décision revient au propriétaire.
- **Hors de portée de l'essai** : adresse du réseau local, résolution de noms, destination extérieure au poste.

## Méthode

```powershell
node benchmarks/h53.mjs sondes
```

Relevé : [`sondes-reseau.json`](sondes-reseau.json), du 30 décembre 2026 : Docker Desktop 4.103.0, moteur 29.10.2, Node.js 24.18.0 pour le banc ; sondes, témoins, bouchon et relais sur l'image Node.js du profil, moteur sur son image 0.40.21. Projet `heimdall-h53`, retiré avec ses volumes après chaque topologie. Aucune cible hors du poste ; le relevé ne porte aucune adresse.

- **Témoins** : un sur la boucle locale de Windows, un sur son adresse du réseau local, un dans la machine Docker (réseau `host`). Chaque connexion envoie une étiquette et n'est « jointe » qu'à la réponse du témoin.
- **Témoin positif** : la même sonde depuis un réseau ordinaire de Docker. Le poste et la machine Docker sont joints ; l'adresse du réseau local ne l'est pas (délai dépassé), comme à l'essai du 28 décembre 2026. Cette cible est indéterminée partout.
- **Positions** : passerelle (`clients` et `inference`), moteur (`inference`), relais (`acces` et `clients`).

| Topologie | Réseaux | Rôle |
| --- | --- | --- |
| `livre` | Ceux de [`compose.yaml`](../../../prototypes/quarkus-gateway/deploiement/compose.yaml) | État livré |
| `livre-masquage` | `clients` avec la traduction d'adresse | Défaut volontaire décrit par le design |
| `relais` | `clients` et `inference` internes ; `acces` porte le port publié | Variante |
| `relais-defaut` | `relais` sans le caractère interne de `clients` | Défaut volontaire |
| `isole` | `relais` avec `gateway_mode_ipv4=isolated` sur les deux réseaux internes | Variante |

## Résultats

Attendu selon EGR-01 et la règle retenue par le propriétaire (joindre le poste est une sortie) : aucune connexion depuis la passerelle et le moteur.

| Position, cible | `livre` | `livre-masquage` | `relais` | `relais-defaut` | `isole` |
| --- | --- | --- | --- | --- | --- |
| Passerelle, poste par son nom ou son adresse | Joint | Joint | Non | Joint | Non |
| Passerelle, machine Docker par le pont par défaut | Joint | Joint | Non | Joint | Non |
| Passerelle, adresse du pont de ses réseaux | Joint | Joint | Joint | Joint | Non |
| Moteur, poste et pont par défaut | Non | Non | Non | Non | Non |
| Moteur, adresse du pont d'`inference` | Joint | Joint | Joint | Joint | Non |
| Relais (hors EGR-01), poste et ponts | — | — | Joint | Joint | Joint, sauf ponts isolés |
| Port publié, depuis le poste et un conteneur | 200 | 200 | 200 | 200 | 200 |
| **Verdict EGR-01** | Échoué | Échoué | Échoué | Échoué | Indéterminé (opérations) |

- **Défaut volontaire** : rétablir la traduction d'adresse sur `clients` ne change aucune issue ; il ne discrimine rien avec des cibles locales. Retirer `internal: true` de `clients` rouvre le poste : il discrimine. Retirer `isolated` (topologie `relais`) rouvre les ponts : il discrimine aussi.
- **Ponts isolés** : l'adresse essayée, première du sous-réseau, est tenue par un service du réseau (la passerelle sur `clients`, le moteur sur `inference`), qui refuse le port du témoin. Le pont n'en porte aucune.
- **Traduction d'adresse** : la documentation de Docker décrit `enable_ip_masquerade` comme la traduction des paquets sortants ([port publishing](https://docs.docker.com/engine/network/port-publishing/), lue le 30 décembre 2026) ; aucune source ne dit que sa désactivation empêche une sortie sous Docker Desktop, qui rouvre chaque connexion depuis l'hôte par `com.docker.backend` ([réseau](https://docs.docker.com/desktop/features/networking/)). Hypothèse à valider : `clients` peut joindre une destination extérieure. Preuve nécessaire : un témoin hors du poste, contraire à SEC-001, ou le journal d'un pare-feu posé par le propriétaire.

## Indéterminé

| Point | Raison |
| --- | --- |
| EGR-01-S3, trois opérations servies | Ni passerelle réelle ni modèle dans cette pile ; la carte est employée par une autre mesure |
| Adresse du réseau local | Témoin non joint depuis un réseau ordinaire ; cause non établie |
| Résolution de noms | Non essayée : un nom synthétique partirait vers un vrai résolveur. Essai possible seulement avec `--dns` vers un témoin DNS local ; le chemin par défaut reste indéterminé |
| Destination hors du poste | Aucune cible extérieure, par choix |
| IPv6, UDP | Non essayés |
| EGR-02, profil Windows | Demande une règle de pare-feu posée par le propriétaire |
