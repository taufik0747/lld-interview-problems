package service;

import models.Card;

public class BankService implements IBankService {

    @Override
    public boolean authenticate(Card card, String pin) {
        return card.validatePin(pin);
    }

    @Override
    public long getBalance(Card card) {
        return card.getAccount().getBalance();
    }

    @Override
    public void debit(Card card, long amount) {
        card.getAccount().debit(amount);
    }

    @Override
    public void changePin(Card card, String oldPin,
                          String newPin) {

        card.changePin(oldPin, newPin);
    }
}
