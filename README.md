# MiageShop

Mini-boutique en microservices, projet DevOps de Miage réalisé en binôme.

> État : étape 1. `catalog-service` est déployable sur Kubernetes, la CI reste à faire.
> L'avancement est suivi dans [docs/ROADMAP.md](docs/ROADMAP.md).

## Auteurs

Projet réalisé en binôme par [juba02](https://github.com/juba02) et [Rose-ytv](https://github.com/Rose-ytv).

## Architecture cible

| Service | Rôle | Communication |
|---|---|---|
| catalog-service | produits et stock | REST, serveur gRPC, PostgreSQL |
| order-service | commandes | REST, client gRPC, émetteur Redis, PostgreSQL |
| delivery-service | livraisons | récepteur Redis |
| frontend | interface React | REST via la gateway |

Pile : Java 21, Spring Boot 3, Gradle, Docker, Kubernetes (minikube), Istio, Redis, PostgreSQL, GitHub Actions.

## Prérequis

Docker Desktop, minikube, kubectl, Java 21 et Node.js 22.

## Déployer sur minikube

Docker Desktop doit être lancé.

```powershell
minikube start --driver=docker --cpus=4 --memory=8192
kubectl apply -k k8s/base
kubectl -n shop rollout status deployment/catalog-service
minikube service catalog-service -n shop --url
```

Laisser la dernière commande ouverte, puis ajouter `/api/products` à l'adresse affichée.

## Lancer catalog-service seul

```powershell
docker run --rm -p 8080:8080 juba02/catalog-service:1
```

Puis ouvrir <http://localhost:8080/api/products>.

Lancer les tests :

```powershell
cd catalog-service
.\gradlew.bat test
```
