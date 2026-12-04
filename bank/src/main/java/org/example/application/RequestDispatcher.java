package org.example.application;

import org.example.domain.TransferRequest;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

public class RequestDispatcher {
    private final ExecutorService executor;
    private final TransferApplicationService transfers;
    private final long ioDelayMillis;

    private final AtomicInteger received = new AtomicInteger();
    private final AtomicInteger submitted = new AtomicInteger();
    private final AtomicInteger failed = new AtomicInteger();
    private final AtomicInteger completed = new AtomicInteger();
    private final AtomicInteger started = new AtomicInteger();

    private final Set<String> workerNames = ConcurrentHashMap.newKeySet();
    private final List<String> firstWorkers = new CopyOnWriteArrayList<>();

    public RequestDispatcher(ExecutorService executor, TransferApplicationService transfers) {
        this(executor, transfers, 0);
    }

    public RequestDispatcher(ExecutorService executor, TransferApplicationService transfers, long ioDelayMillis) {
        this.executor = executor;
        this.transfers = transfers;
        this.ioDelayMillis = ioDelayMillis;
    }

    public void submit(TransferRequest request) {
        received.incrementAndGet();
        executor.execute(() -> run(request));
        submitted.incrementAndGet();
    }

    private void run(TransferRequest request) {
        workerNames.add(Thread.currentThread().getName());
        if (started.incrementAndGet() <= 5) {
            firstWorkers.add("request " + request.id() + " -> " + Thread.currentThread().getName());
        }
        try {
            if (ioDelayMillis > 0) {
                Thread.sleep(ioDelayMillis);
            }
            transfers.transfer(request.from(), request.to(), request.amount());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            failed.incrementAndGet();
        } catch (RuntimeException e) {
            failed.incrementAndGet();
        } finally {
            completed.incrementAndGet();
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

    public int completed() {
        return completed.get();
    }

    // сколько принятых заявок еще не завершилось
    public int pending() {
        return submitted.get() - completed.get();
    }

    public int workerCount() {
        return workerNames.size();
    }

    public List<String> firstWorkers() {
        return firstWorkers;
    }
}
