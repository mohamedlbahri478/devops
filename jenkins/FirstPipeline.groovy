pipeline {
    agent any
    tools {
        jdk 'JAVA_HOME'
        maven 'M2_HOME'
    }
    environment {
        DOCKERHUB_USER           = 'mohamedbahri'
        DOCKERHUB_REPO           = 'bahri'
        DOCKERHUB_CREDENTIALS_ID = 'dockerhub'
        // URL du backend vue par le navigateur (injectee dans le build Angular)
        API_URL                  = 'http://192.168.33.10:8083'
    }
    stages {
        stage('Checkout') {
            steps {
                git branch: 'main', url: 'https://github.com/mohamedlbahri478/atelier5-devops-gestion-projets.git'
            }
        }
        stage('Maven Build') {
            steps {
                dir('backend') {
                    sh 'mvn -B -DskipTests clean package'
                }
            }
        }
        stage('Création des images Docker') {
            steps {
                sh 'docker build -t ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:backend -t ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:backend-${BUILD_NUMBER} ./backend'
                sh 'docker build --build-arg API_URL=${API_URL} -t ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:frontend -t ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:frontend-${BUILD_NUMBER} ./frontend'
            }
        }
        stage('Push des images sur Docker Hub') {
            steps {
                withCredentials([usernamePassword(credentialsId: "${DOCKERHUB_CREDENTIALS_ID}", usernameVariable: 'DOCKER_USER', passwordVariable: 'DOCKER_PASS')]) {
                    sh 'echo "$DOCKER_PASS" | docker login -u "$DOCKER_USER" --password-stdin'
                    sh 'docker push ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:backend'
                    sh 'docker push ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:backend-${BUILD_NUMBER}'
                    sh 'docker push ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:frontend'
                    sh 'docker push ${DOCKERHUB_USER}/${DOCKERHUB_REPO}:frontend-${BUILD_NUMBER}'
                }
            }
        }
    }
    post {
        always {
            sh 'docker logout || true'
        }
    }
}
