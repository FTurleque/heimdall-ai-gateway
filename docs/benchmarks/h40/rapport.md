# Remplacement d'un jeton rejoué (H-40)

> **Version** : 1.0.1  
> **LastUpdate** : 2026-12-25  
> **But** : Rejouer la procédure de remplacement d'un jeton pendant qu'une application envoie des demandes, et relever leurs issues.

Changement [`rotation-des-jetons`](../../../openspec/changes/archive/2026-12-25-rotation-des-jetons/proposal.md), décision [ARCH-010](../../architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md). Procédure : [remplacer le jeton d'une application](../../etude/exploitation.md#remplacer-le-jeton-dune-application). Données : [`remplacement.json`](remplacement.json) (issues, compteurs et durées seulement).

**Conclusion** : avec une application d'essai et un **moteur simulé**, aucun 401 pendant le remplacement. L'ancien jeton est refusé après son retrait, sans inférence. Avec un moteur réel ou une application réelle : **indéterminé**.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h40.mjs
```

- **Passerelle** : jar du prototype, son empreinte est dans les données ; réglages livrés, sauf un quota de 100 000 par heure pour les deux applications. Les jetons sont lus dans un fichier de clients désigné par `QUARKUS_CONFIG_LOCATIONS`.
- **Moteur** : simulé, celui du banc, en boucle locale, délai fixe de 20 ms. Ni Ollama ni GPU.
- **Application d'essai** : un résumé après l'autre, 50 ms de pause, du premier au dernier temps, sans attendre le retour de la passerelle. Son jeton est un réglage que le script change au deuxième temps.
- **Application voisine** : même rythme, jeton constant.
- **Temps** : chaque changement est suivi de 3 s d'envois. Ajouter et retirer passent par le fichier des clients et un redémarrage de la passerelle.
- **Contrôle final** : cinq demandes avec l'ancien jeton.

Le script échoue si une issue autre qu'un succès ou une indisponibilité de redémarrage apparaît. Jetons et textes sont fictifs. Poste Windows, Node 24.18.0 ; d'autres services y tournent.

## Relevé

| Temps | Application d'essai : servies | Passerelle arrêtée | 401 | Voisine : servies | Passerelle arrêtée | 401 | Rang au journal de l'application d'essai |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Départ, un jeton | 27 | 0 | 0 | 27 | 0 | 0 | courant 27 |
| 1. Ajouter, redémarrer | 28 | 29 | 0 | 28 | 29 | 0 | courant 28 |
| 2. Basculer l'application | 27 | 0 | 0 | 28 | 0 | 0 | suivant 27 |
| 3. Retirer, redémarrer | 28 | 27 | 0 | 27 | 27 | 0 | courant 28 |

« Passerelle arrêtée » compte les connexions refusées ou coupées (`ECONNREFUSED`, `ECONNRESET`). Le redémarrage, de l'arrêt à l'état prêt, dure 2,3 s à chaque fois ; sur un moteur réel, le chargement du modèle peut s'y ajouter.

Le journal de la passerelle couvre les temps 1 et 2 : les données y cumulent 28 lignes `token=current` et 27 lignes `token=next`. Après le retrait, le jeton conservé s'écrit `token=current`.

| Ancien jeton, après son retrait | Valeur |
| --- | --- |
| Demandes | 5 |
| 401 `UNAUTHENTICATED` | 5 |
| Inférences reçues par le moteur simulé | 0 |

## Limites

- **Moteur réel** : indéterminé. L'autorisation précède tout appel au moteur ; seule la durée du redémarrage en dépend.
- **Application réelle** : aucune n'a changé de jeton. Une application qui lit son réglage au démarrage redémarre au deuxième temps, ce que l'essai ne joue pas.
- **Compose** : non essayé ; la recréation du conteneur y remplace le redémarrage.
- **Vecteurs et générations** : non joués ici. Les trois opérations autorisent par le même bloc ; [`ClientIsolationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java) montre le quota commun aux résumés et aux vecteurs avec les deux jetons.
