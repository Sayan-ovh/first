package org.example;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public enum ExecutorMode {
    SINGLE,
    FIXED,
    CACHED;

    public ExecutorService createExecutor() {
        return switch (this) {
            case SINGLE -> Executors.newSingleThreadExecutor();
            case FIXED -> Executors.newFixedThreadPool(4);
            case CACHED -> Executors.newCachedThreadPool();
        };
    }
}
