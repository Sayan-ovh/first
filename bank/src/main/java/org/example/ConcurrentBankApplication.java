package org.example;

import org.example.application.RequestDispatcher;
import org.example.domain.TransferRequest;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ConcurrentBankApplication {
    private static final int REQUESTS = 1000;

    public static void main(String[] args) throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests =
                new RequestGenerator(bank.accountNumbers()).generate(REQUESTS);

        ExecutorService executor = Executors.newFixedThreadPool(4);
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers());

        for (TransferRequest request : requests) {
            dispatcher.submit(request);
        }

        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);

        System.out.println("Received: " + dispatcher.received());
        System.out.println("Submitted: " + dispatcher.submitted());
        System.out.println("Failed: " + dispatcher.failed());
        for (String line : dispatcher.firstWorkers()) {
            System.out.println(line);
        }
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
}
