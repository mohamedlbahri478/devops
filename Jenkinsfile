// Atelier 5 - Docker & CI : pipeline Jenkins (Declarative)
// Jenkins du cours : http://192.168.33.10:8080
// Prérequis : Docker + plugin "Docker Compose v2" installés sur la VM, et
//   sudo usermod -aG docker jenkins && sudo systemctl restart jenkins
// Credentials Jenkins requis : "dockerhub-credentials" (Username with password)
pipeline {
    agent any

    parameters {
        string(name: 'REGISTRY',
               defaultValue: 'docker.io/votre-user-dockerhub',
               description: 'Registre + namespace des images (ex: docker.io/alaa, ou 192.168.33.10:8081/repository/docker-hosted pour Nexus)')
        string(name: 'IMAGE_TAG',
               defaultValue: 'latest',
               description: 'Tag des images (ex: 1.0.0, latest). Par défaut le numéro de build est ajouté en plus.')
        string(name: 'REGISTRY_CREDENTIALS_ID',
               defaultValue: 'dockerhub-credentials',
               description: 'ID du credential Jenkins (username/password du registre)')
        string(name: 'BACKEND_PORT',
               defaultValue: '8083',
               description: 'Port hôte du backend (8080 est déjà pris par Jenkins sur la VM)')
        string(name: 'FRONTEND_PORT',
               defaultValue: '4200',
               description: 'Port hôte du frontend')
        string(name: 'API_URL',
               defaultValue: 'http://192.168.33.10:8083',
               description: 'URL du backend vue par le navigateur (injectée au build Angular)')
        booleanParam(name: 'PUSH_IMAGES', defaultValue: true,
                     description: 'Pousser les images vers le registre')
        booleanParam(name: 'COMPOSE_UP', defaultValue: true,
                     description: 'Déployer la stack avec docker compose')
    }

    environment {
        BACKEND_IMAGE  = "${params.REGISTRY}/gestion-projets-backend"
        FRONTEND_IMAGE = "${params.REGISTRY}/gestion-projets-frontend"
        // Variables lues par docker-compose.yml
        REGISTRY      = "${params.REGISTRY}"
        IMAGE_TAG     = "${params.IMAGE_TAG}"
        BACKEND_PORT  = "${params.BACKEND_PORT}"
        FRONTEND_PORT = "${params.FRONTEND_PORT}"
        API_URL       = "${params.API_URL}"
        DOCKER_BUILDKIT = '1'
    }

    options {
        timestamps()
        disableConcurrentBuilds()
        timeout(time: 30, unit: 'MINUTES')
    }

    stages {
        stage('Checkout') {
            steps {
                // Pipeline from SCM : https://github.com/Alaa-Rami/DevOps-AppGestionDesProjets.git (branche main)
                checkout scm
                sh 'docker --version && docker compose version'
                sh 'ls -la backend frontend'
            }
        }

        stage('Build Backend Image') {
            steps {
                // Contexte = backend/ (pom.xml) ; build Maven multi-stage dans le Dockerfile
                sh '''
                    docker build \
                      -t ${BACKEND_IMAGE}:${IMAGE_TAG} \
                      -t ${BACKEND_IMAGE}:${BUILD_NUMBER} \
                      ./backend
                '''
            }
        }

        stage('Build Frontend Image') {
            steps {
                // Contexte = frontend/ (package.json) ; build Angular + nginx
                sh '''
                    docker build \
                      --build-arg API_URL=${API_URL} \
                      -t ${FRONTEND_IMAGE}:${IMAGE_TAG} \
                      -t ${FRONTEND_IMAGE}:${BUILD_NUMBER} \
                      ./frontend
                '''
            }
        }

        stage('Push Images') {
            when { expression { return params.PUSH_IMAGES } }
            steps {
                withCredentials([usernamePassword(credentialsId: params.REGISTRY_CREDENTIALS_ID,
                                                  usernameVariable: 'REG_USER',
                                                  passwordVariable: 'REG_PASS')]) {
                    sh '''
                        # Hôte du registre = premier segment de REGISTRY (vide pour Docker Hub)
                        REG_HOST=$(echo "${REGISTRY}" | cut -d/ -f1)
                        case "$REG_HOST" in
                          docker.io|index.docker.io) LOGIN_HOST="" ;;
                          *)                         LOGIN_HOST="$REG_HOST" ;;
                        esac

                        echo "$REG_PASS" | docker login $LOGIN_HOST -u "$REG_USER" --password-stdin

                        docker push ${BACKEND_IMAGE}:${IMAGE_TAG}
                        docker push ${BACKEND_IMAGE}:${BUILD_NUMBER}
                        docker push ${FRONTEND_IMAGE}:${IMAGE_TAG}
                        docker push ${FRONTEND_IMAGE}:${BUILD_NUMBER}

                        docker logout $LOGIN_HOST
                    '''
                }
            }
        }

        stage('Compose Up') {
            when { expression { return params.COMPOSE_UP } }
            steps {
                sh '''
                    docker compose -f docker-compose.yml config -q
                    docker compose -f docker-compose.yml build
                    docker compose -f docker-compose.yml up -d
                    docker compose -f docker-compose.yml ps
                '''
            }
        }
    }

    post {
        success {
            echo "OK - Frontend : http://192.168.33.10:${params.FRONTEND_PORT} | Backend : http://192.168.33.10:${params.BACKEND_PORT}"
        }
        failure {
            sh 'docker compose -f docker-compose.yml logs --tail=50 || true'
        }
        always {
            sh 'docker image prune -f || true'
        }
    }
}
