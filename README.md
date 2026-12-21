# MediPlan-Microservices

## Gestion de rendez-vous médicaux

## Objectif

Développer une application simplifiée de gestion des rendez-vous médicaux permettant aux patients de consulter les médecins disponibles, de réserver, consulter et annuler un rendez-vous.

L'objectif principal est de mettre en œuvre une architecture microservices complète : services REST conteneurisés, déployés dans Kubernetes, derrière une gateway, avec une base de données et une communication entre services.

## Architecture

```text
                           Client (navigateur, curl)
                                     │
                                     ▼
                ┌──────────────────────────────────────────────┐
                │            Gateway NGINX Ingress              │
                │  /appointments      /doctors    /notifications│
                └──────┬───────────────────┬──────────────┬─────┘
                       │                   │              │
                       ▼                   ▼              │
           appointment-service ──REST──► doctor-service ──► PostgreSQL
               (port 8080)   vérifie que   (port 8081)     (port 5432)
                    │        le médecin                   │
                    │          existe                     │
                    │ publie les événements               │
                    ▼                                     ▼
                  Redis ─────── lecture ──────► notification-service
               (port 6379)     (consumer group)      (port 8082)
       stream « appointment-events »
```

| Microservice | Rôle | Statut |
|---|---|---|
| `appointment-service` | Création, consultation et annulation des rendez-vous. Vérifie l'existence du médecin auprès de `doctor-service` | ✅ Fait |
| `doctor-service` | Gestion des médecins et de leurs spécialités, stockés dans PostgreSQL | ✅ Fait |
| `notification-service` | Réception des événements de rendez-vous via Redis et simulation des notifications | ✅ Fait |
| `patient-service` | Gestion des patients | ⏳ Prévu |

### Communication entre les services

- **REST (synchrone)** : à la création d'un rendez-vous, `appointment-service` appelle `doctor-service` (`GET /doctors/{id}`) pour vérifier que le médecin existe. Dans Kubernetes, l'appel passe par le nom du Service : `http://doctor-service:8081`.
  - médecin existant : rendez-vous créé (201), nom du médecin récupéré automatiquement ;
  - médecin inexistant : 400 ;
  - `doctor-service` indisponible : 503.
- **Événements (asynchrone)** : à chaque création ou annulation, `appointment-service` publie un événement (`APPOINTMENT_CREATED` ou `APPOINTMENT_CANCELLED`) dans le stream Redis `appointment-events`, sans attendre de réponse. `notification-service` lit ces événements via le consumer group `notification-group` et génère la notification correspondante.
  - si `notification-service` est arrêté, les rendez-vous sont quand même créés : les événements restent dans Redis et sont traités à son redémarrage ;
  - si Redis est indisponible, le rendez-vous est quand même créé, seul l'événement est perdu.

## Technologies utilisées

- **Java 21 / Spring Boot** : développement des microservices REST
- **Gradle** : compilation et gestion des dépendances
- **Spring Data JPA** : accès à la base de données
- **PostgreSQL** : persistance des médecins
- **Docker** : conteneurisation de chaque microservice (Dockerfile multi-étapes)
- **Docker Buildx** : images multi-architecture (`linux/amd64` et `linux/arm64`)
- **Docker Hub** : publication des images
- **Docker Compose** : base PostgreSQL pour le développement local
- **Kubernetes / Minikube** : Deployments, Services, PersistentVolumeClaim, Secret
- **NGINX Ingress** : gateway et routage des requêtes
- **Redis (Streams)** : liste d'événements entre `appointment-service` et `notification-service` (Spring Data Redis)
- **GitHub** : code source, branches de fonctionnalités et Pull Requests

En cours ou prévu : sécurité du cluster (RBAC, sécurisation du registre, mTLS), front-end.

## Structure du dépôt

```text
MediPlan-Microservices/
├── appointment-service/        # Code, build.gradle, Dockerfile
├── doctor-service/             # Code, build.gradle, Dockerfile
├── notification-service/       # Code, build.gradle, Dockerfile
├── kubernetes/
│   ├── deployments/            # Deployments des microservices
│   ├── services/               # Services Kubernetes des microservices
│   ├── postgres/               # Deployment, Service et volume de PostgreSQL
│   ├── redis/                  # Deployment et Service de Redis
│   └── ingress-nginx.yaml      # Gateway NGINX Ingress
├── docker-compose.yml          # PostgreSQL en local
├── .env.example                # Modèle de configuration locale
└── README.md
```

Chaque microservice possède son propre code source, son fichier Gradle et son Dockerfile. Le dossier `kubernetes/` regroupe tous les fichiers YAML de déploiement.

## Images Docker

| Service | Image |
|---|---|
| `appointment-service` | `diall151/appointment-service:1.2` |
| `doctor-service` | `mamita21/mediplan-doctor:2.1` |
| `notification-service` | `diall151/notification-service:1.0` |

## Lancer le projet sur Minikube

Prérequis : Docker, Minikube et kubectl.

```bash
minikube start
minikube addons enable ingress
```

Créer le Secret du mot de passe PostgreSQL. Il n'est pas versionné dans le dépôt :

```bash
kubectl create secret generic postgres-secret --from-literal=password=<mot_de_passe>
```

Déployer PostgreSQL et Redis, puis les microservices et la gateway :

```bash
kubectl apply -f kubernetes/postgres/
kubectl apply -f kubernetes/redis/
kubectl apply -f kubernetes/deployments/
kubectl apply -f kubernetes/services/
kubectl apply -f kubernetes/ingress-nginx.yaml
kubectl get pods
```

Une fois tous les pods en `Running`, ouvrir l'accès à la gateway dans un terminal séparé, laissé ouvert :

```bash
minikube tunnel
```

L'application est alors accessible sur :

- http://127.0.0.1/doctors
- http://127.0.0.1/appointments
- http://127.0.0.1/notifications

`minikube tunnel` est à relancer après chaque `minikube start`.

## API

### doctor-service

| Méthode | Route | Description |
|---|---|---|
| GET | `/doctors` | Liste des médecins |
| GET | `/doctors/{id}` | Détail d'un médecin (404 s'il n'existe pas) |
| POST | `/doctors` | Ajouter un médecin |

Exemple :

```bash
curl -X POST http://127.0.0.1/doctors -H "Content-Type: application/json" \
  -d '{"nom":"Dr Diop","specialite":"Cardiologie"}'
```

### appointment-service

| Méthode | Route | Description |
|---|---|---|
| GET | `/appointments` | Liste des rendez-vous |
| GET | `/appointments/{id}` | Détail d'un rendez-vous |
| POST | `/appointments` | Créer un rendez-vous (vérifie le médecin) |
| DELETE | `/appointments/{id}` | Annuler un rendez-vous |

Exemple :

```bash
curl -X POST http://127.0.0.1/appointments -H "Content-Type: application/json" \
  -d '{"patientName":"Fatou Sow","doctorId":1,"dateTime":"2026-12-05T10:00"}'
```

### notification-service

| Méthode | Route | Description |
|---|---|---|
| GET | `/notifications` | Liste des notifications générées à partir des événements Redis |

Événements publiés dans le stream `appointment-events` :

| Type | Déclencheur | Champs |
|---|---|---|
| `APPOINTMENT_CREATED` | Création d'un rendez-vous | `appointmentId`, `patientName`, `doctorName`, `dateTime`, `occurredAt` |
| `APPOINTMENT_CANCELLED` | Annulation d'un rendez-vous | `appointmentId`, `patientName`, `doctorName`, `dateTime`, `occurredAt` |

Pour consulter les événements directement dans Redis :

```bash
kubectl exec -it deploy/redis -- redis-cli XRANGE appointment-events - +
```

## Feuille de route

- [x] Premier microservice REST (`appointment-service`)
- [x] Dockerfile et images Docker multi-architecture
- [x] Publication des images sur Docker Hub
- [x] Déploiement et Services Kubernetes
- [x] Deuxième microservice (`doctor-service`)
- [x] Gateway NGINX Ingress
- [x] Communication REST entre `appointment-service` et `doctor-service`
- [x] PostgreSQL pour `doctor-service`, en local et dans Kubernetes
- [x] Événements avec Redis et `notification-service`
- [ ] `patient-service`
- [ ] Sécurisation du cluster (RBAC, sécurisation du registre, mTLS)
- [ ] Front-end
- [ ] Options : gRPC, déploiement cloud

## Auteurs

- Mamadou Korka Diallo
- Ndeye Coumba Thiam