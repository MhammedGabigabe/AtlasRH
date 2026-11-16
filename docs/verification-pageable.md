# Vérification pagination, tri et filtres

Date : 16 novembre 2026. Environnement : Windows/PowerShell, PostgreSQL 16 via
`docker compose`, application Spring Boot 4.0.9 sur le port 8080.

## Périmètre

Les six opérations qui reçoivent un `Pageable` sont :

| Endpoint | Filtres |
|---|---|
| `GET /api/employees` | `search`, `departmentId` |
| `GET /api/employees/{id}/team` | aucun |
| `GET /api/departments` | aucun |
| `GET /api/leave-requests/me` | `status` |
| `GET /api/leave-requests/team/pending` | aucun |

Le dernier groupe contient deux méthodes paginées (`/me` et `/team/pending`) ;
il y a donc six paramètres `Pageable` dans les contrôleurs.

## Reproduction et cause racine

Avant correction, springdoc décrivait `Pageable` comme un unique paramètre
d'objet `pageable`, dont le schéma contenait notamment `sort: ["string"]`.
La requête Swagger correspondante, par exemple
`?pageable={"page":0,"size":3,"sort":["string"]}`, était ignorée par le
résolveur Spring Data : la réponse utilisait les valeurs par défaut (`size=10`)
au lieu de la pagination demandée.

La cause racine était l'absence de `org.springdoc.core.annotations.ParameterObject`
sur les paramètres `Pageable`. La version `springdoc-openapi-starter-webmvc-ui`
`3.0.3` est conservée : elle est compatible avec Spring Boot `4.0.9` et ne
nécessitait pas de changement de version.

Après correction, `/v3/api-docs` expose séparément `page`, `size` et `sort` pour
chaque opération paginée. Un tri inconnu est aussi converti en `400` par le
handler global existant (`PropertyReferenceException` et
`PathElementException`), au lieu de remonter en `500`.

## Vérifications HTTP

Base et application : `docker compose up -d db`, puis
`docker compose up -d --build app`. La valeur par défaut de
`src/main/resources/application.yaml` est `jdbc:postgresql://localhost:5433/atlasrh`,
conforme au mapping Docker `5433:5432`.

| Endpoint | Requête | Résultat attendu | Résultat obtenu | OK/KO |
|---|---|---|---|:---:|
| employés | `GET /api/employees?pageable={...}` (ancienne forme Swagger) | paramètres appliqués | `200`, mais `size=10` : forme ignorée avant correctif | KO avant |
| employés | `GET /api/employees?page=0&size=3&sort=lastName,asc` | 3 éléments, total et pages cohérents | `200`, `3/11`, `4 pages`, ordre `Benali, Berrada, Chraibi` | OK |
| employés | `GET /api/employees?page=1&size=3&sort=lastName,asc` | page suivante | `200`, page `1`, 3 éléments, `11` au total | OK |
| employés | `GET /api/employees?page=0&size=3&sort=lastName,desc` | ordre inverse | `200`, ordre commençant `string, Tazi, Ouazzani` | OK |
| employés | `GET /api/employees?search=Nadia&page=0&size=3&sort=lastName,asc` | recherche paginée | `200`, 1 résultat (`Chraibi`) | OK |
| employés | `GET /api/employees?departmentId=1&page=0&size=3&sort=lastName,asc` | filtre département + pagination | `200`, 3 éléments, `6` au total, `2 pages` | OK |
| équipe manager | `GET /api/employees/2/team?page=0&size=3&sort=lastName,asc` | équipe paginée | `200`, 2 éléments, `1 page` | OK |
| départements | `GET /api/departments?page=0&size=3&sort=name,asc` | 3 éléments | `200`, 3 éléments, `4` au total, `2 pages` | OK |
| mes congés | `GET /api/leave-requests/me?page=0&size=3&sort=startDate,asc` avec `X-Employee-Id: 2` | pagination appliquée | `200`, `size=3`, base de vérification sans demande pour cet employé (`total=0`) | OK |
| mes congés filtrés | `GET /api/leave-requests/me?status=EN_ATTENTE&page=0&size=3&sort=startDate,desc` avec `X-Employee-Id: 2` | statut + pagination | `200`, `size=3`, `total=0` dans la base courante | OK |
| équipe congés | `GET /api/leave-requests/team/pending?page=0&size=3&sort=startDate,desc` avec `X-Employee-Id: 2` | demandes en attente paginées | `200`, `size=3`, `total=0` dans la base courante | OK |
| tous les paginés | `sort=doesNotExist,asc` | erreur métier propre | `400`, `Le champ de tri 'doesNotExist' n'existe pas.` | OK |

Dans la documentation finale, les paramètres OpenAPI observés sont :

```text
/api/employees                   : search, departmentId, page, size, sort
/api/employees/{id}/team         : id, page, size, sort
/api/departments                 : page, size, sort
/api/leave-requests/me           : X-Employee-Id, status, page, size, sort
/api/leave-requests/team/pending : X-Employee-Id, page, size, sort
```

## Fichiers modifiés

| Fichier | Avant | Après |
|---|---|---|
| `src/main/java/ma/atlasrh/controller/EmployeeController.java` | `Pageable` seul sur recherche et équipe | `@ParameterObject @PageableDefault Pageable` sur les deux méthodes |
| `src/main/java/ma/atlasrh/controller/LeaveRequestController.java` | `Pageable` avec défaut startDate DESC | `@ParameterObject` ajouté aux deux paramètres |
| `src/main/java/ma/atlasrh/controller/DepartmentController.java` | `Pageable` avec défaut name | `@ParameterObject` ajouté |
| `src/test/java/ma/atlasrh/controller/EmployeeControllerTest.java` | pas de test MockMvc pageable | Given/When/Then pour le binding page/size/sort |
| `src/main/resources/application.yaml` | défaut PostgreSQL `localhost:5432` | défaut `localhost:5433` pour Docker (modification déjà présente) |
| `docs/verification-pageable.md` | absent | ce rapport |

## Tests automatisés

Les tests repository `@DataJpaTest` couvrent la recherche par nom, le filtre
département, la pagination et le tri ; les tests MockMvc couvrent désormais le
binding des paramètres séparés. Le tri invalide est vérifié par appel HTTP réel
dans la matrice ci-dessus, car sa validation se produit au niveau du repository.

```text
mvn verify : BUILD SUCCESS, 50 tests, 0 failure, 0 error ; JaCoCo contrôlé à
85,56 % sur le périmètre couvert par la règle (seuil 80 %).
```

## Autres anomalies trouvées

- Le défaut de connexion PostgreSQL était `localhost:5432`, incompatible avec
  le port publié par `docker-compose.yml` ; il a été corrigé en `5433`.
- `EmployeeController.getMySeniority` avait uniquement un résumé OpenAPI dans
  les modifications existantes ; sa description a été conservée.
- Aucun changement de logique métier ni de version springdoc n'est nécessaire.
