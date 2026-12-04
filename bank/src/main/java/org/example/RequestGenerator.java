package org.example;

import org.example.domain.AccountNumber;
import org.example.domain.TransferRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class RequestGenerator {
    private static final long SEED = 42;
    private static final AccountNumber UNKNOWN_ACCOUNT = new AccountNumber("9999999999");

    private final List<AccountNumber> accounts;

    public RequestGenerator(List<AccountNumber> accounts) {
        this.accounts = accounts;
    }

    // одна и та же серия заявок при каждом запуске, потому что seed всегда одинаковый
    public List<TransferRequest> generate(int count) {
        Random random = new Random(SEED);
        List<TransferRequest> requests = new ArrayList<>();
        for (int id = 1; id <= count; id++) {
            if (id % 10 == 0) {
                requests.add(invalidRequest(id, random));
            } else if (id % 10 == 1 && !requests.isEmpty()) {
                // повторяющаяся заявка: те же счета и сумма, но другой id
                TransferRequest previous = requests.get(requests.size() - 1);
                requests.add(new TransferRequest(id, previous.from(), previous.to(), previous.amount()));
            } else {
                requests.add(randomRequest(id, random));
            }
        }
        return requests;
    }

    private TransferRequest randomRequest(long id, Random random) {
        AccountNumber from = accounts.get(random.nextInt(accounts.size()));
        AccountNumber to = anotherAccount(from, random);
        double amount = 1 + random.nextInt(10_000);
        return new TransferRequest(id, from, to, amount);
    }

    private TransferRequest invalidRequest(long id, Random random) {
        AccountNumber from = accounts.get(random.nextInt(accounts.size()));
        AccountNumber to = anotherAccount(from, random);
        int kind = (int) (id / 10 % 4);
        if (kind == 0) {
            return new TransferRequest(id, UNKNOWN_ACCOUNT, to, 100);
        } else if (kind == 1) {
            return new TransferRequest(id, from, to, -50);
        } else if (kind == 2) {
            return new TransferRequest(id, from, from, 100);
        }
        return new TransferRequest(id, from, UNKNOWN_ACCOUNT, 100);
    }

    private AccountNumber anotherAccount(AccountNumber from, Random random) {
        AccountNumber to = accounts.get(random.nextInt(accounts.size()));
        while (to.equals(from)) {
            to = accounts.get(random.nextInt(accounts.size()));
        }
        return to;
    }
}
