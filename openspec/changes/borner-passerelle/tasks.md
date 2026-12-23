# Tasks

## 1. Préalable

- [x] 1.1 H-25 — Rédiger un nouvel ADR (préfixe ARCH) au statut « Proposé » : réévaluation d'ARCH-004 à deux opérations et cinq paquets (AUD-ARC-10). Preuve : [ARCH-007](../../../docs/architecture/adr/ARCH-007-passerelle-a-deux-operations.md), [index](../../../docs/architecture/arc42/09-decisions.md)
- [x] 1.2 H-25 — **(manuelle, propriétaire)** Accepter ou rejeter l'ADR de réévaluation (AUD-ARC-10). Dépend de : 1.1. Preuve : [ARCH-007](../../../docs/architecture/adr/ARCH-007-passerelle-a-deux-operations.md), accepté le 23 décembre 2026 ; il remplace ARCH-004

## 2. Remaniement sans changement de comportement

- [ ] 2.1 H-25 — Renommer `SummaryFailure` en `GatewayFailure` (AUD-ARC-04). Dépend de : 1.2 et H-21. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify`
- [ ] 2.2 H-25 — Factoriser la réception d'une demande et la lecture JSON bornée des deux ressources (AUD-ARC-05). Dépend de : 2.1. Fin : tests de contrat inchangés, mêmes lignes de journal. Preuve : `mvn verify`
- [ ] 2.3 H-25 — Comparer les bornes de `rest` à celles de `docs/api/heimdall.yaml` par un test (AUD-ARC-05). Dépend de : 2.2. Preuve : test qui échoue sur une borne modifiée

## 3. Bornes de lecture

- [ ] 3.1 H-25 — Abaisser la limite du serveur à 262 144 octets (ENT-01, AUD-SEC-11). Preuve : tests de contrat à la borne et au-delà
- [ ] 3.2 H-25 — Mesurer la réception d'un lot maximal, puis fixer les délais de lecture et d'inactivité (ENT-02, AUD-SEC-11). Preuve : test du client interrompu, mesure dans `docs/benchmarks/`
- [ ] 3.3 H-25 — Inscrire au registre des risques l'absence de limitation du débit, acceptée en boucle locale, et mettre à jour D-06 (AUD-SEC-11). Preuve : `docs/architecture/risks/register.md`

## 4. Coût d'un lot vectoriel

- [ ] 4.1 H-25 — Prouver le 504 sans position et la place rendue (VEC-06, AUD-PER-02). Preuve : `EmbedUseCaseTest`, `VectorContractTest`
- [ ] 4.2 H-25 — Décrire dans `docs/api/heimdall.yaml` le 504 pendant la recherche de position et les nouveaux seuils de 413 (VEC-06, ENT-01, AUD-PER-02). Preuve : `verify --only=openapi`
- [ ] 4.3 H-25 — Publier dans le contrat et `docs/etude/integration.md` le profil qualifié pour les vecteurs, avec un lien vers la décision du 18 décembre 2026 (AUD-PER-01). Preuve : pages mises à jour

## 5. Clôture

- [ ] 5.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : ENT-01, ENT-02 et VEC-06 ont un statut et une preuve. Preuve : `verify --only=traceability`
- [ ] 5.2 Reporter les informations durables dans les chapitres arc42 05, 06 et 08. Preuve : pages mises à jour, `verify --only=mermaid,links`
- [ ] 5.3 Exécuter `scripts/foundation/verify` et `mvn verify -Pmutation`. Fin : sortie 0

## Workflow follow-up

- Archiver après `contrat-vectoriel`, revue et décision du propriétaire.
