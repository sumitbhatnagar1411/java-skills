package com.skills.oop;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.*;

/**
 * BankingDomain — demonstrates all 5 SOLID principles and 4 OOP pillars
 * through a realistic banking domain model.
 *
 * This is NOT a toy example. It shows how SOLID applies when the domain
 * has real constraints: immutability for audit trails, strategy for
 * interchangeable fee calculators, DI for testability.
 *
 * Each class is annotated with which principle(s) it demonstrates.
 *
 * @author  [Your Name]
 */
public final class BankingDomain {

    // ═══════════════════════════════════════════════════════════════════════
    // ENCAPSULATION — Money value object
    // Hides internal representation; all operations return new instances (immutable)
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Immutable Money value object.
     * - private final fields (no setters)
     * - validation in constructor
     * - arithmetic returns new instances — no mutation
     * - equals/hashCode consistent with value semantics
     */
    public static final class Money {
        private final long   amountCents; // store as long to avoid float precision issues
        private final String currency;

        public Money(long amountCents, String currency) {
            if (amountCents < 0) throw new IllegalArgumentException("Amount cannot be negative");
            Objects.requireNonNull(currency, "Currency required");
            this.amountCents = amountCents;
            this.currency    = currency.toUpperCase();
        }

        public static Money of(double amount, String currency) {
            return new Money(Math.round(amount * 100), currency);
        }

        public Money add(Money other) {
            assertSameCurrency(other);
            return new Money(this.amountCents + other.amountCents, currency);
        }

        public Money subtract(Money other) {
            assertSameCurrency(other);
            if (other.amountCents > this.amountCents)
                throw new IllegalStateException("Insufficient funds");
            return new Money(this.amountCents - other.amountCents, currency);
        }

        public boolean isGreaterThan(Money other) {
            assertSameCurrency(other);
            return this.amountCents > other.amountCents;
        }

        private void assertSameCurrency(Money other) {
            if (!this.currency.equals(other.currency))
                throw new IllegalArgumentException(
                        "Currency mismatch: " + currency + " vs " + other.currency);
        }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Money)) return false;
            Money m = (Money) o;
            return amountCents == m.amountCents && currency.equals(m.currency);
        }
        @Override public int hashCode() { return Objects.hash(amountCents, currency); }
        @Override public String toString() {
            return String.format("%s %.2f", currency, amountCents / 100.0);
        }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // INTERFACE SEGREGATION (I) + ABSTRACTION
    // Small, focused interfaces — not one fat "BankAccount" interface
    // ═══════════════════════════════════════════════════════════════════════

    /** Accounts that support deposits */
    public interface Depositable {
        void deposit(Money amount);
        Money getBalance();
    }

    /** Accounts that support withdrawals */
    public interface Withdrawable {
        void withdraw(Money amount);
    }

    /** Accounts that generate statements */
    public interface Auditable {
        List<Transaction> getTransactionHistory();
    }

    /** Transaction record — immutable audit entry */
    public static final class Transaction {
        public enum Type { DEPOSIT, WITHDRAWAL, FEE }

        private final Type          type;
        private final Money         amount;
        private final LocalDateTime timestamp;
        private final String        reference;

        public Transaction(Type type, Money amount, String reference) {
            this.type      = type;
            this.amount    = amount;
            this.timestamp = LocalDateTime.now();
            this.reference = reference;
        }

        @Override public String toString() {
            return String.format("[%s] %s %s ref:%s", timestamp, type, amount, reference);
        }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // OPEN/CLOSED (O) — FeeCalculator
    // Add new fee types by creating new classes, not modifying existing ones
    // ═══════════════════════════════════════════════════════════════════════

    @FunctionalInterface
    public interface FeeCalculator {
        Money calculate(Money transactionAmount);

        /** Compose two fee calculators — applies both and sums fees */
        default FeeCalculator andThen(FeeCalculator other) {
            return amount -> this.calculate(amount).add(other.calculate(amount));
        }
    }

    public static final class PercentageFee implements FeeCalculator {
        private final double percent; // e.g. 0.01 for 1%
        public PercentageFee(double percent) { this.percent = percent; }
        @Override public Money calculate(Money amount) {
            return new Money((long)(amount.amountCents * percent), amount.currency);
        }
    }

    public static final class FlatFee implements FeeCalculator {
        private final Money fee;
        public FlatFee(Money fee) { this.fee = fee; }
        @Override public Money calculate(Money amount) { return fee; }
    }

    // Add new fee type: just create a new class — nothing else changes


    // ═══════════════════════════════════════════════════════════════════════
    // SINGLE RESPONSIBILITY (S) + DEPENDENCY INVERSION (D)
    // BankAccount: manages state only
    // AccountService: coordinates operations, depends on abstractions
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * SRP: BankAccount manages its OWN state only.
     * It does NOT: calculate fees, send notifications, audit to DB.
     */
    public static class BankAccount implements Depositable, Withdrawable, Auditable {
        private final String    accountId;
        private Money           balance;
        private final List<Transaction> history = new ArrayList<>();

        public BankAccount(String accountId, Money initialBalance) {
            this.accountId = accountId;
            this.balance   = initialBalance;
        }

        @Override public void deposit(Money amount) {
            Objects.requireNonNull(amount, "Amount required");
            balance = balance.add(amount);
            history.add(new Transaction(Transaction.Type.DEPOSIT, amount, UUID.randomUUID().toString()));
        }

        @Override public void withdraw(Money amount) {
            Objects.requireNonNull(amount, "Amount required");
            balance = balance.subtract(amount);
            history.add(new Transaction(Transaction.Type.WITHDRAWAL, amount, UUID.randomUUID().toString()));
        }

        public void applyFee(Money fee) {
            balance = balance.subtract(fee);
            history.add(new Transaction(Transaction.Type.FEE, fee, "FEE"));
        }

        @Override public Money           getBalance()           { return balance; }
        @Override public List<Transaction> getTransactionHistory() {
            return Collections.unmodifiableList(history);
        }
        public String getAccountId() { return accountId; }
    }

    /**
     * DIP: AccountService depends on interfaces, not concrete classes.
     * Swap FeeCalculator, notifier, or auditor without changing this class.
     * Fully testable: inject mocks in tests.
     */
    public static class AccountService {
        private final FeeCalculator        feeCalculator;  // abstraction
        private final Consumer<String>     notifier;       // abstraction
        private final Consumer<Transaction> auditor;       // abstraction

        /** Constructor injection — all dependencies are explicit and swappable */
        public AccountService(
                FeeCalculator    feeCalculator,
                Consumer<String> notifier,
                Consumer<Transaction> auditor) {
            this.feeCalculator = feeCalculator;
            this.notifier      = notifier;
            this.auditor       = auditor;
        }

        public void processWithdrawal(BankAccount account, Money amount) {
            Money fee = feeCalculator.calculate(amount);

            account.withdraw(amount);
            account.applyFee(fee);

            String msg = String.format("Withdrawal of %s (fee: %s) from account %s",
                    amount, fee, account.getAccountId());
            notifier.accept(msg);

            account.getTransactionHistory()
                   .stream()
                   .reduce((first, second) -> second)  // last transaction
                   .ifPresent(auditor);
        }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // INHERITANCE + POLYMORPHISM (LSP respected)
    // SavingsAccount IS-A BankAccount — honours all parent contracts
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * LSP: SavingsAccount extends BankAccount without breaking any contracts.
     * It adds a constraint (min balance) but never violates parent's postconditions.
     */
    public static class SavingsAccount extends BankAccount {
        private final Money minimumBalance;

        public SavingsAccount(String id, Money initial, Money minimumBalance) {
            super(id, initial);
            this.minimumBalance = minimumBalance;
        }

        @Override
        public void withdraw(Money amount) {
            Money afterWithdrawal = getBalance().subtract(amount);
            if (afterWithdrawal.isGreaterThan(minimumBalance) ||
                afterWithdrawal.equals(minimumBalance)) {
                super.withdraw(amount);
            } else {
                throw new IllegalStateException(
                        "Withdrawal would breach minimum balance of " + minimumBalance);
            }
        }
        // No other contract is broken — deposits, history, getBalance all work identically
    }


    // ═══════════════════════════════════════════════════════════════════════
    // DEMO — wires everything together
    // ═══════════════════════════════════════════════════════════════════════

    public static void main(String[] args) {
        // Compose fee: 1% + flat $2
        FeeCalculator fee = new PercentageFee(0.01)
                .andThen(new FlatFee(Money.of(2.00, "USD")));

        // Service with lambda injections — swap in mocks for testing
        AccountService service = new AccountService(
                fee,
                System.out::println,                      // notifier
                tx -> System.out.println("AUDIT: " + tx)  // auditor
        );

        BankAccount account = new SavingsAccount(
                "ACC-001",
                Money.of(1000.00, "USD"),
                Money.of(100.00, "USD")
        );

        service.processWithdrawal(account, Money.of(200.00, "USD"));
        System.out.println("Balance after withdrawal: " + account.getBalance());
        System.out.println("\nTransaction history:");
        account.getTransactionHistory().forEach(System.out::println);
    }
}
