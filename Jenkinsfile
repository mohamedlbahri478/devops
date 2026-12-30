// =====================================================================
// Projet DevOps ESPRIT - Bahri Mohamed - gestion des produits
// Git -> Maven (clean, compile, tests, install/package) -> SonarQube (Quality Gate bloquant)
//     -> Docker (images Spring + Angular) -> [Docker Hub] -> [Kubernetes]
//     -> deploiement docker compose (MySQL, Prometheus, Grafana)
// =====================================================================
pipeline {
    agent any

    tools {
        maven 'M2_HOME'
    }

    parameters {
        booleanParam(name: 'PUSH_DOCKERHUB', defaultValue: false,
                     description: 'Pousser les images sur Docker Hub (credential Jenkins "dockerhub")')
        booleanParam(name: 'DEPLOY_K8S', defaultValue: false,
                     description: 'Deployer sur Kubernetes (kubectl + kubeconfig disponibles sur l agent Jenkins)')
    }

    options {
        timeout(time: 40, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
        disableConcurrentBuilds()
    }

    environment {
        CLASSE         = 'classe'          // A REMPLACER par ta classe en minuscules, ex: 5sim1
        DOCKERHUB_USER = 'mohamedbahri'    // compte Docker Hub (credential Jenkins "dockerhub")
        IMAGE_BACK     = "${DOCKERHUB_USER}/bahrimohamed_${CLASSE}_gestionproduits"
        IMAGE_FRONT    = "${DOCKERHUB_USER}/bahrimohamed_${CLASSE}_gestionproduits-front"
        TAG            = "${BUILD_NUMBER}"
        MYSQL_DATABASE = 'produitsdb'
    }

    stages {
        stage('Checkout Git') {
            steps {
                checkout scm
                sh 'git log -1 --oneline'
            }
        }

        stage('Maven Clean') {
            steps {
                dir('backend') { sh 'mvn -B clean' }
            }
        }

        stage('Maven Compile') {
            steps {
                dir('backend') { sh 'mvn -B compile' }
            }
        }

        stage('Tests unitaires (JUnit + JaCoCo)') {
            steps {
                dir('backend') { sh 'mvn -B test' }
            }
            post {
                always {
                    junit 'backend/target/surefire-reports/*.xml'
                    jacoco(
                        execPattern: 'backend/target/jacoco.exec',
                        classPattern: 'backend/target/classes',
                        sourcePattern: 'backend/src/main/java'
                    )
                }
            }
        }

        stage('Analyse SonarQube') {
            steps {
                dir('backend') {
                    withSonarQubeEnv('SonarQube') {
                        sh 'mvn -B sonar:sonar -Dsonar.projectKey=gestion-produits -Dsonar.host.url=$SONAR_HOST_URL -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml'
                    }
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
                withSonarQubeEnv('SonarQube') {
                    sh 'curl -s -u "$SONAR_AUTH_TOKEN:" "$SONAR_HOST_URL/api/measures/component?component=gestion-produits&metricKeys=bugs,vulnerabilities,code_smells,coverage"; echo'
                }
            }
        }

        stage('Maven Install / Package') {
            steps {
                dir('backend') { sh 'mvn -B install -DskipTests' }
            }
            post {
                success {
                    archiveArtifacts artifacts: 'backend/target/*.jar', fingerprint: true
                }
            }
        }

        stage('Build Image Backend (Spring)') {
            steps {
                sh 'docker build -t ${IMAGE_BACK}:${TAG} -t ${IMAGE_BACK}:latest ./backend'
            }
        }

        stage('Build Image Frontend (Angular)') {
            steps {
                sh 'docker build -t ${IMAGE_FRONT}:${TAG} -t ${IMAGE_FRONT}:latest ./frontend'
            }
        }

        stage('Push DockerHub') {
            when { expression { return params.PUSH_DOCKERHUB } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub',
                                                  usernameVariable: 'DH_USER',
                                                  passwordVariable: 'DH_PASS')]) {
                    sh '''
                        echo "$DH_PASS" | docker login -u "$DH_USER" --password-stdin
                        docker push ${IMAGE_BACK}:${TAG}
                        docker push ${IMAGE_BACK}:latest
                        docker push ${IMAGE_FRONT}:${TAG}
                        docker push ${IMAGE_FRONT}:latest
                        docker logout
                    '''
                }
            }
        }

        stage('Deploiement Kubernetes') {
            when { expression { return params.DEPLOY_K8S } }
            steps {
                sh '''
                    TMP_K8S=$(mktemp -d)
                    trap 'rm -rf "$TMP_K8S"' EXIT
                    cp -r k8s/. "$TMP_K8S/"
                    sed -i "s|image: .*gestionproduits:.*|image: ${IMAGE_BACK}:${TAG}|g" "$TMP_K8S/02-backend.yaml"
                    sed -i "s|image: .*gestionproduits-front:.*|image: ${IMAGE_FRONT}:${TAG}|g" "$TMP_K8S/03-frontend.yaml"
                    kubectl apply -f "$TMP_K8S/00-namespace.yaml"
                    kubectl create configmap grafana-dashboards -n devops --from-file=monitoring/grafana/dashboards/ --dry-run=client -o yaml | kubectl apply -f -
                    kubectl apply -f "$TMP_K8S/"
                    kubectl -n devops rollout status deployment/backend --timeout=180s
                    kubectl -n devops get pods,svc
                '''
            }
        }

        stage('Deploiement (docker compose)') {
            steps {
                // Le fichier .env n'est pas versionne : il est genere ici a partir du credential Jenkins
                withCredentials([string(credentialsId: 'mysql-root-password', variable: 'MYSQL_ROOT_PASSWORD')]) {
                    sh '''
                        umask 077
                        printf 'DOCKERHUB_USER=%s\nCLASSE=%s\nTAG=%s\nMYSQL_ROOT_PASSWORD=%s\nMYSQL_DATABASE=%s\n' \
                            "${DOCKERHUB_USER}" "${CLASSE}" "${TAG}" "$MYSQL_ROOT_PASSWORD" "${MYSQL_DATABASE}" > .env
                        docker compose -f docker-compose-app.yml -p projet-devops up -d --no-build
                        docker compose -f docker-compose-app.yml -p projet-devops ps
                        rm -f .env
                    '''
                }
            }
        }
    }

    post {
        success {
            echo "Pipeline OK : ${IMAGE_BACK}:${TAG} et ${IMAGE_FRONT}:${TAG} construites et deployees"
        }
        failure {
            echo 'Pipeline en echec : consulter les logs du stage en rouge'
        }
    }
}
