pipeline {
    agent any

    environment {
        SONARQUBE_CREDENTIALS_ID = 'sonarqube-token'
        REGISTRY_CREDENTIALS_ID = 'container-registry-credentials'
        REGISTRY_HOST = 'registry.example.com'
        IMAGE_NAME = 'atlasrh'
    }

    stages {
        stage('Build') {
            steps {
                sh './mvnw clean package -DskipTests'
            }
        }

        stage('SonarQube analysis') {
            steps {
                withCredentials([string(
                    credentialsId: env.SONARQUBE_CREDENTIALS_ID,
                    variable: 'SONAR_TOKEN'
                )]) {
                    sh './mvnw sonar:sonar -Dsonar.token="$SONAR_TOKEN"'
                }
            }
        }

        stage('Build Docker image') {
            steps {
                script {
                    env.IMAGE = "${env.REGISTRY_HOST}/${env.IMAGE_NAME}:${env.BUILD_NUMBER}"
                    sh 'docker build -t "$IMAGE" .'
                }
            }
        }

        stage('Push Docker image') {
            steps {
                withCredentials([usernamePassword(
                    credentialsId: env.REGISTRY_CREDENTIALS_ID,
                    usernameVariable: 'REGISTRY_USERNAME',
                    passwordVariable: 'REGISTRY_PASSWORD'
                )]) {
                    sh '''
                        set +x
                        echo "$REGISTRY_PASSWORD" | docker login "$REGISTRY_HOST" \
                            --username "$REGISTRY_USERNAME" --password-stdin
                        docker push "$IMAGE"
                        docker logout "$REGISTRY_HOST"
                    '''
                }
            }
        }
    }
}
