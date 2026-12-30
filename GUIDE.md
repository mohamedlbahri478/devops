# Projet DevOps — Guide pas à pas

**Étudiant :** Bahri Mohamed — **Classe :** SSA14 — ESPRIT, A.U. 2025-2026  
**Application :** « Gestion des produits » — **Frontend Angular 18** + **Backend Spring Boot 3.3 (Java 17)** + **Base de données MySQL 8**  
**Chaîne DevOps :** Git → Maven → SonarQube → Jenkins → Docker / Docker Hub → Docker Compose (→ Kubernetes en bonus) → Prometheus + Grafana

> ⚠️ **Code source :** le sujet indique un projet Spring fourni sur OneDrive. Ce lien n'était pas disponible : le projet ci-dessous est une application Spring Boot + MySQL complète (CRUD REST) écrite pour le projet. Si le professeur impose son projet OneDrive, il suffit de remplacer le dossier `backend/` par ce projet et d'y ajouter les éléments listés à la section 2.3 (Actuator, Micrometer, JaCoCo, Sonar).

---

## 0. Ce qu'il faut remplacer avant de rendre le projet

| Où | Valeur actuelle | Configuration retenue |
|---|---|---|
| Nom du dossier | SSA14_BahriMohamed | Classe SSA14 |
| `.env` → `CLASSE` | `SSA14` | Classe SSA14 |
| `.env` → `DOCKERHUB_USER` | `bahrimohamed` | ton identifiant Docker Hub |
| `Jenkinsfile` → `CLASSE`, `DOCKERHUB_USER` | `SSA14`, `mohamedbahri` | Classe SSA14 et compte mohamedbahri |
| `k8s/02-backend.yaml`, `k8s/03-frontend.yaml` (bonus) | `mohamedbahri/bahrimohamed_gestionproduits` et `mohamedbahri/bahrimohamed_gestionproduits-front` | Images publiées sur Docker Hub |
| `Jenkinsfile` (bloc email commenté) | `ton.email@esprit.tn` | ton email (si tu actives le bonus) |

**Nom des images Docker utilisées** (classe SSA14) :

- backend : `mohamedbahri/bahrimohamed_gestionproduits`
- frontend : `mohamedbahri/bahrimohamed_gestionproduits-front`

> Docker Hub **refuse les majuscules** dans les noms d'images : les noms des images sont écrits en minuscules, comme `bahrimohamed_gestionproduits`. Explique-le si on te pose la question.

---

## 1. Architecture

```
 GitHub ──(pull)──> Jenkins ──> Maven (clean/compile/test/install) ──> SonarQube (qualité)
                       │
                       ├──> docker build backend  ─┐
                       ├──> docker build frontend ─┴──> push Docker Hub
                       └──> docker compose up -d  (ou kubectl apply en bonus)

 Navigateur ──> frontend (nginx + Angular, :4200) ──/api──> backend (Spring Boot, :8080) ──> mysqldb (MySQL, :3306)
                                                                 │ /actuator/prometheus
                                              Prometheus (:9090) ┘ ──> Grafana (:3000)
```

Arborescence :

```
SSA14_BahriMohamed/
├── backend/                 API Spring Boot (Maven, Java 17)
│   ├── pom.xml              Actuator, Micrometer Prometheus, JaCoCo, plugin Sonar
│   ├── Dockerfile           eclipse-temurin:17-jre-alpine
│   └── src/                 entities / repositories / services / controllers + tests JUnit
├── frontend/                Angular 18 (standalone) + nginx
│   ├── Dockerfile           multi-stage node:20-alpine -> nginx:alpine
│   └── nginx.conf           sert Angular et redirige /api vers le backend
├── docker-compose.yml       frontend + backend + mysqldb + prometheus + grafana
├── .env                     SSA14, compte Docker Hub, mot de passe MySQL
├── Jenkinsfile              pipeline CI/CD complet
├── infra/                   docker-compose-tools.yml (SonarQube + Jenkins) et image Jenkins
├── monitoring/              prometheus.yml + provisioning Grafana + dashboard JSON
├── k8s/                     BONUS : manifests Kubernetes
└── docs/logs/               logs réels des commandes exécutées
```

API REST (backend) :

| Méthode | URL | Rôle |
|---|---|---|
| GET | /api/produits (option `?categorie=`) | liste |
| GET | /api/produits/{id} | détail (404 si absent) |
| POST | /api/produits | ajout (validation : nom obligatoire, prix/quantité ≥ 0) |
| PUT | /api/produits/{id} | modification |
| DELETE | /api/produits/{id} | suppression |
| GET | /api/produits/stats/valeur-stock | valeur totale du stock |
| GET | /actuator/health, /actuator/prometheus | santé et métriques |

---

## 2. Prérequis sur la VM Ubuntu

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk maven git docker.io docker-compose-v2
sudo usermod -aG docker $USER      # puis se déconnecter / reconnecter
java -version && mvn -v && docker --version && docker compose version
```

Node.js n'est **pas** obligatoire : le frontend est compilé dans Docker. Pour développer Angular en local : `sudo apt install nodejs npm` puis `cd frontend && npm install && npm start` → http://localhost:4200 (proxy vers le backend sur :8080).

### 2.1 Faire tourner le projet sur sa machine (étapes 1-2 du sujet)

```bash
# MySQL seul, pour lancer le backend depuis l'IDE ou en ligne de commande
docker run -d --name mysql-dev -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=produitsdb -p 3306:3306 mysql:8.0
cd backend
mvn spring-boot:run
curl http://localhost:8080/api/produits
```

### 2.2 Commandes Maven (étape 3 du sujet)

```bash
cd backend
mvn clean       # supprime target/
mvn compile     # compile le code
mvn test        # 7 tests JUnit (5 unitaires Mockito + 2 tests d'API sur base H2) + rapport JaCoCo
mvn package     # produit target/gestion-produits.jar
mvn install     # copie le jar dans le dépôt local ~/.m2
```

Résultat attendu : `Tests run: 7, Failures: 0, Errors: 0` et `BUILD SUCCESS`. Le rapport de couverture est dans `backend/target/site/jacoco/index.html`. Les tests n'ont pas besoin de MySQL : ils utilisent H2 en mémoire (`src/test/resources/application.properties`).

### 2.3 Ce qui a été ajouté au projet Spring pour la chaîne DevOps

- `spring-boot-starter-actuator` + `micrometer-registry-prometheus` → endpoint `/actuator/prometheus`
- `application.properties` : URL MySQL surchargeable par variables d'environnement (`SPRING_DATASOURCE_URL`…) pour Docker/K8s, exposition des endpoints Actuator
- métriques métier : `produits_crees_total`, `produits_supprimes_total`, `produits_en_base`
- `jacoco-maven-plugin` (couverture envoyée à SonarQube) et `sonar-maven-plugin`
- tests JUnit 5 + H2 (scope test)

---

## 3. Git (étape 4) — dépôt `SSA14_BahriMohamed`

Le dépôt local est déjà initialisé avec un historique de commits (`git log --oneline`).

```bash
# 1) renommer le dossier avec ta classe
cd SSA14_BahriMohamed
# 2) créer sur GitHub un dépôt VIDE nommé SSA14_BahriMohamed (compte mohamedlbahri478)
git remote add origin https://github.com/mohamedlbahri478/SSA14_BahriMohamed.git
git branch -M main
git push -u origin main          # mot de passe = Personal Access Token GitHub
```

Cycle de travail à montrer : modifier un fichier → `git add .` → `git commit -m "message"` → `git push`. Le `.gitignore` exclut `target/`, `node_modules/`, `dist/`.

---

## 4. SonarQube (étape 5)

```bash
sudo sysctl -w vm.max_map_count=262144          # obligatoire sous Linux pour SonarQube
docker run -d --name sonarqube -p 9000:9000 sonarqube:lts-community
# ou : docker compose -f infra/docker-compose-tools.yml up -d sonarqube
```

1. Ouvrir http://localhost:9000 → `admin` / `admin` → changer le mot de passe.
2. **My Account → Security → Generate Token** (type *User token*), copier le token.
3. Lancer l'analyse :

```bash
cd backend
mvn clean verify sonar:sonar -Dsonar.login=<TOKEN>
# (SonarQube 10+ : -Dsonar.token=<TOKEN>)
```

La clé du projet, l'URL et le chemin du rapport JaCoCo sont déjà dans le `pom.xml` (`sonar.projectKey=gestion-produits`). Résultat : `ANALYSIS SUCCESSFUL`, puis le tableau de bord http://localhost:9000/dashboard?id=gestion-produits.

Résultats obtenus lors du test (SonarQube 9.9 LTS Community) : **Quality Gate OK**, 0 bug, 0 vulnérabilité, 0 code smell, 0 % de duplication, **couverture 88,1 %**, 264 lignes de code, 1 *security hotspot* (le `@CrossOrigin("*")` du contrôleur, toléré en développement ; en production on restreint l'origine — bonne question de soutenance).

---

## 5. Jenkins (étape 6)

### 5.1 Lancer Jenkins

Option A (sur la VM, comme au chapitre 2) : installation classique de Jenkins LTS, puis `sudo usermod -aG docker jenkins && sudo systemctl restart jenkins`.

Option B (Docker, fournie) :

```bash
docker compose -f infra/docker-compose-tools.yml up -d --build jenkins
docker exec jenkins cat /var/jenkins_home/secrets/initialAdminPassword
```

Jenkins est alors sur http://localhost:8081 (le port 8080 reste au backend). L'image contient déjà le client Docker, docker compose et les plugins. Le dossier `/var/jenkins_home` est monté **au même chemin** sur l'hôte : sans cela, le stage *Déploiement* (`docker compose up`) ne retrouverait pas les fichiers `monitoring/` montés dans Prometheus et Grafana.

> Avant de lancer le pipeline la première fois, arrêter le `docker compose` lancé à la main (`docker compose down`), sinon les noms de conteneurs (`backend`, `mysqldb`…) sont déjà pris.

### 5.2 Plugins (Administrer Jenkins → Plugins)

Git, Pipeline, Pipeline Stage View, **SonarQube Scanner**, Docker Pipeline, Credentials Binding, JUnit, Email Extension (bonus).

### 5.3 Outils (Administrer Jenkins → Tools)

| Type | Nom (exactement celui du Jenkinsfile) | Valeur |
|---|---|---|
| JDK | `JDK17` | `/usr/lib/jvm/java-17-openjdk-amd64` (ou installation automatique) |
| Maven | `MAVEN3` | installation automatique 3.9.x (ou `/usr/share/maven`) |

### 5.4 Credentials (Administrer Jenkins → Credentials → System → Global)

| ID | Type | Contenu |
|---|---|---|
| `dockerhub-creds` | Username with password | identifiant Docker Hub + **Access Token** Docker Hub (Account Settings → Personal access tokens) |
| `sonar-token` | Secret text | token SonarQube |
| `github-creds` | Username with password | utilisateur GitHub + Personal Access Token (si dépôt privé) |

### 5.5 Serveur SonarQube (Administrer Jenkins → System → SonarQube servers)

- cocher *Environment variables*
- Name : **`SonarQube`** (le Jenkinsfile utilise `withSonarQubeEnv('SonarQube')`)
- URL : `http://<IP-VM>:9000` (depuis le conteneur Jenkins de l'option B : `http://sonarqube:9000`)
- Server authentication token : `sonar-token`

Pour le stage **Quality Gate** : SonarQube → Administration → Configuration → Webhooks → ajouter `http://<IP-jenkins>:8080/sonarqube-webhook/` (port 8081 avec l'option B).

### 5.6 Créer le job

New Item → nom `projet-devops` → **Pipeline** → *Pipeline script from SCM* → Git → URL du dépôt GitHub, credentials `github-creds`, branche `*/main`, Script Path `Jenkinsfile`.
Déclencheur : *Poll SCM* `H/5 * * * *` ou *GitHub hook trigger* (webhook, bonus — avec ngrok si Jenkins est sur la VM locale).

### 5.7 Les stages du pipeline

1. **Checkout Git**
2. **Maven Clean** → 3. **Maven Compile** → 4. **Tests unitaires** (rapport JUnit publié dans Jenkins)
5. **Analyse SonarQube** → 6. **Quality Gate**
7. **Maven Package / Install** (jar archivé)
8. **Build Image Backend** → 9. **Build Image Frontend** (Angular compilé dans Docker, pas besoin de Node sur Jenkins)
10. **Push DockerHub** (avec `withCredentials`, jamais de mot de passe en clair)
11. **Déploiement** : `docker compose up -d --no-build` avec le tag `BUILD_NUMBER`

Bloc `post` : `docker logout`, messages succès/échec, bloc email (bonus) prêt à décommenter.

---

## 6. Livraison continue avec Docker (étape 7) — 3 parties

```bash
cd backend && mvn clean package && cd ..        # le Dockerfile backend copie target/gestion-produits.jar
docker compose build                            # construit backend + frontend
docker compose up -d                            # mysqldb, backend, frontend, prometheus, grafana
docker compose ps
docker compose logs -f backend
```

| Service | URL | Image |
|---|---|---|
| frontend (Angular + nginx) | http://localhost:4200 | `mohamedbahri/bahrimohamed_gestionproduits-front` |
| backend (Spring Boot) | http://localhost:8080/api/produits | `mohamedbahri/bahrimohamed_gestionproduits` |
| mysqldb (MySQL 8) | localhost:3306 (root/root) | `mysql:8.0` + volume `mysql_data` |
| Prometheus | http://localhost:9090 | `prom/prometheus` |
| Grafana | http://localhost:3000 (admin/admin) | `grafana/grafana` |

Points à expliquer :

- le backend attend que MySQL soit *healthy* (`depends_on: condition: service_healthy`) ;
- les conteneurs se parlent par **nom de service** sur le réseau `devops-net` (`jdbc:mysql://mysqldb:3306/...`, `proxy_pass http://backend:8080`) ;
- le frontend appelle `/api` en relatif ; nginx redirige vers le backend → pas de problème CORS ;
- le volume `mysql_data` garde les données après `docker compose down` (`down -v` les efface).

Push manuel vers Docker Hub (ce que fait Jenkins) :

```bash
docker login -u <user>
docker push mohamedbahri/bahrimohamed_gestionproduits:latest
docker push mohamedbahri/bahrimohamed_gestionproduits-front:latest
```

Tester l'API :

```bash
curl -X POST http://localhost:8080/api/produits -H "Content-Type: application/json" \
     -d '{"nom":"Clavier","categorie":"Informatique","prix":45.5,"quantite":10}'
curl http://localhost:4200/api/produits                 # via le frontend / nginx
docker exec -it mysqldb mysql -uroot -proot -e "select * from produitsdb.produit"
```

---

## 7. Monitoring Prometheus + Grafana (étape 8)

- `monitoring/prometheus/prometheus.yml` : Prometheus scrape `backend:8080/actuator/prometheus` toutes les 15 s (job `spring-boot-backend`).
- Vérifier : http://localhost:9090 → **Status → Targets** → `spring-boot-backend` doit être **UP**. Requêtes PromQL à montrer :
  - `up`
  - `rate(http_server_requests_seconds_count{uri="/api/produits"}[1m])`
  - `jvm_memory_used_bytes{area="heap"}`
  - `produits_en_base`
- Grafana est **provisionné automatiquement** : datasource Prometheus + dossier *Projet DevOps* → dashboard **« Spring Boot - Gestion Produits (Bahri Mohamed) »** : backend UP, uptime, produits en base, produits créés, requêtes/s, latence p95, mémoire heap, CPU, connexions MySQL (HikariCP), threads.
- Bonus : importer un dashboard communautaire (Dashboards → New → Import), par exemple **JVM (Micrometer) ID 4701**.

Pour animer les graphes pendant la démo :

```bash
for i in $(seq 1 200); do curl -s http://localhost:4200/api/produits > /dev/null; sleep 0.2; done
```

---

## 8. BONUS — Kubernetes (architecture du sujet)

Manifests dans `k8s/` : namespace `devops`, MySQL (Secret, PVC, Deployment, Service), backend (2 réplicas, probes Actuator, NodePort 30080), frontend (NodePort 30420), Prometheus et Grafana (ConfigMaps, NodePort 30090 / 30300).

```bash
minikube start
# images : soit poussées sur Docker Hub, soit chargées dans minikube :
minikube image load mohamedbahri/bahrimohamed_gestionproduits:latest
minikube image load mohamedbahri/bahrimohamed_gestionproduits-front:latest
kubectl apply -f k8s/00-namespace.yaml
kubectl create configmap grafana-dashboards -n devops --from-file=monitoring/grafana/dashboards/
kubectl apply -f k8s/
kubectl get pods,svc -n devops
kubectl rollout status deploy/backend -n devops
minikube service frontend -n devops --url
```

Pour l'ajouter au pipeline : remplacer le stage *Déploiement* par `kubectl apply -f k8s/` puis `kubectl rollout status deploy/backend -n devops`.

---

## 9. Vérifications déjà faites (16/12/2026)

| Étape | Résultat |
|---|---|
| `mvn clean`, `mvn install`, `mvn package` | BUILD SUCCESS, 7 tests OK (logs dans `docs/logs/`) |
| SonarQube 9.9 LTS | ANALYSIS SUCCESSFUL, Quality Gate OK, couverture 88,1 % |
| `docker compose up -d` | 5 conteneurs démarrés ; CRUD testé via le frontend (`:4200/api`) et en direct (`:8080`) ; données présentes dans MySQL |
| Prometheus / Grafana | cible `spring-boot-backend` UP ; datasource et dashboard provisionnés |
| Pipeline Jenkins (Jenkins LTS dans Docker) | stages Checkout → Maven → Tests → SonarQube → Quality Gate → Package → Build images backend et frontend : **OK**. Push Docker Hub : échec attendu (identifiants factices pendant le test) → avec tes vrais identifiants dans `dockerhub-creds` il passera. Log : `docs/logs/jenkins-build.log` |
| Kubernetes (bonus) | manifests appliqués sur un cluster de test : MySQL, frontend, Prometheus, Grafana en Running ; le routage des Services n'a pas pu être validé dans l'environnement de test → à vérifier sur ta VM avec minikube |

## 10. Déroulé conseillé pour la soutenance (≈ 10 min)

1. **Architecture** (schéma section 1) : 3 parties frontend / backend / base + chaîne CI/CD + monitoring.
2. **Git** : dépôt GitHub `SSA14_BahriMohamed`, `git log`, petite modification + commit + push en direct.
3. **Maven** : `mvn clean install` en ligne de commande → 7 tests OK, BUILD SUCCESS.
4. **Jenkins** : le push déclenche le job (ou *Build Now*) → *Stage View* vert, résultats JUnit, artefact.
5. **SonarQube** : dashboard du projet, Quality Gate *Passed*, couverture 88 %, explication du hotspot.
6. **Docker Hub** : les 2 images avec les tags `latest` et `<numéro de build>`.
7. **Docker Compose** : `docker compose ps` → 5 conteneurs ; ouvrir http://localhost:4200, ajouter / modifier / supprimer un produit ; montrer la ligne dans MySQL.
8. **Monitoring** : Prometheus Targets UP, puis Grafana : « Produits créés » et les requêtes/s bougent après l'étape 7.
9. **Bonus** : Kubernetes (`kubectl get pods -n devops`), notification email.

Captures à préparer pour le rapport : `mvn clean install` OK, page GitHub, Stage View Jenkins, credentials (sans afficher les secrets), dashboard SonarQube, Docker Hub, `docker compose ps`, application Angular, Prometheus Targets, dashboard Grafana.

Questions fréquentes :

- *Différence CI / CD ?* CI = build + tests + qualité à chaque commit ; CD = image livrée sur Docker Hub et déployée automatiquement.
- *Pourquoi un Quality Gate ?* bloquer la livraison si le code ne respecte pas les seuils (bugs, couverture…).
- *Pourquoi Prometheus en pull ?* Prometheus interroge `/actuator/prometheus` à intervalle régulier ; l'application n'envoie rien.
- *Pourquoi un build multi-stage pour Angular ?* l'image finale ne contient que nginx + les fichiers statiques (petite, sans Node).

---

## 11. Dépannage

| Problème | Solution |
|---|---|
| SonarQube s'arrête au démarrage | `sudo sysctl -w vm.max_map_count=262144` |
| `Not authorized` pendant `mvn sonar:sonar` | passer le token : `-Dsonar.login=<TOKEN>` (9.9) ou `-Dsonar.token` (10+) |
| Jenkins : `permission denied /var/run/docker.sock` | `sudo usermod -aG docker jenkins` puis redémarrer Jenkins |
| Backend : `Communications link failure` | MySQL pas encore prêt ou réseau Docker : `docker compose restart backend` |
| Le frontend affiche « Backend injoignable » | `docker compose ps` et `docker compose logs backend` |
| Port 8080 déjà pris par Jenkins | Jenkins sur 8081 (option B) ou changer le port du backend dans `docker-compose.yml` |
| Push refusé par Docker Hub | nom d'image en minuscules, `docker login` avec un Access Token |
