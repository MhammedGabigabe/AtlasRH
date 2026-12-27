# AtlasRH

[![Java 17](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)](https://www.oracle.com/java/technologies/javase/jdk17-archive-downloads.html)
[![Spring Boot 4.0.9](https://img.shields.io/badge/Spring%20Boot-4.0.9-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-supported-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)

AtlasRH est une API REST de gestion des ressources humaines développée dans le cadre de la formation YouCode – UM6P. Elle permet de gérer les départements, les employés, leurs contrats de travail ainsi que le workflow des demandes de congé.

Le projet utilise le package principal ~~~ma.atlasrh~~~ et expose une API documentée avec OpenAPI/Swagger.

## Fonctionnalités

Les fonctionnalités actuellement implémentées sont les suivantes :

- gestion des départements : création, modification, consultation, pagination et suppression d’un département vide ;
- gestion des employés : création, modification, consultation, recherche paginée, consultation de l’équipe d’un manager et calcul dynamique de l’ancienneté ;
- gestion des contrats : création, consultation de l’historique et terminaison d’un contrat ;
- création d’une demande de congé avec calcul des jours ouvrés, contrôle du chevauchement et du solde disponible ;
- consultation paginée des demandes de congé de l’employé identifié, avec filtre optionnel par statut ;
- consultation des demandes ~~~EN_ATTENTE~~~ des employés d’une équipe par son manager ;
- annulation d’une demande en attente par son propriétaire ;
- approbation ou refus d’une demande en attente par le manager responsable ;
- consultation du solde calculé pour chaque type de congé ;
- gestion centralisée des erreurs et validation des données entrantes.

Spring Security authentifie les requêtes protégées avec un JWT. Les services utilisent l’identité du contexte de sécurité. Voir les [règles d’accès par rôle](#règles-daccès-par-rôle).

## Technologies utilisées

- Java 17 ;
- Spring Boot 4.0.9 ;
- Spring MVC ;
- Spring Data JPA et Hibernate ;
- PostgreSQL 16 ;
- Liquibase pour la gestion du schéma et des données de démonstration ;
- MapStruct 1.6.3 pour le mapping Entity/DTO ;
- Bean Validation ;
- Springdoc OpenAPI / Swagger UI ;
- Maven ;
- Docker et Docker Compose.

## Architecture

L’application suit une architecture en couches organisée dans ~~~ma.atlasrh~~~ :

| Package | Responsabilité |
| --- | --- |
| ~~~controller~~~ | Exposition des endpoints REST et délégation aux services |
| ~~~dto.request~~~ | Objets de requête validés |
| ~~~dto.response~~~ | Objets retournés par l’API |
| ~~~entity~~~ | Entités persistées par JPA |
| ~~~enums~~~ | Statuts et types métier |
| ~~~mapper~~~ | Conversion entre entités et DTO avec MapStruct |
| ~~~repository~~~ | Accès aux données avec Spring Data JPA |
| ~~~service~~~ | Règles métier et transactions |
| ~~~exception~~~ | Exceptions métier et gestionnaire global des erreurs |
| ~~~config~~~ | Configuration OpenAPI et Spring Security |
| `security` | Émission et validation des JWT, gestion des erreurs d’authentification |

Les contrôleurs ne retournent pas directement les entités JPA : les réponses sont exposées au moyen de DTO.

## Modèle de données

Le schéma Liquibase crée les principales tables suivantes :

- ~~~department~~~ : département de l’entreprise ;
- ~~~employee~~~ : employé, rattaché à un département et pouvant avoir un manager qui est lui-même un employé ;
- ~~~contract~~~ : contrat associé à un employé, avec type, période, salaire et statut ;
- ~~~leave_type~~~ : type de congé et nombre de jours autorisés par an ;
- ~~~leave_request~~~ : demande associée à un employé et à un type de congé, avec période, nombre de jours, statut et commentaire du manager.

Les relations principales sont les suivantes :

~~~text
Department 1 ──── * Employee
Employee   1 ──── * Contract
Employee   1 ──── * LeaveRequest
LeaveType  1 ──── * LeaveRequest
Employee   1 ──── * Employee (manager)
~~~

Le schéma et les données de démonstration sont définis dans ~~~src/main/resources/db/changelog~~~.

## Prérequis

Pour un lancement local avec Maven :

- Java 17 ou supérieur ;
- PostgreSQL accessible sur ~~~localhost:5432~~~ ;
- une base ~~~atlasrh~~~ ;
- un utilisateur PostgreSQL ~~~atlasrh~~~ avec le mot de passe ~~~atlasrh~~~, ou des paramètres adaptés via variables d’environnement.

Pour un lancement avec Docker, seul Docker Desktop ou Docker Engine avec Docker Compose est nécessaire.

## Installation et configuration

Cloner le projet puis se placer à sa racine :

~~~bash
git clone <URL_DU_DEPOT>
cd atlasrh
~~~

### Clé et durée de validité des JWT

Définir ces variables dans le processus qui démarre l’application. Docker Compose les transmet au service `app`.

| Variable | Valeur attendue |
| --- | --- |
| `JWT_SECRET_BASE64` | Obligatoire. Clé aléatoire d’au moins 32 octets encodée en Base64. Le démarrage échoue si la clé manque, est mal encodée ou trop courte. |
| `JWT_TTL` | Durée de validité en secondes entières positives, avec une unité, par exemple `900s` ou `15m`. Par défaut `15m`. |

Pour une session de développement, générer une clé dans le terminal qui lancera Maven ou Docker Compose.

~~~powershell
$key = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($key)
$rng.Dispose()
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($key)
~~~

Sous Bash avec OpenSSL, utiliser `export JWT_SECRET_BASE64="$(openssl rand -base64 32)"`.
En déploiement, injecter la clé depuis un gestionnaire de secrets. Les instances d’un même environnement doivent partager la même clé. Son remplacement invalide les jetons existants. Ne jamais versionner ni journaliser la clé ou les jetons.

### Base de données

La configuration par défaut est définie dans ~~~src/main/resources/application.yaml~~~ :

~~~text
DB_URL=jdbc:postgresql://localhost:5432/atlasrh
DB_USER=atlasrh
DB_PASSWORD=atlasrh
~~~

Ces valeurs peuvent être remplacées sans modifier le code :

~~~bash
DB_URL=jdbc:postgresql://localhost:5432/atlasrh \
DB_USER=mon_utilisateur \
DB_PASSWORD=mon_mot_de_passe \
./mvnw spring-boot:run
~~~

Liquibase applique automatiquement le changelog configuré au démarrage. Hibernate est configuré avec ~~~ddl-auto: validate~~~ : la structure de la base est donc gérée par Liquibase.

## Lancement

### Avec Maven et PostgreSQL local

Compiler le projet :

~~~bash
./mvnw clean package
~~~

Lancer l’application :

~~~bash
./mvnw spring-boot:run
~~~

Sous Windows, les commandes équivalentes utilisent ~~~mvnw.cmd~~~ :

~~~powershell
.\mvnw.cmd clean package
.\mvnw.cmd spring-boot:run
~~~

L’API est disponible sur http://localhost:8081.

### Avec Docker Compose


Docker Compose permet de démarrer PostgreSQL et l'application AtlasRH.

**1. Préparer les variables d'environnement**

Copier le fichier d'exemple :

```powershell
Copy-Item .env.example .env
```

Modifier ensuite le fichier `.env` pour définir les paramètres locaux, notamment le mot de passe PostgreSQL.

Le fichier `.env` contient des informations sensibles. Il ne doit jamais être ajouté au dépôt Git.

**2. Vérifier la configuration**

```powershell
docker compose config --quiet
```

**3. Construire et démarrer les services**

```powershell
docker compose up -d --build
```

**4. Vérifier l'état des conteneurs**

```powershell
docker compose ps
```

**5. Consulter les logs**

```powershell
docker compose logs -f app
docker compose logs -f db
```

**6. Tester l'accès à l'API**

```powershell
curl.exe -i http://localhost:8081/api/departments
```

Une réponse HTTP 401 peut indiquer que l'application est accessible, mais que la requête nécessite une authentification.

**7. Arrêter les services**

```powershell
docker compose down
```

Les données PostgreSQL sont conservées dans le volume Docker `atlasrh-db-data`. L'arrêt des services avec `docker compose down` ne supprime pas ce volume.
## Documentation API

Après le démarrage de l’application :

- Swagger UI : [http://localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html)
- Spécification OpenAPI JSON : [http://localhost:8081/v3/api-docs](http://localhost:8081/v3/api-docs)

## Endpoints REST

### Authentification

Les routes `/api/auth/**`, Swagger, les spécifications OpenAPI et `/error` restent publiques. Pour les autres routes, envoyer le jeton à chaque requête via HTTPS.

~~~http
GET /api/leave-balances/me HTTP/1.1
Authorization: Bearer <jeton>
~~~

`POST /api/auth/register` crée un compte `EMPLOYEE`. Après vérification de l’adresse e-mail et du mot de passe, `POST /api/auth/login` renvoie le JWT dans le champ `token`.

`JwtService` signe en HS256 et implémente le `JwtDecoder` du filtre Bearer de Spring Security. Le jeton contient l’identifiant employé dans `sub`, le rôle unique dans `role`, les dates `iat` et `exp`, l’émetteur `iss=atlasrh` et le destinataire `aud=atlasrh-api`. Spring convertit le rôle en autorité `ROLE_<rôle>`.

### Règles d’accès par rôle

Toutes les routes du tableau commencent par `/api`. L’identité de la personne connectée provient du JWT validé. Un identifiant dans le chemin désigne la ressource à contrôler. L’en-tête `X-Employee-Id` et les identifiants envoyés pour tenter de changer d’utilisateur sont ignorés.

| Opération | EMPLOYEE | MANAGER | RH |
| --- | --- | --- | --- |
| `GET /employees/{id}` | Sa fiche | Sa fiche et ses collaborateurs directs | Toutes les fiches |
| `GET /employees` | Interdit | Collaborateurs directs | Tous les employés |
| `GET /employees/me/team` | Interdit | Équipe directe | Équipe directe |
| `POST /employees` | Interdit | Interdit | Autorisé |
| `PUT /employees/me` | Son profil | Son profil | Son profil |
| `GET /employees/me/seniority` et `GET /leave-balances/me` | Soi | Soi | Soi |
| `POST /leave-requests` et `GET /leave-requests/me` | Ses demandes | Ses demandes | Ses demandes |
| `PATCH /leave-requests/{id}/cancel` | Ses demandes en attente | Ses demandes en attente | Ses demandes en attente |
| `GET /leave-requests/team/pending` | Interdit | Équipe directe | Équipe directe |
| `PATCH /leave-requests/{id}/approve` et `/reject` | Interdit | Demandes en attente de son équipe directe | Interdit |
| Création, historique et fin de contrat | Interdit | Interdit | Autorisé |
| Départements | Interdit | Interdit | Interdit |

Le rôle technique `ADMIN` conserve l’accès exclusif aux départements. Il ne donne aucun droit supplémentaire sur les fiches, contrats ou congés.

L’équipe directe comprend les personnes dont le `manager_id` en base correspond à l’identifiant connecté. Partager un département ou superviser le responsable d’une personne ne suffit pas. Le filtre s’applique avant le calcul du nombre de résultats et la pagination. Une réaffectation change les droits du manager dès la requête suivante, même avec un JWT émis avant le changement.

La mise à jour du profil accepte uniquement le nom, le prénom et l’adresse e-mail. Un manager ne peut ni modifier le profil d’un collaborateur, ni annuler sa demande, ni approuver sa propre demande. Les anciens chemins `PUT /api/employees/{id}` et `GET /api/employees/{id}/team` avec identifiant numérique renvoient 403 pour un utilisateur connecté. Utiliser les routes `/me` du tableau.

| Réponse | Situation |
| --- | --- |
| `401 Unauthorized` | Jeton absent ou invalide sur une route protégée |
| `403 Forbidden` | Rôle insuffisant, fiche hors périmètre ou demande appartenant à un tiers non autorisé |
| `404 Not Found` | Ressource introuvable lors de la recherche par identifiant |
| `409 Conflict` | Utilisateur habilité, mais opération incompatible avec le statut de la demande |

Pour vérifier ces règles sur H2 avec des JWT signés, exécuter `./mvnw -Dtest=TeamAccessIntegrationTest test` ou `.\mvnw.cmd -Dtest=TeamAccessIntegrationTest test` sous Windows.

### Départements

| Méthode | Route | Description |
| --- | --- | --- |
| ~~~POST~~~ | ~~~/api/departments~~~ | Créer un département |
| ~~~PUT~~~ | ~~~/api/departments/{id}~~~ | Modifier un département |
| ~~~GET~~~ | ~~~/api/departments/{id}~~~ | Consulter un département |
| ~~~GET~~~ | ~~~/api/departments~~~ | Lister les départements avec pagination et tri |
| ~~~DELETE~~~ | ~~~/api/departments/{id}~~~ | Supprimer un département vide |

### Employés

| Méthode | Route | Description |
| --- | --- | --- |
| ~~~POST~~~ | ~~~/api/employees~~~ | Créer un employé |
| ~~~PUT~~~ | ~~~/api/employees/me~~~ | Modifier son profil |
| ~~~GET~~~ | ~~~/api/employees/{id}~~~ | Consulter un employé |
| ~~~GET~~~ | ~~~/api/employees~~~ | Rechercher des employés ; paramètres optionnels ~~~search~~~, ~~~departmentId~~~, ~~~page~~~, ~~~size~~~, ~~~sort~~~ |
| ~~~GET~~~ | ~~~/api/employees/me/team~~~ | Consulter son équipe directe avec pagination |
| ~~~GET~~~ | ~~~/api/employees/me/seniority~~~ | Calculer son ancienneté |

### Contrats

| Méthode | Route | Description |
| --- | --- | --- |
| ~~~POST~~~ | ~~~/api/employees/{employeeId}/contracts~~~ | Créer un contrat |
| ~~~GET~~~ | ~~~/api/employees/{employeeId}/contracts~~~ | Consulter l’historique des contrats |
| ~~~PUT~~~ | ~~~/api/contracts/{contractId}/terminate~~~ | Terminer un contrat |

### Demandes de congé

| Méthode | Route | Description |
| --- | --- | --- |
| ~~~POST~~~ | ~~~/api/leave-requests~~~ | Créer sa demande |
| ~~~GET~~~ | ~~~/api/leave-requests/me~~~ | Consulter mes demandes ; filtre optionnel ~~~status~~~, pagination et tri |
| ~~~GET~~~ | ~~~/api/leave-requests/team/pending~~~ | Consulter les demandes en attente de son équipe directe |
| ~~~PATCH~~~ | ~~~/api/leave-requests/{id}/cancel~~~ | Annuler sa propre demande en attente |
| ~~~PATCH~~~ | ~~~/api/leave-requests/{id}/approve~~~ | Approuver une demande de son équipe |
| ~~~PATCH~~~ | ~~~/api/leave-requests/{id}/reject~~~ | Refuser une demande avec commentaire obligatoire |

Pour créer une demande, le corps utilise l’identifiant du type de congé :

~~~json
{
  "leaveTypeId": 1,
  "startDate": "2026-11-02",
  "endDate": "2026-11-06",
  "reason": "Congé annuel"
}
~~~

Les statuts disponibles sont ~~~EN_ATTENTE~~~, ~~~APPROUVEE~~~, ~~~REFUSEE~~~ et ~~~ANNULEE~~~. Les jours sont calculés du lundi au vendredi, dates incluses. Les demandes en attente ou approuvées sont considérées comme actives lors du contrôle du chevauchement et du solde à la création.

### Soldes de congé

| Méthode | Route | Description |
| --- | --- | --- |
| ~~~GET~~~ | ~~~/api/leave-balances/me~~~ | Calculer son solde pour chaque type de congé |

Le solde est calculé à partir des jours annuels du type de congé et des demandes approuvées de l’année courante. Aucun solde restant n’est stocké comme donnée persistante.

### Pagination et tri

Les endpoints paginés acceptent les paramètres Spring Data habituels :

~~~text
?page=0&size=10&sort=lastName,asc
~~~

Les valeurs par défaut dépendent de chaque endpoint et sont visibles dans les contrôleurs.

## Gestion des erreurs

## Tests et qualité

Le projet utilise le profil `test` et une base H2 mémoire dédiée. Les tests sont organisés par couche dans `src/test/java/ma/atlasrh` : services Mockito, controllers MVC, repositories JPA et intégration.

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
Start-Process target/site/jacoco/index.html
docker compose -f docker-compose.sonar.yml up -d
$env:SONAR_TOKEN = "<token-local>"
.\mvnw.cmd verify sonar:sonar -Dsonar.token=$env:SONAR_TOKEN
```

Le seuil JaCoCo global est fixé à 80 % sur les lignes du code métier retenu. Sont exclus uniquement la classe de démarrage, la configuration, les DTO, les entités et les mappers MapStruct générés : ces classes sont déclaratives ou générées et ne portent pas de décision métier. Le rapport détaillé et les chiffres du dernier passage sont dans [docs/rapport-tests-qualite.md](docs/rapport-tests-qualite.md).

![Couverture JaCoCo](https://img.shields.io/badge/coverage-JaCoCo%20%3E%3D%2080%25-brightgreen)

~~~GlobalExceptionHandler~~~ centralise les erreurs et retourne un objet JSON homogène contenant notamment :

~~~json
{
  "timestamp": "2026-10-30T12:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Les données envoyées sont invalides.",
  "path": "/api/leave-requests"
}
~~~

Les principaux cas gérés sont :

- ~~~400 Bad Request~~~ : validation, date invalide, type de requête incorrect ou en-tête obligatoire manquant ;
- ~~~404 Not Found~~~ : ressource inexistante ;
- ~~~409 Conflict~~~ : doublon, règle métier non respectée ou contrainte d’intégrité ;
- ~~~500 Internal Server Error~~~ : erreur inattendue.

Les erreurs de validation peuvent inclure une propriété ~~~errors~~~ détaillant les champs invalides.

## Structure du projet

~~~text
atlasrh/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── mvnw
├── mvnw.cmd
├── src/
│   ├── main/
│   │   ├── java/ma/atlasrh/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   │   ├── request/
│   │   │   │   └── response/
│   │   │   ├── entity/
│   │   │   ├── enums/
│   │   │   ├── exception/
│   │   │   ├── mapper/
│   │   │   ├── repository/
│   │   │   ├── security/
│   │   │   └── service/
│   │   └── resources/
│   │       ├── application.yaml
│   │       └── db/changelog/
│   └── test/
│       └── java/ma/atlasrh/
└── scripts/
~~~

## Tests

Exécuter les tests avec Maven :

~~~bash
./mvnw test
~~~

Les tests d’intégration utilisent H2 et une clé JWT temporaire. Aucune clé de production n’est nécessaire. Pour exécuter uniquement les tests JWT et ceux de la chaîne de sécurité, lancer `./mvnw "-Dtest=JwtServiceTest,SecurityConfigIntegrationTest" test`.

## Auteur

À compléter : **Nom de l’auteur / équipe**

Formation : **YouCode – UM6P**
