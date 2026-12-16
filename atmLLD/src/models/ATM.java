package models;

import service.ATMService;
import state.ATMState;
import state.AuthenticatedState;
import state.CardInsertedState;
import state.IdleState;

import java.util.Objects;

public class ATM {

    private final String atmId;
    private final ATMService service;

    private Card currentCard;
    private ATMState state;

    public ATM(String atmId, ATMService service) {

        this.atmId = atmId;
        this.service = Objects.requireNonNull(service);
        this.state = new IdleState();
    }

    // Public operations

    public void insertCard(Card card) {
        state.insertCard(this, card);
    }

    public boolean authenticate(String pin) {
        return state.authenticate(this, pin);
    }

    public void withdraw(long amount) {
        state.withdraw(this, amount);
    }

    public long checkBalance() {
        return state.checkBalance(this);
    }

    public void changePin(String oldPin, String newPin) {
        state.changePin(this, oldPin, newPin);
    }

    public void ejectCard() {
        state.ejectCard(this);
    }

    // Internal state transitions

    public void beginSession(Card card) {

        if (card == null) {
            throw new IllegalArgumentException(
                    "Invalid card");
        }

        this.currentCard = card;
        this.state = new CardInsertedState();
    }

    public void markAuthenticated() {
        this.state = new AuthenticatedState();
    }

    public void endSession() {
        this.currentCard = null;
        this.state = new IdleState();
    }

    // Internal getters

    public Card getCurrentCard() {
        return currentCard;
    }

    public ATMService getService() {
        return service;
    }

    public String getStateName() {
        return state.getClass().getSimpleName();
    }

    public String getAtmId() {
        return atmId;
    }
}
