package service;

import models.Card;

public interface IBankService {

    boolean authenticate(Card card, String pin);

    long getBalance(Card card);

    void debit(Card card, long amount);

    void changePin(Card card, String oldPin, String newPin);
}
