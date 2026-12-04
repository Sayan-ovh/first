package org.example;

import org.example.adapters.InMemoryAccountRepository;
import org.example.application.AccountService;
import org.example.application.BankReportService;
import org.example.application.TransferApplicationService;
import org.example.application.TransferService;
import org.example.domain.AccountNumber;
import org.example.domain.BlockedAccountRegistry;
import org.example.domain.DebitAccount;
import org.example.domain.NoCommission;
import org.example.domain.TransactionJournal;
import org.example.ports.AccountRepository;

import java.util.ArrayList;
import java.util.List;

public class SimulatedBank {
    private final List<AccountNumber> accountNumbers = new ArrayList<>();
    private final TransferApplicationService transfers;
    private final BankReportService reports;
    private final double initialTotal;

    public SimulatedBank() {
        AccountRepository repository = new InMemoryAccountRepository();
        AccountService accountService = new AccountService(repository);

        // пять счетов по 100 000: 1111111111, 2222222222 и так далее
        for (int i = 1; i <= 5; i++) {
            AccountNumber number = new AccountNumber(String.valueOf(i).repeat(10));
            accountNumbers.add(number);
            accountService.open(new DebitAccount(number, "Client " + i, 100_000));
        }

        BlockedAccountRegistry blockedAccounts = new BlockedAccountRegistry();
        TransferService transferService = new TransferService(
                new NoCommission(),
                message -> { },
                blockedAccounts,
                new TransactionJournal()
        );
        transfers = new TransferApplicationService(repository, transferService);
        reports = new BankReportService(repository, blockedAccounts);
        initialTotal = reports.totalBalance();
    }

    public List<AccountNumber> accountNumbers() {
        return accountNumbers;
    }

    public TransferApplicationService transfers() {
        return transfers;
    }

    public BankReportService reports() {
        return reports;
    }

    public double initialTotal() {
        return initialTotal;
    }
}
