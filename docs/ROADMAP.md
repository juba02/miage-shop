# Feuille de route

Rendu : **dimanche 17 janvier 2027**. Calendrier recalé le 29 décembre 2026.

| Étape | Palier | Dates | Contenu | État |
|---|---|---|---|---|
| 0 | - | 29 déc. | Dépôt, règles communes, minikube | fait |
| 1 | 10 | 30 → 31 déc. | catalog-service, Dockerfile, Docker Hub, Deployment + Service, CI | fait, exécution de la CI sur GitHub à confirmer |
| 2 | 12 | 1 → 2 janv. | Ingress NGINX puis gateway Istio | fait, à relire |
| 3 | 14 | 3 → 5 janv. | order-service, REST puis gRPC ; début du front | fait, à relire |
| 4 | 15 | 6 → 7 janv. | Redis, événements, delivery-service | fait, à relire |
| 5 | 16 | 8 → 9 janv. | H2 puis PostgreSQL, PV/PVC, images sur volume | PostgreSQL et volumes faits, à relire ; images des produits à faire |
| 6 | 18 | 10 → 12 janv. | RBAC, mTLS, NetworkPolicy, Trivy | à faire |
| 7 | 20 | 13 → 14 janv. | GKE (bonus) | à faire |
| 8 | rendu | 15 → 17 janv. | Rapport, captures, mail | à faire |

En cas de retard, sacrifier l'étape 7 (bonus) avant l'étape 6.

## Répartition
Mise à jour le 30 décembre : juba02 avance sur les étapes 2 à 5, Rose-ytv reprend ensuite le projet.

Répartition proposée au départ :
- Membre A : catalog-service, gRPC serveur, base de données, cloud
- Membre B : order-service, Redis, delivery-service, front
- Ensemble : gateway, sécurité, rapport

## À faire par chaque membre
- [ ] Compte GitHub avec 2FA
- [ ] Compte Docker Hub avec 2FA, puis `docker login`
- [ ] Labs Google Skills Boost (individuels) et capture du profil
- [ ] Ligne du tableau « TPs / Evaluation projets »
