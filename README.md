# DevOps-Project-18 — Jenkins CI + Argo CD GitOps for a Java App

Flow: **GitHub → Jenkins (Maven build/test → SonarQube → Docker build & push → update manifest) → Argo CD → Kubernetes**

```
DevOps-Project-18
├── spring-boot-app-manifests   # K8s manifests watched by Argo CD
│   ├── deployment.yml
│   └── service.yml
├── spring-boot-app             # Java source + CI definition
│   ├── src/main/java/com/abhishek/StartApplication.java
│   ├── src/main/resources/{static,templates,application.properties}
│   ├── Dockerfile
│   ├── JenkinsFile
│   ├── README.md
│   └── pom.xml
└── README.md
```

## 1. Prerequisites
- Jenkins server with: JDK 17, Maven 3.9+, Docker, Git (Jenkins user in the `docker` group)
- SonarQube (e.g. `docker run -d -p 9000:9000 sonarqube:lts-community`)
- Kubernetes cluster (minikube / kind / EKS / AKS) + `kubectl` + `helm`
- Docker Hub and GitHub accounts

## 2. Jenkins setup
Credentials (Manage Jenkins → Credentials):

| ID | Type | Use |
|----|------|-----|
| `docker-cred` | Username/Password | Docker Hub login |
| `github` | Secret text | GitHub PAT (repo write) |
| `sonarqube` | Secret text | SonarQube token (My Account → Security) |

Create a **Pipeline** job → "Pipeline script from SCM" → your repo → Script Path `spring-boot-app/JenkinsFile`.
Edit the `CHANGE ME` values in the `environment` block of the JenkinsFile.

## 3. Install Argo CD with Helm
```bash
helm repo add argo https://argoproj.github.io/argo-helm
helm repo update
helm install argocd argo/argo-cd -n argocd --create-namespace

# admin password
kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}" | base64 -d

# UI on https://localhost:8080
kubectl port-forward svc/argocd-server -n argocd 8080:443
```

## 4. (Optional) Install SonarQube on Kubernetes with Helm
```bash
helm repo add sonarqube https://SonarSource.github.io/helm-chart-sonarqube
helm install sonarqube sonarqube/sonarqube -n sonarqube --create-namespace
```

## 5. Create the Argo CD application
```yaml
# argocd-app.yml  ->  kubectl apply -f argocd-app.yml
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: spring-boot-app
  namespace: argocd
spec:
  project: default
  source:
    repoURL: https://github.com/<your-user>/DevOps-Project-18.git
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

## 6. Verify
```bash
kubectl get pods,svc
minikube service spring-boot-app-service --url     # or http://<node-ip>:30007
```

## Notes
- Each build pushes `<user>/spring-boot-app:<BUILD_NUMBER>`; Jenkins commits the new tag to `deployment.yml`; Argo CD syncs it.
- If you use a GitHub webhook, make the job ignore commits that only touch `spring-boot-app-manifests/` (or contain `[skip ci]`) to avoid a build loop.
- For a private Docker Hub repo, create an `imagePullSecret` and reference it in `deployment.yml`.
