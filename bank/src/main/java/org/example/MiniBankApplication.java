package org.example;

import org.example.adapters.InMemoryAccountRepository;
import org.example.application.AccountService;
import org.example.application.BankReportService;
import org.example.application.TransferApplicationService;
import org.example.application.TransferService;
import org.example.application.TransferStatistics;
import org.example.domain.AccountNumber;
import org.example.domain.BlockedAccountRegistry;
import org.example.domain.DebitAccount;
import org.example.domain.NoCommission;
import org.example.domain.TransactionJournal;
import org.example.ports.AccountRepository;

public class MiniBankApplication {
    private static final int CLIENTS = 5;

    public static void main(String[] args) throws InterruptedException {

        // 1. создаем пять счетов
        AccountNumber numberA = new AccountNumber("1111111111");
        AccountNumber numberB = new AccountNumber("2222222222");
        AccountNumber numberC = new AccountNumber("3333333333");
        AccountNumber numberD = new AccountNumber("4444444444");
        AccountNumber numberE = new AccountNumber("5555555555");

        DebitAccount accountA = new DebitAccount(numberA, "Ivan", 100_000);
        DebitAccount accountB = new DebitAccount(numberB, "Anna", 100_000);
        DebitAccount accountC = new DebitAccount(numberC, "Petr", 100_000);
        DebitAccount accountD = new DebitAccount(numberD, "Maria", 100_000);
        DebitAccount accountE = new DebitAccount(numberE, "Alex", 100_000);

        AccountRepository repository = new InMemoryAccountRepository();
        AccountService accountService = new AccountService(repository);
        accountService.open(accountA);
        accountService.open(accountB);
        accountService.open(accountC);
        accountService.open(accountD);
        accountService.open(accountE);

        // 2. собираем сервисы
        BlockedAccountRegistry blockedAccounts = new BlockedAccountRegistry();
        TransferService transferService = new TransferService(
                new NoCommission(),
                message -> { },
                blockedAccounts,
                new TransactionJournal()
        );
        TransferApplicationService transfers =
                new TransferApplicationService(repository, transferService);
        TransferStatistics statistics = new TransferStatistics();
        BankReportService reports =
                new BankReportService(repository, blockedAccounts);

        double initialTotal = reports.totalBalance();

        // 3. создаем фоновый монитор банка
        BankMonitor bankMonitor =
                new BankMonitor(reports, initialTotal);
        Thread bankMonitorThread =
                new Thread(bankMonitor, "bank-monitor");

        StatisticsMonitor statisticsMonitor =
                new StatisticsMonitor(statistics);
        Thread statisticsThread =
                new Thread(statisticsMonitor, "statistics-monitor");

        // 4. создаем клиентов
        Thread client1 = new Thread(
                new ClientWorker(transfers, statistics, numberA, numberB, 100),
                "client-1"
        );
        Thread client2 = new Thread(
                new ClientWorker(transfers, statistics, numberB, numberC, 100),
                "client-2"
        );
        Thread client3 = new Thread(
                new ClientWorker(transfers, statistics, numberC, numberA, 100),
                "client-3"
        );
        Thread client4 = new Thread(
                new ClientWorker(transfers, statistics, numberD, numberE, 100),
                "client-4"
        );
        Thread client5 = new Thread(
                new ClientWorker(transfers, statistics, numberE, numberD, 100),
                "client-5"
        );

        // 5. запускаем фоновые процессы
        bankMonitorThread.start();
        statisticsThread.start();

        // 6. запускаем клиентов
        client1.start();
        client2.start();
        client3.start();
        client4.start();
        client5.start();

        // 7. ждем завершения всех клиентов
        client1.join();
        client2.join();
        client3.join();
        client4.join();
        client5.join();

        // 8. останавливаем фоновые процессы
        bankMonitor.stop();
        statisticsMonitor.stop();
        bankMonitorThread.interrupt();
        statisticsThread.interrupt();

        // 9. ждем, пока фоновые потоки завершатся
        bankMonitorThread.join();
        statisticsThread.join();

        // 10. итоговые балансы
        System.out.println();
        System.out.println(accountA);
        System.out.println(accountB);
        System.out.println(accountC);
        System.out.println(accountD);
        System.out.println(accountE);
        System.out.println("Success: " + statistics.successfulTransfers());
        System.out.println("Failed: " + statistics.failedTransfers());

        double finalTotal = reports.totalBalance();

        int totalAttempts = CLIENTS * ClientWorker.OPERATIONS;
        if (statistics.successfulTransfers() + statistics.failedTransfers() != totalAttempts) {
            System.out.println("Statistics: BROKEN");
        }

        System.out.println();
        System.out.println("=== FINAL REPORT ===");
        System.out.println("Initial total: " + initialTotal);
        System.out.println("Final total: " + finalTotal);
        System.out.println("Successful transfers: " + statistics.successfulTransfers());
        System.out.println("Failed transfers: " + statistics.failedTransfers());
        if (Double.compare(initialTotal, finalTotal) == 0) {
            System.out.println("Bank invariant: OK");
        } else {
            System.out.println("Bank invariant: BROKEN");
        }
        System.out.println("All workers stopped.");
    }
}
