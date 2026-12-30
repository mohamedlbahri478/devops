# Projet DevOps ESPRIT — Bahri Mohamed — Classe SSA14

Application **Gestion des produits** : Angular 18 (frontend) + Spring Boot 3.3 / Java 17 (backend) + MySQL 8 (base de données), avec Maven, Git, SonarQube, Jenkins, Docker / Docker Hub, Prometheus et Grafana (Kubernetes en bonus).

```bash
cd backend && mvn clean package && cd ..
docker compose up -d --build
# Frontend http://localhost:4200 | API http://localhost:8080/api/produits
# Prometheus http://localhost:9090 | Grafana http://localhost:3000 (admin/admin)
```

Toutes les étapes détaillées sont dans **GUIDE.md**.
