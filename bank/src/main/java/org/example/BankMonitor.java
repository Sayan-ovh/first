package org.example;

import org.example.application.BankReportService;

public class BankMonitor implements Runnable {
    private static final long PERIOD_MILLIS = 100;

    private final BankReportService reports;
    private final double expectedTotal;
    private volatile boolean running = true;

    public BankMonitor(BankReportService reports, double expectedTotal) {
        this.reports = reports;
        this.expectedTotal = expectedTotal;
    }

    public void stop() {
        running = false;
    }

    @Override
    public void run() {
        while (running) {
            double total = reports.totalBalance();
            if (Double.compare(total, expectedTotal) == 0) {
                System.out.println("[MONITOR] total=" + total + " OK");
            } else {
                System.out.println("[MONITOR] total=" + total + " ERROR");
            }
            try {
                Thread.sleep(PERIOD_MILLIS);
            } catch (InterruptedException e) {
                break;
            }
        }
    }
}
