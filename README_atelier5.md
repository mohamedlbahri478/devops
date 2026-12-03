# Atelier 5 – Docker & Intégration Continue

Conteneurisation de **DevOps-AppGestionDesProjets** (https://github.com/Alaa-Rami/DevOps-AppGestionDesProjets) :
**Angular 22** (frontend) + **Spring Boot 4.1 / Java 17** (backend) + **MySQL 8**, orchestrés avec **Docker Compose** et intégrés dans un pipeline **Jenkins**.

## 1. Fichiers à copier dans votre dépôt cloné

```
DevOps-AppGestionDesProjets/
├── docker-compose.yml        <- racine
├── Jenkinsfile               <- racine
├── .env.example              <- racine (optionnel, copier en .env)
├── backend/
│   ├── Dockerfile
│   └── .dockerignore
└── frontend/
    ├── Dockerfile
    ├── nginx.conf
    └── .dockerignore
```

```bash
git clone https://github.com/Alaa-Rami/DevOps-AppGestionDesProjets.git
cd DevOps-AppGestionDesProjets
# copier les fichiers livrés en respectant l'arborescence ci-dessus
```

> Le dépôt contient aussi un dossier `backend/backend/` (copie imbriquée). Le vrai projet Maven est `backend/` (là où se trouve `pom.xml`) : c'est lui qui sert de contexte de build.

## 2. Ce qui a été relevé dans le projet

| Élément | Valeur |
|---|---|
| Branche par défaut | `main` |
| Backend | `backend/` – Spring Boot 4.1.0, Java **17**, Maven |
| Jar produit | `backend/target/backend-1.0.0.jar` (artifactId `backend`, version `1.0.0`) |
| Port backend | **8080** (pas de `server.port` → défaut Spring Boot) |
| Base de données | MySQL, base `test_db` (`ddl-auto=update`) |
| Frontend | `frontend/` – Angular 22, `npm run build` → `dist/frontend/browser` |
| API appelée par le frontend | `http://localhost:8080/{projet,entreprise,equipe,projet-detaille}` (en dur dans `src/app/services`) |

## 3. Architecture

```
 Navigateur ──► frontend (nginx :80)            ──┐
     │                                            │  réseau Docker dédié : app-net
     └──────► backend (Spring Boot :8080) ──► db (MySQL :3306, volume db-data)
                                                  │
                          adminer (optionnel) ◄───┘
```

Contraintes de l'atelier respectées :
- `backend` **depends_on** `db` avec `condition: service_healthy` (healthcheck `mysqladmin ping`) ;
- `frontend` **depends_on** `backend` ;
- `db` utilise le **volume nommé** `db-data` (données persistantes) ;
- les services communiquent via le réseau dédié **`app-net`** (le backend joint MySQL via `jdbc:mysql://db:3306/...`).

## 4. Construire et lancer

```bash
docker compose up -d --build       # build des images + démarrage
docker compose ps                  # état des conteneurs (db doit être "healthy")
docker compose logs -f backend     # suivre le démarrage de Spring Boot
```

Avec Adminer (interface web MySQL) :

```bash
docker compose --profile tools up -d
```

Arrêter :

```bash
docker compose down        # garde les données (volume db-data)
docker compose down -v     # supprime aussi le volume
```

### URLs (en local)

| Service | URL |
|---|---|
| Frontend Angular | http://localhost:4200 |
| Backend (API) | http://localhost:8080/entreprise/all (aussi `/projet`, `/equipe`, `/projet-detaille`) |
| Adminer | http://localhost:8082 → Serveur `db`, utilisateur `devops`, mot de passe `devops123`, base `test_db` |

Sur la VM Vagrant, remplacez `localhost` par `192.168.33.10`.

> **Attention port 8080 sur la VM** : Jenkins occupe déjà `192.168.33.10:8080`. Sur la VM, lancez donc :
> ```bash
> BACKEND_PORT=8083 API_URL=http://192.168.33.10:8083 docker compose up -d --build
> ```
> Comme le frontend Angular appelle l'API depuis le navigateur avec une URL en dur (`http://localhost:8080`), `API_URL` est injectée **au build** de l'image frontend (`ARG API_URL` + `sed` dans le Dockerfile) sans modifier le code source.

### Variables (fichier `.env`, voir `.env.example`)

`REGISTRY`, `IMAGE_TAG`, `MYSQL_ROOT_PASSWORD`, `MYSQL_DATABASE` (`test_db`), `MYSQL_USER` (`devops`), `MYSQL_PASSWORD` (`devops123`), `FRONTEND_PORT` (4200), `BACKEND_PORT` (8080), `ADMINER_PORT` (8082), `API_URL`.

### Tester l'API

```bash
curl -X POST http://localhost:8080/entreprise/add -H 'Content-Type: application/json' \
     -d '{"nom":"ESPRIT","adresse":"Tunis"}'
curl http://localhost:8080/entreprise/all
```

## 5. Pipeline Jenkins (http://192.168.33.10:8080)

### Préparation (une seule fois)
1. Sur la VM : `sudo usermod -aG docker jenkins && sudo systemctl restart jenkins` (Jenkins doit pouvoir lancer `docker`).
2. Jenkins → *Manage Jenkins → Credentials* : créer un credential **Username with password** d'ID `dockerhub-credentials` (identifiants Docker Hub ou Nexus).
3. Pousser sur GitHub `Jenkinsfile`, `docker-compose.yml`, les Dockerfiles et `nginx.conf` (à la racine / dans `backend/` et `frontend/`).
4. *New Item → Pipeline* → **Pipeline script from SCM** → Git → `https://github.com/Alaa-Rami/DevOps-AppGestionDesProjets.git` (ou votre fork), branche `*/main`, Script Path : `Jenkinsfile`.

### Exécution
*Build with Parameters* :

| Paramètre | Défaut | Rôle |
|---|---|---|
| `REGISTRY` | `docker.io/votre-user-dockerhub` | registre + namespace des images |
| `IMAGE_TAG` | `latest` | tag poussé (le n° de build est aussi poussé) |
| `REGISTRY_CREDENTIALS_ID` | `dockerhub-credentials` | credential Jenkins |
| `BACKEND_PORT` / `FRONTEND_PORT` | `8083` / `4200` | ports hôte |
| `API_URL` | `http://192.168.33.10:8083` | URL de l'API vue par le navigateur |
| `PUSH_IMAGES`, `COMPOSE_UP` | `true` | activer/désactiver ces étapes |

### Stages
1. **Checkout** – `checkout scm`.
2. **Build Backend Image** – `docker build ./backend` (Maven puis JRE 17 alpine).
3. **Build Frontend Image** – `docker build ./frontend` (Node → nginx alpine).
4. **Push Images** – `docker login` (via `withCredentials`) puis `docker push` des images `…/gestion-projets-backend` et `…/gestion-projets-frontend` (tags `IMAGE_TAG` et `BUILD_NUMBER`).
5. **Compose Up** – `docker compose build` puis `docker compose up -d`.

Résultat : frontend sur http://192.168.33.10:4200, backend sur http://192.168.33.10:8083.

## 6. Dépannage
- `backend` redémarre en boucle : `docker compose logs backend` ; vérifier que `db` est `healthy`.
- `permission denied … docker.sock` dans Jenkins : le user `jenkins` n'est pas dans le groupe `docker`.
- Page Angular vide / erreurs CORS : vérifier `API_URL` (rebuild du frontend nécessaire : `docker compose build frontend`).
- Repartir de zéro : `docker compose down -v`.
