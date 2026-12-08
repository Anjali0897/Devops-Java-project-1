package com.abhishek;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TaskControllerTests {

    @Test
    void seedsDefaultTasks() {
        assertEquals(4, new TaskController().list().size());
    }

    @Test
    void createsAndTogglesTask() {
        TaskController c = new TaskController();
        var created = c.create(java.util.Map.of("title", "Ship it"));
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        long id = created.getBody().id();
        assertTrue(c.toggle(id).getBody().done());
    }

    @Test
    void rejectsBlankTitle() {
        assertEquals(HttpStatus.BAD_REQUEST,
                new TaskController().create(java.util.Map.of("title", "  ")).getStatusCode());
    }

    @Test
    void deleteRemovesTask() {
        TaskController c = new TaskController();
        assertEquals(HttpStatus.NO_CONTENT, c.delete(1).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, c.delete(1).getStatusCode());
    }
}
