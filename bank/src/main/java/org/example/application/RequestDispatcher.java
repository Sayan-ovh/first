package org.example.application;

import org.example.domain.TransferRequest;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

public class RequestDispatcher {
    private final ExecutorService executor;
    private final TransferApplicationService transfers;

    private final AtomicInteger received = new AtomicInteger();
    private final AtomicInteger submitted = new AtomicInteger();
    private final AtomicInteger failed = new AtomicInteger();
    private final AtomicInteger started = new AtomicInteger();
    private final List<String> firstWorkers = new CopyOnWriteArrayList<>();

    public RequestDispatcher(ExecutorService executor, TransferApplicationService transfers) {
        this.executor = executor;
        this.transfers = transfers;
    }

    public void submit(TransferRequest request) {
        received.incrementAndGet();
        executor.execute(() -> run(request));
        submitted.incrementAndGet();
    }

    private void run(TransferRequest request) {
        if (started.incrementAndGet() <= 5) {
            firstWorkers.add("request " + request.id() + " -> " + Thread.currentThread().getName());
        }
        try {
            transfers.transfer(request.from(), request.to(), request.amount());
        } catch (RuntimeException e) {
            failed.incrementAndGet();
        }
    }

    public int received() {
        return received.get();
    }

    public int submitted() {
        return submitted.get();
    }

    public int failed() {
        return failed.get();
    }

    public List<String> firstWorkers() {
        return firstWorkers;
    }
}
