package org.example.application;

import org.example.domain.TransferResult;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public record ResultSummary(
        int success,
        int rejected,
        int errors,
        Map<String, Integer> rejectionReasons,
        Map<String, Integer> errorReasons) {

    public static ResultSummary of(List<TransferResult> results) {
        int success = 0;
        int rejected = 0;
        int errors = 0;
        Map<String, Integer> rejectionReasons = new TreeMap<>();
        Map<String, Integer> errorReasons = new TreeMap<>();

        for (TransferResult result : results) {
            switch (result.status()) {
                case SUCCESS -> success++;
                case REJECTED -> {
                    rejected++;
                    rejectionReasons.merge(result.message(), 1, Integer::sum);
                }
                case ERROR -> {
                    errors++;
                    errorReasons.merge(result.message(), 1, Integer::sum);
                }
            }
        }
        return new ResultSummary(success, rejected, errors, rejectionReasons, errorReasons);
    }
}
