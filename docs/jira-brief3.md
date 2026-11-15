# Jira — Sprint 3 / Brief 3 — Tests et qualité

## Partie 1 — Tests unitaires et web (T1–T3)

**User story.** En tant que développeur AtlasRH, je veux tester services, controllers et repositories afin de détecter les régressions avant intégration.

**Critères d’acceptation :** règles métier couvertes en succès/erreur, codes HTTP 200/201/400/404/409 vérifiés, validation JSON vérifiée, requêtes paginées/triées testées, tests isolés et aucun test désactivé.

**Tâches :** T1 services JUnit/Mockito ; T2 controllers `@WebMvcTest`/`MockMvc` ; T3 repositories `@DataJpaTest`.

## Partie 2 — Intégration (T4)

**User story.** En tant que responsable technique, je veux valider des parcours complets sur une base dédiée afin de prouver que les couches collaborent correctement.

**Critères d’acceptation :** au moins trois scénarios controller → service → repository → base, profil `test`, données isolées, création/approbation, conflit de suppression et erreur de doublon vérifiés.

**Tâche :** T4 scénarios `@SpringBootTest` + `MockMvc`; bonus Testcontainers PostgreSQL et paramétrage des jours ouvrés.

## Partie 3 — Qualité et restitution (T5–T7)

**User story.** En tant que direction technique, je veux mesurer la couverture et la qualité statique afin de décider de la préproduction sur des indicateurs objectifs.

**Critères d’acceptation :** JaCoCo génère le HTML, seuil global de 80 %, SonarQube est configurable localement avec token hors dépôt, rapport et plan de démonstration livrés.

**Tâches :** T5 JaCoCo ; T6 SonarQube et corrections ; T7 rapport, README et présentation.
