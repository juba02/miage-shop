# MiageShop

Mini-boutique en microservices, projet DevOps de Miage réalisé en binôme.

> État : étape 5. La boutique complète tourne sur Kubernetes et ses données sont conservées dans PostgreSQL. Restent les images des produits et la sécurité.
> L'avancement est suivi dans [docs/ROADMAP.md](docs/ROADMAP.md).

## Auteurs

Projet réalisé en binôme par [juba02](https://github.com/juba02) et [Rose-ytv](https://github.com/Rose-ytv).

## Architecture cible

| Service | Rôle | Communication |
|---|---|---|
| catalog-service | produits et stock | REST, serveur gRPC, PostgreSQL |
| order-service | commandes | REST, client gRPC, émetteur Redis, PostgreSQL |
| delivery-service | livraisons | récepteur Redis, PostgreSQL |
| frontend | interface React | REST via la gateway |

Pile : Java 21, Spring Boot 3, Gradle, Docker, Kubernetes (minikube), Istio, Redis, PostgreSQL, GitHub Actions.

## Prérequis

Docker Desktop, minikube, kubectl, Java 21 et Node.js 22.

## Déployer sur minikube

Docker Desktop doit être lancé.

```powershell
minikube start --driver=docker --cpus=4 --memory=8192
powershell -ExecutionPolicy Bypass -File scripts/create-db-secret.ps1
kubectl apply -k k8s/base
kubectl -n shop rollout status deployment/postgres
kubectl -n shop rollout status deployment/catalog-service
kubectl -n shop rollout status deployment/order-service
kubectl -n shop rollout status deployment/delivery-service
kubectl -n shop rollout status deployment/frontend
```

Le script crée dans le cluster des mots de passe PostgreSQL tirés au hasard. Il est à lancer une seule fois, avant le premier déploiement.

Les services ne sont joignables que dans le cluster. L'accès depuis le PC passe par l'une des deux portes d'entrée ci-dessous.

### Gateway Istio

À faire une seule fois, pour installer Istio (`istioctl` tourne dans Docker, rien à installer sur le PC) :

```powershell
kubectl create namespace istio-system
docker run --rm -v "${PWD}/k8s/istio:/cfg:ro" istio/istioctl:1.32.2 manifest generate -f /cfg/install.yaml | kubectl apply -f -
kubectl -n istio-system rollout status deployment/istiod
kubectl -n istio-system rollout status deployment/istio-ingressgateway
```

Si `kubectl apply` signale une erreur au premier passage, relancer la même commande : certains objets dépendent de types créés juste avant.

Puis créer la gateway du projet et ouvrir l'accès :

```powershell
kubectl apply -k k8s/istio
kubectl -n istio-system port-forward service/istio-ingressgateway 8080:80
```

Laisser la dernière commande ouverte et aller sur <http://localhost:8080>. Les API sont sous `/api/products`, `/api/orders` et `/api/deliveries`.

### Ingress NGINX

```powershell
minikube addons enable ingress
kubectl -n ingress-nginx rollout status deployment/ingress-nginx-controller
kubectl apply -k k8s/ingress
kubectl -n ingress-nginx port-forward service/ingress-nginx-controller 8081:80
```

Laisser la dernière commande ouverte et aller sur <http://localhost:8081>.

## Lancer catalog-service seul

```powershell
docker run --rm -p 8080:8080 juba02/catalog-service:3
```

Puis ouvrir <http://localhost:8080/api/products>. Sans PostgreSQL, le service utilise une base H2 en mémoire.

Lancer les tests :

```powershell
cd catalog-service
.\gradlew.bat test
```

La même commande fonctionne dans `order-service` et `delivery-service`. Docker doit être lancé : les tests démarrent un PostgreSQL et un Redis temporaires.

## Développer le front

Avec la gateway ouverte sur le port 8080 :

```powershell
cd frontend
npm install
npm run dev
```
