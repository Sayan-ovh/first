package org.example.application;

import org.example.domain.RequestStatus;
import org.example.domain.TransferRequest;
import org.example.domain.TransferResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

public class RequestDispatcher {
    private final ExecutorService executor;
    private final TransferProcessor processor;
    private final long ioDelayMillis;

    private final AtomicInteger received = new AtomicInteger();
    private final AtomicInteger submitted = new AtomicInteger();
    private final AtomicInteger completed = new AtomicInteger();
    private final AtomicInteger rejectedByOverload = new AtomicInteger();
    private final AtomicInteger started = new AtomicInteger();

    private final Set<String> workerNames = ConcurrentHashMap.newKeySet();
    private final List<String> firstWorkers = new CopyOnWriteArrayList<>();
    private final List<PendingRequest> pendingRequests = new CopyOnWriteArrayList<>();

    private record PendingRequest(long id, Future<TransferResult> future) {
    }

    public RequestDispatcher(ExecutorService executor, TransferApplicationService transfers) {
        this(executor, transfers, 0);
    }

    public RequestDispatcher(ExecutorService executor, TransferApplicationService transfers, long ioDelayMillis) {
        this.executor = executor;
        this.processor = new TransferProcessor(transfers);
        this.ioDelayMillis = ioDelayMillis;
    }

    public boolean submit(TransferRequest request) {
        return submitTask(request.id(), () -> process(request));
    }

    public boolean submitTask(long id, Callable<TransferResult> task) {
        received.incrementAndGet();
        Future<TransferResult> future;
        try {
            future = executor.submit(() -> {
                try {
                    return task.call();
                } finally {
                    completed.incrementAndGet();
                }
            });
        } catch (RejectedExecutionException e) {
            // пул не смог принять задачу: это отказ из-за перегрузки, а не отказ банка
            rejectedByOverload.incrementAndGet();
            return false;
        }
        pendingRequests.add(new PendingRequest(id, future));
        submitted.incrementAndGet();
        return true;
    }

    private TransferResult process(TransferRequest request) throws InterruptedException {
        workerNames.add(Thread.currentThread().getName());
        if (started.incrementAndGet() <= 5) {
            firstWorkers.add("request " + request.id() + " -> " + Thread.currentThread().getName());
        }
        if (ioDelayMillis > 0) {
            Thread.sleep(ioDelayMillis);
        }
        return processor.process(request);
    }

    // для каждой принятой заявки возвращаем ровно один результат
    public List<TransferResult> collectResults(long timeoutMillis) {
        List<TransferResult> results = new ArrayList<>();
        for (PendingRequest pending : pendingRequests) {
            results.add(resultOf(pending, timeoutMillis));
        }
        return results;
    }

    private TransferResult resultOf(PendingRequest pending, long timeoutMillis) {
        try {
            return pending.future().get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            return new TransferResult(pending.id(), RequestStatus.ERROR,
                    "technical error: " + e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new TransferResult(pending.id(), RequestStatus.ERROR,
                    "interrupted while waiting for the result");
        } catch (TimeoutException e) {
            pending.future().cancel(true);
            return new TransferResult(pending.id(), RequestStatus.ERROR,
                    "timeout after " + timeoutMillis + " ms");
        }
    }

    public int received() {
        return received.get();
    }

    public int submitted() {
        return submitted.get();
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

    public int rejectedByOverload() {
        return rejectedByOverload.get();
    }

    public List<String> firstWorkers() {
        return firstWorkers;
    }
}
