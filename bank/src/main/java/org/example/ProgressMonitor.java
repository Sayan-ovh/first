package org.example;

import org.example.application.BankReportService;
import org.example.application.RequestDispatcher;

public class ProgressMonitor implements Runnable {
    private final RequestDispatcher dispatcher;
    private final BankReportService reports;
    private final double expectedTotal;

    public ProgressMonitor(
            RequestDispatcher dispatcher,
            BankReportService reports,
            double expectedTotal) {
        this.dispatcher = dispatcher;
        this.reports = reports;
        this.expectedTotal = expectedTotal;
    }

    @Override
    public void run() {
        double total = reports.totalBalance();
        String check = Double.compare(total, expectedTotal) == 0 ? "OK" : "ERROR";
        System.out.println("[MONITOR] received=" + dispatcher.received()
                + " completed=" + dispatcher.completed()
                + " pending=" + dispatcher.pending()
                + " total=" + total + " " + check);
    }
}
