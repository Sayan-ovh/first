package org.example;

import org.example.application.RequestDispatcher;
import org.example.application.ResultSummary;
import org.example.domain.TransferRequest;
import org.example.domain.TransferResult;

import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class OverloadDemo {
    private static final int REQUESTS = 100;
    private static final long TASK_MILLIS = 100;

    public static void main(String[] args) throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests = new RequestGenerator(bank.accountNumbers()).generate(REQUESTS);

        // два потока (до четырех), очередь на 10 заявок, при переполнении заявка отклоняется
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                2, 4, 10, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(10),
                new ThreadPoolExecutor.AbortPolicy()
        );
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers(), TASK_MILLIS);

        for (TransferRequest request : requests) {
            dispatcher.submit(request);
        }

        List<TransferResult> results = dispatcher.collectResults(10_000);
        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);

        ResultSummary summary = ResultSummary.of(results);
        System.out.println("Received: " + dispatcher.received());
        System.out.println("Accepted: " + dispatcher.submitted());
        System.out.println("Rejected by overload: " + dispatcher.rejectedByOverload());
        System.out.println("SUCCESS: " + summary.success());
        System.out.println("REJECTED (bank rules): " + summary.rejected());
        System.out.println("ERROR (technical): " + summary.errors());

        double finalTotal = bank.reports().totalBalance();
        System.out.println("Initial total: " + bank.initialTotal());
        System.out.println("Final total: " + finalTotal);
        if (Double.compare(bank.initialTotal(), finalTotal) == 0) {
            System.out.println("Bank invariant: OK");
        } else {
            System.out.println("Bank invariant: BROKEN");
        }
    }
}
