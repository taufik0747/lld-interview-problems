package service;

import models.Card;

import java.util.Objects;

public class ATMService {

    private final BankService bankService;
    private final CashDispenser cashDispenser;

    public ATMService(BankService bankService,
                      CashDispenser cashDispenser) {

        this.bankService = Objects.requireNonNull(bankService);
        this.cashDispenser = Objects.requireNonNull(cashDispenser);
    }

    public boolean authenticate(Card card, String pin) {
        return bankService.authenticate(card, pin);
    }

    public long checkBalance(Card card) {
        return bankService.getBalance(card);
    }

    public void withdraw(Card card, long amount) {

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Invalid withdrawal amount");
        }

        if (bankService.getBalance(card) < amount) {
            throw new IllegalStateException(
                    "Insufficient account balance");
        }

        if (!cashDispenser.canDispense(amount)) {
            throw new IllegalStateException(
                    "Cannot dispense requested amount");
        }

        bankService.debit(card, amount);

        cashDispenser.dispense(amount);
    }

    public void changePin(Card card, String oldPin, String newPin) {

        bankService.changePin(card, oldPin, newPin);
    }
}