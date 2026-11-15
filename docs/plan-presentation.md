# Démo 15 minutes

1. (0–2 min) Rappeler l’architecture et les règles métier prioritaires.
2. (2–5 min) Lancer `mvn test` et montrer les tests service, MVC et repository.
3. (5–8 min) Montrer un scénario `@SpringBootTest` : employé → congé → approbation → solde.
4. (8–10 min) Lancer `mvn verify`, ouvrir `target/site/jacoco/index.html`, expliquer ligne/branche et seuil.
5. (10–13 min) Démarrer SonarQube, lancer l’analyse, montrer Quality Gate et les issues.
6. (13–15 min) Présenter les anomalies corrigées et répondre aux questions.

Questions probables : pourquoi Mockito pour les unitaires ? Pour isoler la règle ; pourquoi `@SpringBootTest` ? Pour tester le câblage réel ; pourquoi une base test ? Pour ne jamais modifier les données de développement ; pourquoi exclure DTO/entités ? Ce sont des structures déclaratives, exclusion limitée et documentée.
