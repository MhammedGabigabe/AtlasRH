pipeline {
    agent any

    parameters {
        booleanParam(name: 'PUBLISH_IMAGE', defaultValue: false,
            description: 'Publier l image uniquement après les tests et SonarQube')
    }

    environment {
        SONARQUBE_CREDENTIALS_ID = 'sonarqube-token'
        REGISTRY_CREDENTIALS_ID = 'container-registry-credentials'
        REGISTRY_HOST = 'registry.example.com'
        IMAGE_NAME = 'atlasrh'
        IMAGE_TAG = "${BUILD_NUMBER}-${GIT_COMMIT ? GIT_COMMIT.take(7) : 'local'}"
        IMAGE = "${REGISTRY_HOST}/${IMAGE_NAME}:${IMAGE_TAG}"
    }

    stages {
        stage('Build and test') {
            steps { sh './mvnw clean verify' }
        }

        stage('SonarQube analysis') {
            steps {
                withCredentials([string(credentialsId: env.SONARQUBE_CREDENTIALS_ID, variable: 'SONAR_TOKEN')]) {
                    sh '''#!/bin/sh
                        set -eu
                        ./mvnw sonar:sonar -Dsonar.token="$SONAR_TOKEN"
                    '''
                }
            }
        }

        stage('Build Docker image') {
            steps {
                sh '''#!/bin/sh
                    set -eu
                    docker build --pull --file Dockerfile --tag "$IMAGE" .
                    docker image inspect "$IMAGE" >/dev/null
                '''
            }
        }

        stage('Image safety checks') {
            steps {
                sh '''#!/bin/sh
                    set -eu
                    test ! -f .env
                    test ! -f .env.local
                    if docker history --no-trunc "$IMAGE" | grep -Eqi '(password|secret|token|private.key)'; then
                        echo 'Secret detecte dans les layers Docker'; exit 1
                    fi
                '''
            }
        }

        stage('Smoke test container') {
            steps {
                sh '''#!/bin/sh
                    set -eu
                    docker compose -f docker-compose.yml up -d db
                    docker rm -f atlasrh-ci-app >/dev/null 2>&1 || true
                    docker run -d --name atlasrh-ci-app --network host \
                        -e DB_URL=jdbc:postgresql://localhost:5433/atlasrh \
                        -e DB_USER=atlasrh -e DB_PASSWORD=atlasrh "$IMAGE" >/dev/null
                    i=0
                    until curl --fail --silent http://localhost:8080/v3/api-docs >/dev/null 2>&1 || [ "$i" -ge 30 ]; do
                        i=$((i + 1)); sleep 2
                    done
                    [ "$i" -lt 30 ] || { docker logs atlasrh-ci-app; exit 1; }
                '''
            }
        }

        stage('Push Docker image') {
            when { expression { params.PUBLISH_IMAGE } }
            steps {
                withCredentials([usernamePassword(credentialsId: env.REGISTRY_CREDENTIALS_ID,
                    usernameVariable: 'REGISTRY_USERNAME', passwordVariable: 'REGISTRY_PASSWORD')]) {
                    sh '''#!/bin/sh
                        set -eu
                        echo "$REGISTRY_PASSWORD" | docker login "$REGISTRY_HOST" \
                            --username "$REGISTRY_USERNAME" --password-stdin
                        docker push "$IMAGE"
                        docker logout "$REGISTRY_HOST"
                    '''
                }
            }
        }
    }

    post {
        always {
            sh 'docker rm -f atlasrh-ci-app >/dev/null 2>&1 || true'
            sh 'docker compose -f docker-compose.yml down >/dev/null 2>&1 || true'
            echo "Image produite: ${IMAGE}"
        }
    }
}
