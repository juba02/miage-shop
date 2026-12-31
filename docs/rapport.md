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
| `catalog-service`, `order-service`, `delivery-service` | le code compile, les tests passent, l'image Docker se construit |
| `frontend` | le front compile et son image se construit |
| `manifests` | les fichiers Kubernetes s'assemblent, le contrat gRPC est le même des deux côtés |

Le workflow n'a que le droit de lire le dépôt et n'utilise aucun secret.

Première exécution réussie sur `main`, à la fin de l'étape 1 :

![Exécution de la CI réussie sur main](captures/etape-1-ci.png)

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

Istio en fonctionnement. L'adresse externe reste `<pending>` : minikube n'a pas de répartiteur de charge, l'accès passe par `port-forward`.

![Pods et services d'Istio](captures/etape-2-istio.png)

La même requête par la gateway Istio (port 8080), puis par l'Ingress NGINX (port 8081) :

![Produits obtenus par la gateway Istio](captures/etape-2-gateway.png)

![Produits obtenus par l'Ingress NGINX](captures/etape-2-ingress.png)

## Étape 3 : un second service, relié par gRPC (palier 14)

`order-service` gère les commandes. Quand un client ajoute un produit, il demande au catalogue de réserver le stock.

```mermaid
sequenceDiagram
  participant F as Front
  participant G as Gateway Istio
  participant O as order-service
  participant C as catalog-service
  F->>G: POST /api/orders/{id}/items
  G->>O: REST
  O->>C: gRPC ReserveStock(produit, quantité)
  C-->>O: nom, prix, stock restant
  O-->>F: commande à jour et total
```

| Requête | Réponse |
|---|---|
| `POST /api/orders` | 201, commande vide |
| `GET /api/orders/{id}` | 200, ou 404 |
| `POST /api/orders/{id}/items` | 200, commande avec la nouvelle ligne |

### Pourquoi gRPC entre les services

REST reste utilisé vers le navigateur. Entre les deux services, le contrat est écrit dans `catalog.proto` : le code du client et celui du serveur sont générés à partir du même fichier, et les messages binaires sont plus légers que du JSON.

Chaque erreur gRPC est traduite en code HTTP :

| Situation | gRPC | HTTP |
|---|---|---|
| produit inconnu | `NOT_FOUND` | 404 |
| stock insuffisant | `FAILED_PRECONDITION` | 409 |
| catalogue arrêté ou trop lent (5 s) | `UNAVAILABLE`, `DEADLINE_EXCEEDED` | 503 |

### Points d'attention

- **Stock** : la vérification et le retrait se font d'un seul bloc. Un test lance 60 réservations en parallèle pour 25 articles : 25 sont acceptées, pas une de plus.
- **Prix** : il est copié dans la commande au moment de l'ajout. Il voyage en centimes pour éviter les erreurs d'arrondi.
- **Panne** : catalogue arrêté, l'ajout répond 503 et la commande reste consultable. Dès que le pod revient, l'ajout fonctionne à nouveau.

Limites connues à ce stade : les données sont en mémoire et disparaissent avec le pod (étape 5). Avec plusieurs pods d'un service, chacun aurait ses propres données. Si le catalogue répond après le délai de 5 s, le stock est retiré sans que la ligne soit ajoutée.

### Front

Le front est une application React servie par nginx, derrière la même gateway. Il affiche les produits, leur stock et la commande en cours.

La boutique avec une commande en cours. Le bouton du produit épuisé est désactivé :

![Boutique avec une commande en cours](captures/etape-3-boutique.png)

Le stock est aussi contrôlé côté serveur. Un appel direct à l'API pour un produit épuisé est refusé en 409 :

![Refus d'un produit épuisé](captures/etape-3-stock.png)

## Étape 4 : des événements entre services (palier 15)

La livraison n'est pas appelée directement. `order-service` dépose des événements dans une liste Redis, `delivery-service` les lit à son rythme.

```mermaid
flowchart LR
  O[order-service] --> E[File interne]
  E -->|RPUSH| R[(Redis<br/>events:orders)]
  R -->|LPOP bloquant| D[delivery-service]
```

| Action du client | Événement | Effet dans la livraison |
|---|---|---|
| commande créée | `OrderCreated` | livraison en attente de paiement |
| produit ajouté | `ProductAdded` | contenu du colis |
| `PUT /api/orders/{id}/address` | `DeliveryAddressSet` | adresse |
| `POST /api/orders/{id}/payment` | `OrderPaid` | colis à préparer |

Le résultat est visible sur `GET /api/deliveries/{orderId}`. Le paiement est simulé : aucune donnée bancaire n'est demandée.

### gRPC ou événements ?

| | gRPC (commande → catalogue) | Événements (commande → livraison) |
|---|---|---|
| Réponse attendue | oui, tout de suite | non |
| Si l'autre service est arrêté | l'ajout est refusé (503) | le client ne voit rien, le traitement est repris plus tard |
| Raison du choix | il faut savoir s'il reste du stock | la livraison peut attendre |

### Pannes testées sur minikube

| Panne | Résultat |
|---|---|
| Redis arrêté | la commande est payée normalement ; ses 4 événements partent au retour de Redis |
| `delivery-service` arrêté | les 4 événements attendent dans Redis et sont traités au redémarrage |

- **Ordre** : un événement ne quitte la file interne qu'une fois accepté par Redis, donc l'ordre est conservé.
- **Doublons** : chaque événement a un identifiant. Reçu deux fois, il n'est compté qu'une fois.
- **Événement illisible** : il est mis de côté dans `events:orders:rejected` et n'arrête pas les suivants.

Limites connues à ce stade : la file interne, les livraisons et Redis sont en mémoire (étape 5). Avec `LPOP`, un événement est perdu si `delivery-service` s'arrête brutalement pendant son traitement.

### En images

Une commande payée, reçue par la livraison (adresse fictive) :

![Commande payée et colis en préparation](captures/etape-4-paiement.png)

`delivery-service` arrêté, les quatre événements d'une commande attendent dans Redis, dans l'ordre :

![Événements en attente dans Redis](captures/etape-4-redis.png)

## Étape 5 : des données conservées (palier 16)

Les données quittent la mémoire des pods pour une base PostgreSQL, dont les fichiers sont sur un volume.

```mermaid
flowchart LR
  C[catalog-service] --> P[(PostgreSQL)]
  O[order-service] --> P
  D[delivery-service] --> P
  P --> V1[PVC postgres-data]
  R[(Redis)] --> V2[PVC redis-data]
  C --> V3[PVC product-images]
  V1 --> PV1[PersistentVolume]
  V2 --> PV2[PersistentVolume]
  V3 --> PV3[PersistentVolume]
```

- **PersistentVolumeClaim** : le pod demande de la place. minikube crée le PersistentVolume correspondant. Le volume survit au pod.
- **Une base par service** : chaque service a sa base, son utilisateur et son mot de passe. Un essai de connexion du catalogue à la base des commandes est refusé.
- **Mots de passe** : tirés au hasard par `scripts/create-db-secret.ps1` et gardés dans un Secret Kubernetes, jamais dans le dépôt.
- **Tables** : créées et versionnées par Flyway au démarrage du service.
- **H2 ou PostgreSQL** : lancé seul, un service utilise une base H2 en mémoire. Dans Kubernetes, la variable `DB_URL` lui indique PostgreSQL. Le code est le même.

### Images des produits

Les images sont des fichiers sur le volume `product-images`, monté dans `catalog-service` sous `/data/images`. Le service les renvoie sur `/api/products/{id}/image`.

Au démarrage, il copie dans le volume les images qui manquent, sans jamais remplacer celles qui y sont déjà. On peut donc changer une image sans reconstruire l'image Docker : le changement reste après un redémarrage.

Le volume est en `ReadWriteOnce` : il s'attache à un seul nœud. Cela suffit sur minikube, même avec deux pods. Sur un cluster à plusieurs nœuds, il faudrait un volume partagé ou un stockage d'objets.

### Ce que la base corrige

| Limite des étapes 3 et 4 | Solution |
|---|---|
| données perdues avec le pod | PostgreSQL sur un volume |
| un seul pod possible par service | stock vérifié et retiré dans une seule requête SQL, commande verrouillée pendant sa modification |
| événements en attente perdus avec le pod | enregistrés dans la même transaction que la commande, table `outbox` |
| événement perdu si la livraison s'arrête en plein traitement | déplacé dans `events:orders:processing`, puis supprimé une fois enregistré |

### Tests sur minikube

| Test | Résultat |
|---|---|
| suppression de tous les pods après une commande | stock, commande et livraison identiques au retour |
| 2 pods par service, 40 ajouts en parallèle pour 23 articles | 23 acceptés, 17 refusés, stock à 0 |
| image modifiée sur le volume, puis pod du catalogue supprimé | le nouveau pod renvoie l'image modifiée |
| 2 pods du catalogue | les deux lisent les mêmes images |
| PostgreSQL arrêté | réponse 503, les services sont retirés du trafic sans redémarrer, puis reprennent seuls |

Limites connues : PostgreSQL et Redis n'ont qu'un seul pod. Si le catalogue répond après le délai de 5 s, le stock est retiré sans que la ligne soit ajoutée.

### En images

Tous les services de la boutique, avec PostgreSQL et Redis :

![Deployments, pods et Services du namespace shop](captures/etape-5-kubernetes.png)

Les volumes de PostgreSQL et de Redis (capture prise avant l'ajout du volume des images) :

![PersistentVolumeClaims et PersistentVolumes](captures/etape-5-volumes.png)

Les commandes payées sont identiques avant et après la suppression de tous les pods :

![Commandes conservées après suppression des pods](captures/etape-5-persistance.png)

La boutique avec les images lues sur le volume :

![Boutique avec les images des produits](captures/etape-5-images.png)
