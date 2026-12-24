pipeline {
    agent any

    options { skipDefaultCheckout() }

    parameters {
        booleanParam(name: 'PUBLISH_IMAGE', defaultValue: false,
            description: 'Publier l image uniquement après les tests et SonarQube')
    }

    environment {
        SONARQUBE_CREDENTIALS_ID = 'sonarqube-token'
        REGISTRY_CREDENTIALS_ID = 'container-registry-credentials'
        REGISTRY_HOST = 'registry.example.com'
        IMAGE_NAME = 'atlasrh'
    }

    stages {
        stage('Checkout') {
            steps {
                script {
                    def revision = checkout scm
                    env.IMAGE_TAG = "${env.BUILD_NUMBER}-${revision.GIT_COMMIT.take(7)}"
                    env.IMAGE = "${env.REGISTRY_HOST}/${env.IMAGE_NAME}:${env.IMAGE_TAG}"
                }
            }
        }

        stage('Verify Environment') {
            steps {
                script {
                    def version
                    def compiler
                    def runtime
                    if (isUnix()) {
                        runtime = sh(script: 'java -version 2>&1', returnStdout: true)
                        compiler = sh(script: 'javac -version', returnStdout: true)
                        version = sh(script: 'sh ./mvnw -v', returnStdout: true)
                    } else {
                        runtime = bat(script: '@java -version 2>&1', returnStdout: true)
                        compiler = bat(script: '@javac -version', returnStdout: true)
                        version = bat(script: '@call mvnw.cmd -v', returnStdout: true)
                    }
                    echo runtime
                    echo compiler
                    echo version
                    if (!(runtime =~ /version "17[."]/) || !(compiler =~ /javac 17[.\s]/) ||
                            !(version =~ /Java version: 17[.,]/)) {
                        error 'Maven doit utiliser le JDK 17. Vérifier JAVA_HOME et PATH.'
                    }
                }
            }
        }

        stage('Build') {
            steps {
                script {
                    if (isUnix()) {
                        sh 'sh ./mvnw -B clean compile'
                    } else {
                        bat 'call mvnw.cmd -B clean compile'
                    }
                }
            }
        }

        stage('Tests') {
            environment { SPRING_PROFILES_ACTIVE = 'test' }
            steps {
                script {
                    if (isUnix()) {
                        sh 'sh ./mvnw -B verify'
                    } else {
                        bat 'call mvnw.cmd -B verify'
                    }
                }
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/TEST-*.xml'
                }
            }
        }

        stage('SonarQube analysis') {
            when { expression { isUnix() && !env.CHANGE_ID } }
            steps {
                withCredentials([string(credentialsId: env.SONARQUBE_CREDENTIALS_ID, variable: 'SONAR_TOKEN')]) {
                    sh '''#!/bin/sh
                        set -eu
                        sh ./mvnw sonar:sonar -Dsonar.token="$SONAR_TOKEN"
                    '''
                }
            }
        }

        stage('Build Docker image') {
            when { expression { isUnix() && !env.CHANGE_ID } }
            steps {
                sh '''#!/bin/sh
                    set -eu
                    docker build --pull --file Dockerfile --tag "$IMAGE" .
                    docker image inspect "$IMAGE" >/dev/null
                '''
            }
        }

        stage('Image safety checks') {
            when { expression { isUnix() && !env.CHANGE_ID } }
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
            when { expression { isUnix() && !env.CHANGE_ID } }
            environment { DB_PASSWORD = credentials("${env.SMOKE_DB_CREDENTIALS_ID}") }
            steps {
                script { env.SMOKE_STARTED = 'true' }
                sh '''#!/bin/sh
                    set -eu
                    docker compose -f docker-compose.yml up -d db
                    docker rm -f atlasrh-ci-app >/dev/null 2>&1 || true
                    docker run -d --name atlasrh-ci-app --network host \
                        -e DB_URL=jdbc:postgresql://localhost:5433/atlasrh \
                        -e DB_USER=atlasrh -e DB_PASSWORD "$IMAGE" >/dev/null
                    i=0
                    until curl --fail --silent http://localhost:8080/v3/api-docs >/dev/null 2>&1 || [ "$i" -ge 30 ]; do
                        i=$((i + 1)); sleep 2
                    done
                    [ "$i" -lt 30 ] || { docker logs atlasrh-ci-app; exit 1; }
                '''
            }
        }

        stage('Push Docker image') {
            when { expression { isUnix() && !env.CHANGE_ID && params.PUBLISH_IMAGE } }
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
            script {
                if (env.SMOKE_STARTED == 'true') {
                    sh 'docker rm -f atlasrh-ci-app >/dev/null 2>&1 || true'
                    sh 'docker compose -f docker-compose.yml down >/dev/null 2>&1 || true'
                }
            }
        }
        success { echo 'AtlasRH : pipeline réussi.' }
        failure { echo 'AtlasRH : échec du pipeline. Consulter la console et les résultats JUnit.' }
    }
}
