---
paths:
  - "prototypes/**"
---

# Prototype de passerelle (Quarkus, Java 21)

Source de vérité : [ARCH-003](../../docs/architecture/adr/ARCH-003-reprise-jusqu-a-m1.md), [ARCH-007](../../docs/architecture/adr/ARCH-007-passerelle-a-deux-operations.md), [ARCH-008](../../docs/architecture/adr/ARCH-008-isolation-des-applications.md), [contrat](../../docs/api/heimdall.yaml).

- Java 21, Quarkus 3.40.2.1, Maven. Vérifier avec `mvn -f prototypes/quarkus-gateway/pom.xml verify` sous un **JDK 21** (`java -version` d'abord) : JUnit, ArchUnit, JaCoCo, SpotBugs. Un autre JDK rend le contrôle indéterminé.
- Décomposition hexagonale légère (ARCH-007) : les règles ArchUnit sont un contrôle bloquant, pas une suggestion.
- Aucune dépendance nouvelle sans ADR ; aucune bibliothèque de client distant ; aucun appel hors boucle locale.
- Entrées non fiables bornées (taille du corps, profondeur du schéma JSON, aucune référence externe) ; champs inconnus refusés ; la demande n'accepte ni modèle, ni URL, ni fournisseur, ni identité.
- Politique et admission : chaque refus a son test. Une mutation survivante qui supprime un refus bloque la livraison (PIT, profil `mutation`).
- Erreurs normalisées (503 moteur arrêté, 502 JSON amont invalide, 504 échéance, 429 file pleine, attente dépassée ou quota épuisé), aucun nouvel essai implicite, aucune fuite de contenu dans les journaux.
- Contrat : tout changement de `docs/api/heimdall.yaml` rejoue `verify --only=openapi`, met à jour les exemples et déclenche la documentation arc42 (sections 3, 6, 8) et un ADR si le contrat change de protocole.
- Aucun code M2 (quotas, isolation par client, vectoriel) avant la fin de H-10 ; rien de M3 sans ADR accepté.
