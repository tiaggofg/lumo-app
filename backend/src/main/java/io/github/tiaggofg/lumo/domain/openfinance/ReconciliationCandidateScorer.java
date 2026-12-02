package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class ReconciliationCandidateScorer {

    public record InboxItemSnapshot(
            TransactionType type,
            BigDecimal amount,
            LocalDate referenceDate,
            String description
    ) {
    }

    public record BudgetTransactionCandidate(
            UUID transactionId,
            UUID monthlyBudgetId,
            TransactionType type,
            String description,
            BigDecimal amount,
            TransactionStatus status,
            LocalDate dueDate,
            UUID categoryId,
            UUID beneficiaryId,
            boolean fromRecurrence
    ) {
    }

    public record RankedCandidate(
            BudgetTransactionCandidate candidate,
            int score
    ) {
    }

    public List<RankedCandidate> rank(InboxItemSnapshot item, List<BudgetTransactionCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        return candidates.stream()
                .map(candidate -> new RankedCandidate(candidate, score(item, candidate)))
                .sorted(Comparator
                        .comparingInt(RankedCandidate::score).reversed()
                        .thenComparing(rc -> dateDistance(item.referenceDate(), rc.candidate().dueDate()))
                        .thenComparing(rc -> rc.candidate().description(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private int score(InboxItemSnapshot item, BudgetTransactionCandidate candidate) {
        int score = 0;
        if (candidate.type() == item.type()) {
            score += 50;
        }
        if (candidate.status() == TransactionStatus.ESTIMATED) {
            score += 30;
        } else if (candidate.status() == TransactionStatus.PENDING) {
            score += 25;
        }
        if (candidate.fromRecurrence()) {
            score += 10;
        }
        BigDecimal amountDiff = candidate.amount().subtract(item.amount()).abs();
        if (amountDiff.signum() == 0) {
            score += 40;
        } else if (item.amount().signum() > 0) {
            BigDecimal ratio = amountDiff.divide(item.amount(), 4, java.math.RoundingMode.HALF_UP);
            if (ratio.compareTo(new BigDecimal("0.05")) <= 0) {
                score += 25;
            } else if (ratio.compareTo(new BigDecimal("0.15")) <= 0) {
                score += 12;
            }
        }
        long days = dateDistance(item.referenceDate(), candidate.dueDate());
        if (days <= 2) {
            score += 15;
        } else if (days <= 5) {
            score += 8;
        } else if (days <= 10) {
            score += 3;
        }
        return score;
    }

    private long dateDistance(LocalDate referenceDate, LocalDate dueDate) {
        if (referenceDate == null || dueDate == null) {
            return 999L;
        }
        return Math.abs(ChronoUnit.DAYS.between(referenceDate, dueDate));
    }
}
