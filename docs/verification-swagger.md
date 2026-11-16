# Vérification fonctionnelle HTTP AtlasRH V1

Date d'exécution : 15 novembre 2026. Environnement : PostgreSQL 16 dans Docker, application Spring Boot 4.0.9 reconstruite depuis le code local, port `8080`.

## Démarrage et documentation

| Vérification | Résultat |
|---|---|
| `docker compose up -d db` | PostgreSQL healthy |
| Liquibase | OK, base à jour, 10 changesets exécutés |
| `GET /v3/api-docs` | 200 |
| `GET /swagger-ui/index.html` | 200 |
| Opérations OpenAPI | 21 |
| Opérations avec summary + description | 21/21 |
| Logs SLF4J | présents (`INFO`, `WARN`, `ERROR` selon les cas) |

## Matrice HTTP

Les requêtes de création utilisent des identifiants temporaires uniques. Les réponses de succès ont été contrôlées comme DTOs : aucune entité JPA imbriquée n'est exposée.

| US | Cas testé | Requête | Attendu | Obtenu | OK |
|---|---|---|---:|---:|:---:|
| US1 | Créer département | `POST /api/departments` | 201 | 201 | ✅ |
| US1 | Lire département | `GET /api/departments/{id}` | 200 | 200 | ✅ |
| US1 | Modifier département | `PUT /api/departments/{id}` | 200 | 200 | ✅ |
| US1 | Nom en double | `POST /api/departments` | 409 | 409 | ✅ |
| US1 | ID inconnu | `GET /api/departments/999999` | 404 | 404 | ✅ |
| US1 | Nom vide | `POST /api/departments` | 400 | 400 | ✅ |
| US1 | Supprimer département vide | `DELETE /api/departments/{id}` | 200 | 200 | ✅ |
| US1 | Supprimer département non vide | `DELETE /api/departments/2` | 409 | 409 | ✅ |
| US2 | Créer employé | `POST /api/employees` | 201 | 201 | ✅ |
| US2 | Matricule en double | `POST /api/employees` | 409 | 409 | ✅ |
| US2 | E-mail en double | `POST /api/employees` | 409 | 409 | ✅ |
| US2 | E-mail invalide | `POST /api/employees` | 400 | 400 | ✅ |
| US2 | Manager égal à soi-même | `PUT /api/employees/{id}` | 400 | 400 | ✅ |
| US2 | Département inconnu | `POST /api/employees` | 404 | 404 | ✅ |
| US2 | Modifier et lire | `PUT/GET /api/employees/{id}` | 200 | 200 | ✅ |
| US2 | Recherche + pagination + tri | `GET /api/employees?search=Test&departmentId=2&page=0&size=1&sort=lastName,asc` | 200 | 200 | ✅ |
| US2 | Équipe d'un manager | `GET /api/employees/2/team?page=0&size=20&sort=lastName,asc` | 200 | 200 | ✅ |
| US3 | Créer CDI | `POST /api/employees/{employeeId}/contracts` | 201 | 201 | ✅ |
| US3 | CDD/STAGE sans date de fin | `POST /api/employees/2/contracts` | 400 | 400 | ✅ |
| US3 | Second contrat en cours | `POST /api/employees/{employeeId}/contracts` | 409 | 409 | ✅ |
| US3 | Terminer contrat en cours | `PUT /api/contracts/{contractId}/terminate` | 200 | 200 | ✅ |
| US3 | Terminer contrat déjà terminé | `PUT /api/contracts/{contractId}/terminate` | 409 | 409 | ✅ |
| US3 | Historique contrats | `GET /api/employees/{employeeId}/contracts` | 200 | 200 | ✅ |
| US4 | Demandes EN_ATTENTE de l'équipe | `GET /api/leave-requests/team/pending` avec `X-Employee-Id: 2` | 200 | 200 | ✅ |
| US4 | Équipe étrangère exclue | même requête avec `X-Employee-Id: 1` | 200, sans équipe IT | 200, isolée | ✅ |
| US4 | Approuver avec commentaire | `PATCH /api/leave-requests/{id}/approve` | 200 | 200 | ✅ |
| US4 | Refuser avec commentaire | `PATCH /api/leave-requests/{id}/reject` | 200 | 200 | ✅ |
| US4 | Refuser sans commentaire | `PATCH /api/leave-requests/{id}/reject` `{}` | 400 | 400 | ✅ |
| US4 | Décider une demande traitée | seconde décision sur la même demande | 409 | 409 | ✅ |
| US5 | Créer demande | `POST /api/leave-requests` | 201 | 201 | ✅ |
| US5 | Fin avant début | `POST /api/leave-requests` | 400 | 400 | ✅ |
| US5 | Chevauchement | `POST /api/leave-requests` | 409 | 409 | ✅ |
| US5 | Période week-end uniquement | `POST /api/leave-requests` du samedi au dimanche | 400 | 400 | ✅ |
| US5 | Dates comprises, week-ends exclus | demande du lundi au vendredi | 5 jours | 5 jours | ✅ |
| US5 | Dépassement du solde exceptionnel | demande de 4 jours, solde annuel 3 | 409 | 409 | ✅ |
| US5 | Filtre EN_ATTENTE | `GET /api/leave-requests/me?status=EN_ATTENTE` | 200 | 200 | ✅ |
| US5 | Filtre APPROUVEE | `GET /api/leave-requests/me?status=APPROUVEE` | 200 | 200 | ✅ |
| US5 | Filtre REFUSEE | `GET /api/leave-requests/me?status=REFUSEE` | 200 | 200 | ✅ |
| US5 | Filtre ANNULEE | `GET /api/leave-requests/me?status=ANNULEE` | 200 | 200 | ✅ |
| US5 | Annuler demande EN_ATTENTE | `PATCH /api/leave-requests/{id}/cancel` propriétaire | 200 | 200 | ✅ |
| US5 | Annuler demande approuvée | même endpoint | 409 | 409 | ✅ |
| US5 | Annuler par un autre employé | même endpoint, autre en-tête | 409 | 409 | ✅ |
| US6 | Solde avant approbation | `GET /api/leave-balances/me` | annuel 18/18 | 18/18 | ✅ |
| US6 | Solde après approbation de 5 jours | même endpoint | annuel 5 utilisés, 13 restants | 5 utilisés, 13 restants | ✅ |
| US6 | Solde exceptionnel | même endpoint | 3/3 | 3/3 | ✅ |
| US6 | Ancienneté | `GET /api/employees/me/seniority` | 6 ans, 10 mois | 6 ans, 10 mois | ✅ |
| Transverse | ID département inexistant | `GET /api/departments/999998` | 404 | 404 | ✅ |
| Transverse | ID employé inexistant | `GET /api/employees/999998` | 404 | 404 | ✅ |
| Transverse | JSON invalide | `POST /api/departments` avec `{bad-json` | 400 | 400 | ✅ |
| Transverse | Format d'erreur | erreurs 400/404/409 | homogène | homogène | ✅ |

## Anomalies et corrections

Une anomalie de documentation a été trouvée et corrigée :

- Avant : `EmployeeController.getMySeniority` avait uniquement un `summary` OpenAPI.
- Après : ajout d'une `description` précisant l'en-tête `X-Employee-Id` et le retour en années/mois.
- Vérification après reconstruction : 21 opérations OpenAPI, 21 avec summary et description.

Aucun bug métier n'a été reproduit après reconstruction de l'image Docker depuis le code local.

## Nettoyage

Les données de vérification ont été supprimées après les tests : employés temporaires, contrats, demandes de congé et départements `SwaggerDept-*`/`SwaggerProbe`. La base de démonstration est conservée.

## Limites restantes

La démonstration interactive de Swagger UI peut encore être faite manuellement pour visualiser les schémas et essayer les exemples directement dans l'interface. La vérification HTTP automatisée a déjà couvert les codes, les corps JSON, les en-têtes et les règles métier listées.
