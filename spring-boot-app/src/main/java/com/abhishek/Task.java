package com.abhishek;

public record Task(long id, String title, boolean done) {
    public Task withDone(boolean value) {
        return new Task(id, title, value);
    }
}
