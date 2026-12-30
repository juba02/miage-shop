# Règles communes du projet MiageShop

Lues par les sessions Claude des deux membres du binôme.

## Avant de commencer
1. `git pull` sur `main`, puis lire `docs/ROADMAP.md`.
2. Une étape ou un service = une branche `etape-N-sujet` = une pull request. Pas de commit direct sur `main` après l'étape 0.
3. Ne pas modifier le dossier d'un service pris en charge par l'autre sans le signaler.

## Choix techniques
- Java 21, Spring Boot 3, Gradle (wrapper commité). Package racine : `fr.miage.shop`.
- Front : React + Vite, servi par nginx.
- Dockerfile multi-étapes, image finale JRE, utilisateur non-root.
- Images : `juba02/<service>:<version>` sur Docker Hub, jamais `latest`.
- Kubernetes : tout dans le namespace `shop`, manifests assemblés avec Kustomize.
- Code en anglais, documentation et commits en français.

## Ports et noms
| Service | HTTP | gRPC | Route de la gateway |
|---|---|---|---|
| catalog-service | 8080 | 9090 | `/api/products` |
| order-service | 8080 | - | `/api/orders` |
| delivery-service | 8080 | - | `/api/deliveries` |
| frontend | 8080 | - | `/` |

Liste Redis : `events:orders` (RPUSH côté émetteur ; côté récepteur, BLMOVE vers `events:orders:processing`, puis suppression après traitement).
Événements : `OrderCreated`, `ProductAdded`, `DeliveryAddressSet`, `OrderPaid`.
Champs communs : `eventId`, `type`, `version`, `occurredAt`, `payload`.

## Sécurité
- Dépôt destiné à être public : aucun mot de passe, jeton ou clé réelle. La CI lit les secrets GitHub.
- Claude ne saisit ni mot de passe ni jeton : connexions et 2FA sont faites par les membres.

## Une étape est finie quand
- les tests passent et le service répond réellement sur minikube ;
- `docs/rapport.md` explique ce qui a été fait et liste les captures à prendre ;
- `docs/ROADMAP.md` est à jour ;
- l'autre membre a relu la PR et sait l'expliquer (un devoir écrit est prévu) ;
- après fusion, un tag `palier-NN` est posé.
