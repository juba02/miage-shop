# Rapport du projet MiageShop

Complété à chaque étape. Captures dans `docs/captures/`, nommées `etape-N-sujet.png`.

## Étape 0 : mise en place

Dépôt commun, conventions partagées et cluster Kubernetes local avec minikube.

Le nœud `minikube` est prêt :

![Nœud minikube à l'état Ready](captures/etape-0-noeud.png)

Le namespace `shop` regroupe tous les objets du projet :

![Namespace shop actif](captures/etape-0-namespace.png)

## Étape 1 : un premier service (palier 10)

`catalog-service` expose le catalogue en REST avec Spring Boot 3 et Java 21. Les produits sont en mémoire ; PostgreSQL les remplacera à l'étape 5.

| Requête | Réponse |
|---|---|
| `GET /api/products` | 200, liste des produits |
| `GET /api/products/{id}` | 200, ou 404 si le produit n'existe pas |
| `GET /actuator/health/liveness` et `/readiness` | 200, pour les sondes Kubernetes |

Le Dockerfile a deux étapes : la première compile avec le JDK, la seconde ne garde que le JRE et le jar. L'image finale ne contient ni Gradle ni le code source, et le processus tourne avec un utilisateur non-root (uid 10001).

L'image construite en local occupe 502 Mo sur le disque, pour 137 Mo de contenu compressé :

![Image catalog-service en local](captures/etape-1-image-locale.png)

Elle est publiée sur Docker Hub sous le nom `juba02/catalog-service:1` :

![Image catalog-service sur Docker Hub](captures/etape-1-docker-hub.png)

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

Le Deployment, son pod et le Service en fonctionnement :

![Deployment, pod et Service dans le namespace shop](captures/etape-1-kubernetes.png)

L'API répond dans le navigateur en passant par le Service :

![Réponse JSON de /api/products](captures/etape-1-navigateur.png)

### Intégration continue

`.github/workflows/ci.yml` s'exécute à chaque pull request et à chaque arrivée sur `main` :

| Tâche | Ce qu'elle vérifie |
|---|---|
| `catalog-service` | le code compile, les tests passent, l'image Docker se construit |
| `manifests` | les fichiers Kubernetes s'assemblent sans erreur |

Le workflow n'a que le droit de lire le dépôt et n'utilise aucun secret.

Capture à prendre :
- [ ] CI verte sur GitHub (`etape-1-ci.png`)

## Étape 2 : une porte d'entrée unique (palier 12)

Le Service du catalogue passe de NodePort à ClusterIP : il n'est plus joignable directement de l'extérieur. Toutes les requêtes entrent par une gateway, qui choisit le service selon le chemin. Les prochains services s'ajouteront derrière la même adresse.

```mermaid
flowchart LR
  N[Navigateur] --> I[Ingress NGINX]
  N --> G[Gateway Istio]
  I -->|/api/products| S[Service catalog-service]
  G -->|/api/products| S
  S --> P[Pod]
```

Les deux solutions ont été mises en place l'une après l'autre :

| | Ingress NGINX | Gateway Istio |
|---|---|---|
| Fichiers | `k8s/ingress/` | `k8s/istio/` |
| Port ouvert | par le contrôleur | par l'objet `Gateway` |
| Routes | dans l'objet `Ingress` | dans l'objet `VirtualService` |
| Au-delà des routes | peu de choses en standard | mTLS, répartition par version, droits d'accès |

La suite du projet utilise Istio : la même brique servira à chiffrer les échanges entre services à l'étape 6. L'Ingress reste dans le dépôt pour la comparaison.

Résultats obtenus sur minikube, identiques par les deux portes :

| Requête | Réponse |
|---|---|
| `/api/products` et `/api/products/1` | 200 |
| `/api/products/999` | 404, produit inconnu |
| `/autre` | 404, aucune route |
| `/actuator/health` | 404, les sondes ne sont pas exposées |
| `/api/products` sans aucun pod | 503, puis 200 quand le pod est revenu |

Captures à prendre :
- [ ] pods et services d'Istio (`etape-2-istio.png`)
- [ ] réponse par la gateway Istio (`etape-2-gateway.png`)
- [ ] réponse par l'Ingress NGINX (`etape-2-ingress.png`)
