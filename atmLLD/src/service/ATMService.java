package service;

import enums.ATMState;
import models.ATM;
import models.Card;

public class ATMService {

    private final ATM atm;
    private final BankService bankService;
    private final CashDispenser cashDispenser;

    public ATMService(
            ATM atm,
            BankService bankService,
            CashDispenser cashDispenser) {

        this.atm = atm;
        this.bankService = bankService;
        this.cashDispenser = cashDispenser;
    }

    public void insertCard(Card card) {
        atm.insertCard(card);
    }

    public boolean authenticate(String pin) {

        if (atm.getState() != ATMState.CARD_INSERTED) {
            throw new IllegalStateException(
                    "Insert a card first");
        }

        boolean authenticated = bankService.authenticate(
                atm.getCurrentCard(), pin);

        if (authenticated) {
            atm.markAuthenticated();
        }

        return authenticated;
    }

    public long checkBalance() {

        validateAuthentication();

        return bankService.getBalance(
                atm.getCurrentCard());
    }

    public void withdraw(long amount) {

        validateAuthentication();

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Invalid amount");
        }

        Card card = atm.getCurrentCard();

        if (bankService.getBalance(card) < amount) {
            throw new IllegalStateException(
                    "Insufficient account balance");
        }

        if (!cashDispenser.canDispense(amount)) {
            throw new IllegalStateException(
                    "Insufficient ATM cash");
        }

        bankService.debit(card, amount);

        cashDispenser.dispense(amount);
    }

    public void changePin(String oldPin, String newPin) {

        validateAuthentication();

        bankService.changePin(
                atm.getCurrentCard(), oldPin, newPin);
    }

    public void ejectCard() {
        atm.ejectCard();
    }

    private void validateAuthentication() {

        if (atm.getState() != ATMState.AUTHENTICATED) {
            throw new IllegalStateException(
                    "Authentication required");
        }
    }
}
