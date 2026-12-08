package com.abhishek;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final Map<Long, Task> tasks = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();

    public TaskController() {
        add("Commit code to GitHub", true);
        add("Jenkins builds with Maven", true);
        add("SonarQube quality gate", false);
        add("Argo CD syncs to Kubernetes", false);
    }

    @GetMapping
    public List<Task> list() {
        List<Task> result = new ArrayList<>(tasks.values());
        result.sort(Comparator.comparingLong(Task::id));
        return result;
    }

    @PostMapping
    public ResponseEntity<Task> create(@RequestBody Map<String, String> body) {
        String title = body.getOrDefault("title", "").trim();
        if (title.isEmpty() || title.length() > 120) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(add(title, false));
    }

    @PutMapping("/{id}/toggle")
    public ResponseEntity<Task> toggle(@PathVariable long id) {
        Task updated = tasks.computeIfPresent(id, (k, t) -> t.withDone(!t.done()));
        return updated == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        return tasks.remove(id) == null
                ? ResponseEntity.notFound().build()
                : ResponseEntity.noContent().build();
    }

    private Task add(String title, boolean done) {
        long id = ids.incrementAndGet();
        Task task = new Task(id, title, done);
        tasks.put(id, task);
        return task;
    }
}
