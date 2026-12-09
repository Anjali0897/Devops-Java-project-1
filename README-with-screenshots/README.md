# End-to-End CI/CD Pipeline with GitOps (Argo CD)

A complete DevOps pipeline for a Java Spring Boot app. Every code change is built, tested, scanned for quality and vulnerabilities, packaged as a Docker image, and deployed to Kubernetes through GitOps. Prometheus and Grafana monitor the cluster.

## Architecture

![End-to-end CI/CD pipeline with GitOps (Argo CD) architecture: GitHub, Jenkins CI, Docker Hub, Argo CD, Kubernetes, Prometheus and Grafana](docs/images/00-architecture.png)

| Layer | Tool | Role |
|-------|------|------|
| Source control | GitHub | Holds the code and the Kubernetes manifests |
| CI | Jenkins | Runs the pipeline on every build |
| Build | Maven, JDK 17 | Compiles, tests and packages the jar |
| Code quality | SonarQube | Static analysis and quality gate |
| Security | Trivy | Scans the Docker image for vulnerabilities |
| Registry | Docker Hub | Stores the built images |
| CD (GitOps) | Argo CD | Syncs the cluster to what is in Git |
| Orchestration | Kubernetes (k3s), Helm | Runs the app, installs Argo CD and monitoring |
| Monitoring | Prometheus, Grafana | Cluster and pod metrics |

## The application: TaskFlow

A small Spring Boot 3 (Java 17) task board with a modern UI. It shows which pod served the request, which makes Kubernetes load balancing visible.

| Endpoint | Description |
|----------|-------------|
| `GET /` | Web UI |
| `GET /api/tasks` | List tasks |
| `POST /api/tasks` | Create a task |
| `PUT /api/tasks/{id}/toggle` | Mark done or not done |
| `DELETE /api/tasks/{id}` | Delete a task |
| `GET /api/info` | Pod name, version, Java version, uptime |
| `GET /actuator/health` | Health probe used by Kubernetes |

Tasks are stored in memory, so each pod keeps its own list.

## Repository structure

```
.
├── spring-boot-app-manifests      # Kubernetes manifests watched by Argo CD
│   ├── deployment.yml
│   └── service.yml
├── spring-boot-app                # Application and CI definition
│   ├── src/main/java/com/abhishek # StartApplication, Task, TaskController, InfoController
│   ├── src/main/resources         # static/index.html, templates, application.properties
│   ├── src/test/java/com/abhishek # TaskControllerTests
│   ├── Dockerfile
│   ├── JenkinsFile
│   └── pom.xml
├── docs/images                    # Screenshots used in this README
└── README.md
```

## Step by step

### 1. Prepare the Jenkins server
- Install JDK 17, Maven, Docker and Git.
- Add the Jenkins user to the Docker group and restart Jenkins:
  ```bash
  sudo usermod -aG docker jenkins
  sudo systemctl restart jenkins
  ```
- Run SonarQube in Docker:
  ```bash
  docker run -d --name sonarqube --restart unless-stopped -p 9000:9000 sonarqube:lts-community
  ```
- Add these credentials in Jenkins (Manage Jenkins, Credentials):

  | ID | Type | Purpose |
  |----|------|---------|
  | `docker-cred` | Username and password | Docker Hub login |
  | `github` | Secret text | GitHub access token |
  | `sonarqube` | Secret text | SonarQube token |

- Register SonarQube in Manage Jenkins, System, SonarQube servers with the name `mysonar` and URL `http://localhost:9000`.

### 2. Run the Jenkins pipeline
Create a Pipeline job that reads the script from SCM, with the script path `spring-boot-app/JenkinsFile`.

![Jenkins stage view showing all stages green](docs/images/01-jenkins-pipeline.png)

| Stage | What it does |
|-------|--------------|
| build | Compiles the code with Maven |
| Test | Runs the unit tests |
| CQA | Code quality analysis with SonarQube |
| QualityGate | Waits for the SonarQube quality gate result |
| docker-images | Builds the Docker image |
| Trivy | Scans the image for HIGH and CRITICAL vulnerabilities |
| Registry | Pushes the image to Docker Hub |

Build #15 passed every stage. The Trivy stage is the slowest on average (about 4 minutes) because it downloads its vulnerability database the first time.

### 3. Create the Kubernetes cluster
Use a separate server from Jenkins, with at least 2 vCPU and 4 GB RAM, and install k3s and Helm:

```bash
curl -sfL https://get.k3s.io | sh -
mkdir -p ~/.kube
sudo cp /etc/rancher/k3s/k3s.yaml ~/.kube/config
sudo chown $USER ~/.kube/config
kubectl get nodes

curl https://raw.githubusercontent.com/helm/helm/main/scripts/get-helm-3 | bash
```

### 4. Install Argo CD with Helm
```bash
helm repo add argo https://argoproj.github.io/argo-helm
helm repo update
helm install argocd argo/argo-cd -n argocd --create-namespace

# make the UI reachable from a browser
kubectl patch svc argocd-server -n argocd -p '{"spec": {"type": "NodePort"}}'
kubectl get svc argocd-server -n argocd

# admin password (user: admin)
kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}" | base64 -d
```

![Argo CD pods starting in the argocd namespace](docs/images/02-argocd-install.png)

The pods show `PodInitializing` for the first minute and then become `1/1 Running`.

### 5. Create the Argo CD application
In the Argo CD UI choose New App and fill in:

| Field | Value |
|-------|-------|
| Application name | `java-spring-boot` |
| Project | `default` |
| Sync policy | Automatic, with Prune and Self Heal |
| Repository URL | `https://github.com/Anjali0897/Devops-Java-project-1.git` |
| Revision | `main` |
| Path | `spring-boot-app-manifests` |
| Cluster URL | `https://kubernetes.default.svc` |
| Namespace | `default` |

The same thing as a manifest:

```yaml
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: java-spring-boot
  namespace: argocd
spec:
  project: default
  source:
    repoURL: https://github.com/Anjali0897/Devops-Java-project-1.git
    targetRevision: main
    path: spring-boot-app-manifests
  destination:
    server: https://kubernetes.default.svc
    namespace: default
  syncPolicy:
    automated:
      prune: true
      selfHeal: true
```

Argo CD reads the manifests from Git and creates the service, deployment and pods. The application shows **Healthy** and **Synced**.

![Argo CD application tree: service, deployment, replica set and two pods, all healthy](docs/images/03-argocd-app-synced.png)

### 6. Verify the deployment
```bash
kubectl get pods,svc
```

![kubectl output showing two running pods and the NodePort service on 30007](docs/images/04-kubectl-pods-svc.png)

Two pods are `Running` and the service listens on NodePort **30007**. Open `http://<server-ip>:30007` (the port must be open in the security group).

![TaskFlow web UI served by a Kubernetes pod](docs/images/05-taskflow-app.png)

The "Served by pod" card shows the pod name, so refreshing the page shows requests spread across both replicas.

### 7. Monitor with Prometheus and Grafana
```bash
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm repo update
helm install monitoring prometheus-community/kube-prometheus-stack \
  -n monitoring --create-namespace --set grafana.service.type=NodePort

kubectl get svc -n monitoring monitoring-grafana
kubectl get secret -n monitoring monitoring-grafana -o jsonpath="{.data.admin-password}" | base64 -d
```

![Grafana Kubernetes dashboard with workloads, pods, CPU, memory and network](docs/images/06-grafana-dashboard.png)

The cluster has 2 nodes, 23 workloads and 34 pods. The namespaces in use are `kube-system`, `argocd`, `default` (the app) and the monitoring stack.

![Grafana node detail table with pod count, CPU and memory per node](docs/images/07-grafana-nodes.png)

CPU and memory use are low on both nodes, so the cluster has plenty of room for more workloads.

## Results

- Jenkins runs build, test, quality gate, image scan and registry push on every run.
- The image is stored in Docker Hub and deployed to Kubernetes by Argo CD from Git.
- Two replicas run behind a NodePort service, with health probes.
- Grafana shows live cluster and pod metrics.

## Problems solved

| Problem | Cause | Fix |
|---------|-------|-----|
| Maven: no POM in directory | The pom is in `spring-boot-app/` | Use `dir('spring-boot-app')` or `-f spring-boot-app/pom.xml` |
| `docker build` failed | Path pointed at the Dockerfile instead of the folder | `docker build -t <image> spring-boot-app` |
| Docker permission denied in Jenkins | Jenkins user not in the docker group | `usermod -aG docker jenkins`, restart Jenkins |
| Server froze at the Trivy stage | Out of memory on a small server | Added swap, lighter Trivy flags, separate server for Kubernetes |
| SonarQube container exited | Killed when the server froze | `docker start`, plus `--restart unless-stopped` |
| Sonar scan timed out | Public IP changed or port blocked | Use `http://localhost:9000` in Jenkins |
| Argo CD UI unreachable | Service type was ClusterIP | Patched the service to NodePort |
| Argo CD form: Path is required | Path field left empty | Set it to `spring-boot-app-manifests` |

## Next steps

- Add a Jenkins stage that commits the new image tag to `deployment.yml`, so Argo CD deploys each build automatically (add `[skip ci]` to that commit message to avoid a build loop).
- Expose Micrometer metrics so the app appears in Prometheus.
- Store tasks in a database such as PostgreSQL instead of memory.
- Use an Elastic IP and a domain with HTTPS.

## Author

Anjali ([@Anjali0897](https://github.com/Anjali0897))
