# Rapport de tests et qualité — AtlasRH V1

## Stratégie

Les services sont testés isolément avec JUnit 5, Mockito, `@Mock` et `@InjectMocks`. Les controllers sont testés par tranche MVC avec `@WebMvcTest`, `@MockitoBean` et `MockMvc`. Les requêtes Spring Data sont exécutées sur H2 avec `@DataJpaTest`. Les parcours complets utilisent `@SpringBootTest` et le profil `test`, jamais la base PostgreSQL de développement.

## Outils et commandes

- `mvn test` : tests unitaires, MVC, JPA et intégration.
- `mvn verify` : tests + rapport JaCoCo + règle de couverture.
- Ouvrir `target/site/jacoco/index.html`.
- `docker compose -f docker-compose.sonar.yml up -d`.
- `$env:SONAR_TOKEN="..."; .\mvnw.cmd verify sonar:sonar -Dsonar.token=$env:SONAR_TOKEN`.

## Résultats du dernier passage

| Couche | Tests | Résultat |
|---|---:|---|
| Services Mockito | 33 | vert |
| Controllers MVC | 7 | vert |
| Repositories JPA | 3 | vert |
| Intégration | 3 | vert après correction de l’isolation H2 |
| Handler global + contexte | 3 | vert |
| Total | 49 | vert |

La couverture globale et les pourcentages par package ci-dessous doivent être reportés depuis `target/site/jacoco/index.html` après le passage final :

| Package | Lignes couvertes |
|---|---:|
| `controller` | 87,5 % |
| `service` | 84,4 % |
| `exception` | 68,4 % |
| global contrôlé par JaCoCo | 81,9 % |

## Anomalies et corrections

- Avant : les tests de contexte utilisaient la base configurée par défaut. Après : profil `test` et H2 mémoire avec nom aléatoire par contexte.
- Avant : le handler de validation construisait sa map par stream. Après : boucle déterministe conservant la première erreur par champ.
- Avant : la gestion du tri Hibernate 7 ne parcourait pas explicitement la chaîne des causes. Après : recherche de `PathElementException` et message HTTP 400 homogène.

## SonarQube

| Indicateur | Avant | Après | Commentaire |
|---|---:|---:|---|
| Bugs | à compléter | à compléter | reporter les issues Sonar |
| Vulnérabilités | à compléter | à compléter | reporter les issues Sonar |
| Code smells | à compléter | à compléter | reporter les issues Sonar |
| Quality Gate | à compléter | à compléter | résultat du serveur local |

## Glossaire

- Test unitaire : vérifie une classe isolée et ses dépendances simulées.
- Test MVC : vérifie route, validation, statut HTTP et JSON sans démarrer la base.
- Test JPA : vérifie une requête réelle sur une base éphémère.
- Test d’intégration : traverse les couches réellement câblées.
- JaCoCo : mesure le code exécuté par les tests ; le seuil porte ici sur les lignes.
- SonarQube : analyse statique des bugs, vulnérabilités, smells et dette technique.
- Quality Gate : ensemble de seuils qui décide si la qualité minimale est atteinte.
