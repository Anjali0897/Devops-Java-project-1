# spring-boot-app (TaskFlow)

Spring Boot 3 / Java 17 task board with a modern UI.

```bash
mvn clean package
java -jar target/spring-boot-app.jar      # http://localhost:8080
docker build -t spring-boot-app:local .
docker run -p 8080:8080 spring-boot-app:local
```

| Endpoint | Description |
|----------|-------------|
| `GET /` | Web UI |
| `GET /api/tasks` | List tasks |
| `POST /api/tasks` | Create `{"title":"..."}` |
| `PUT /api/tasks/{id}/toggle` | Toggle done |
| `DELETE /api/tasks/{id}` | Delete |
| `GET /api/info` | Pod name, version, Java, uptime |
| `GET /actuator/health` | Health probe |

Tasks are stored in memory per pod (with 2 replicas each pod has its own list) — good enough for a demo.
