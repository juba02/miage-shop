# Rapport du projet MiageShop

Complété à chaque étape. Captures dans `docs/captures/`, nommées `etape-N-sujet.png`.

## Étape 0 : mise en place

Dépôt commun, conventions partagées et cluster Kubernetes local avec minikube.

Captures à prendre :
- [ ] `kubectl get nodes` : nœud `minikube` à l'état `Ready`
- [ ] `kubectl get namespace shop`

## Étape 1 : un premier service (palier 10)

`catalog-service` expose le catalogue en REST avec Spring Boot 3 et Java 21. Les produits sont en mémoire ; PostgreSQL les remplacera à l'étape 5.

| Requête | Réponse |
|---|---|
| `GET /api/products` | 200, liste des produits |
| `GET /api/products/{id}` | 200, ou 404 si le produit n'existe pas |
| `GET /actuator/health/liveness` et `/readiness` | 200, pour les sondes Kubernetes |

Le Dockerfile a deux étapes : la première compile avec le JDK, la seconde ne garde que le JRE et le jar. L'image finale ne contient ni Gradle ni le code source, et le processus tourne avec un utilisateur non-root (uid 10001).

L'image est publiée sur Docker Hub : `juba02/catalog-service:1`.

### Déploiement sur Kubernetes

`k8s/base/catalog-service.yaml` contient deux objets :

- **Deployment** : garde en permanence le nombre de pods demandé. Un pod supprimé est recréé automatiquement.
- **Service** (NodePort) : donne au catalogue un nom et une adresse stables, `catalog-service:8080`, et répartit les requêtes entre les pods prêts.

| Sonde | Question posée | En cas d'échec |
|---|---|---|
| startup | Java a-t-il fini de démarrer ? | redémarrage après 60 s |
| readiness | le pod peut-il recevoir des requêtes ? | retiré du Service |
| liveness | l'application est-elle encore vivante ? | conteneur redémarré |

Le conteneur est limité à 512 Mi de mémoire et 1 CPU. Il tourne sans root, sans capacités Linux et sans élévation de privilèges.

Reste à faire : CI (build et tests).

Captures à prendre :
- [ ] `docker images juba02/catalog-service`
- [ ] page de l'image sur Docker Hub
- [ ] JSON de `/api/products` dans le navigateur
- [ ] `kubectl get deploy,pods,svc -n shop`
- [ ] CI verte sur GitHub
