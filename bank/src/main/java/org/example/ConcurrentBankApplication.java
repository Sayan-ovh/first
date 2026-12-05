package org.example;

import org.example.application.RequestDispatcher;
import org.example.application.ResultSummary;
import org.example.domain.RequestStatus;
import org.example.domain.TransferRequest;
import org.example.domain.TransferResult;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class ConcurrentBankApplication {
    private static final int REQUESTS = 1000;
    private static final long IO_DELAY_MILLIS = 1;
    private static final long SIMULATION_DELAY_MILLIS = 10;
    private static final long FAILING_TASK_ID = 1001;
    private static final long SLOW_TASK_ID = 1002;
    private static final long SLOW_TASK_MILLIS = 3000;
    private static final long RESULT_TIMEOUT_MILLIS = 1000;

    public static void main(String[] args) throws InterruptedException {
        if (args.length > 0 && args[0].equalsIgnoreCase("compare")) {
            compareModes();
        } else {
            ExecutorMode mode = ExecutorMode.FIXED;
            if (args.length > 0) {
                mode = ExecutorMode.valueOf(args[0].toUpperCase());
            }
            runSimulation(mode);
        }
    }

    private static void compareModes() throws InterruptedException {
        System.out.println("mode    time ms   workers   pending after submit");
        for (ExecutorMode mode : ExecutorMode.values()) {
            ExperimentResult result = runOnce(mode, IO_DELAY_MILLIS);
            System.out.println(String.format("%-7s %-9d %-9d %d",
                    mode, result.millis(), result.workers(), result.pendingAfterSubmit()));
        }
    }

    private static ExperimentResult runOnce(ExecutorMode mode, long delayMillis) throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests = new RequestGenerator(bank.accountNumbers()).generate(REQUESTS);
        ExecutorService executor = mode.createExecutor();
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers(), delayMillis);

        long start = System.nanoTime();
        for (TransferRequest request : requests) {
            dispatcher.submit(request);
        }
        int pendingAfterSubmit = dispatcher.pending();
        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);
        long millis = (System.nanoTime() - start) / 1_000_000;

        return new ExperimentResult(mode, millis, dispatcher.workerCount(), pendingAfterSubmit, dispatcher, bank);
    }

    private record ExperimentResult(
            ExecutorMode mode,
            long millis,
            int workers,
            int pendingAfterSubmit,
            RequestDispatcher dispatcher,
            SimulatedBank bank) {
    }

    private static void runSimulation(ExecutorMode mode) throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests = new RequestGenerator(bank.accountNumbers()).generate(REQUESTS);

        ExecutorService executor = mode.createExecutor();
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        RequestDispatcher dispatcher =
                new RequestDispatcher(executor, bank.transfers(), SIMULATION_DELAY_MILLIS);
        ProgressMonitor monitor =
                new ProgressMonitor(dispatcher, bank.reports(), bank.initialTotal());

        ScheduledFuture<?> monitorTask = scheduler.scheduleAtFixedRate(monitor, 0, 1, TimeUnit.SECONDS);

        for (TransferRequest request : requests) {
            dispatcher.submit(request);
        }
        // две тестовые задачи: одна падает с исключением, другая долго ждет
        dispatcher.submitTask(FAILING_TASK_ID, () -> {
            throw new IllegalStateException("test technical failure");
        });
        dispatcher.submitTask(SLOW_TASK_ID, () -> {
            Thread.sleep(SLOW_TASK_MILLIS);
            return new TransferResult(SLOW_TASK_ID, RequestStatus.SUCCESS, "slow task finished");
        });

        List<TransferResult> results = dispatcher.collectResults(RESULT_TIMEOUT_MILLIS);

        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);
        monitorTask.cancel(false);
        scheduler.shutdown();
        scheduler.awaitTermination(1, TimeUnit.MINUTES);

        System.out.println("Mode: " + mode);
        System.out.println("Received: " + dispatcher.received());
        System.out.println("Submitted: " + dispatcher.submitted());
        System.out.println("Rejected by overload: " + dispatcher.rejectedByOverload());
        for (String line : dispatcher.firstWorkers()) {
            System.out.println(line);
        }

        ResultSummary summary = ResultSummary.of(results);
        System.out.println("Results: " + results.size());
        System.out.println("SUCCESS: " + summary.success());
        System.out.println("REJECTED (bank rules): " + summary.rejected());
        printReasons(summary.rejectionReasons());
        System.out.println("ERROR (technical): " + summary.errors());
        printReasons(summary.errorReasons());
        printInvariant(bank);
    }

    private static void printInvariant(SimulatedBank bank) {
        double finalTotal = bank.reports().totalBalance();
        System.out.println("Initial total: " + bank.initialTotal());
        System.out.println("Final total: " + finalTotal);
        if (Double.compare(bank.initialTotal(), finalTotal) == 0) {
            System.out.println("Bank invariant: OK");
        } else {
            System.out.println("Bank invariant: BROKEN");
        }
    }

    private static void printReasons(Map<String, Integer> reasons) {
        for (Map.Entry<String, Integer> entry : reasons.entrySet()) {
            System.out.println("    " + entry.getKey() + ": " + entry.getValue());
        }
    }
}
