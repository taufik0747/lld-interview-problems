package models;

import enums.ATMState;

public class ATM {
    private final String atmId;
    private Card currentCard;
    private ATMState state;

    public ATM(String atmId) {
        this.atmId = atmId;
        this.state = ATMState.IDLE;
    }

    public String getAtmId() {
        return atmId;
    }

    public ATMState getState() {
        return state;
    }

    public Card getCurrentCard() {
        return currentCard;
    }

    public void insertCard(Card card) {

        if (state != ATMState.IDLE) {
            throw new IllegalStateException(
                    "ATM is already occupied");
        }

        if (card == null) {
            throw new IllegalArgumentException(
                    "Invalid card");
        }

        this.currentCard = card;
        this.state = ATMState.CARD_INSERTED;
    }

    public void markAuthenticated() {

        if (state != ATMState.CARD_INSERTED) {
            throw new IllegalStateException(
                    "No card available for authentication");
        }

        this.state = ATMState.AUTHENTICATED;
    }

    public void ejectCard() {

        if (state == ATMState.IDLE) {
            throw new IllegalStateException(
                    "No card inserted");
        }

        this.currentCard = null;
        this.state = ATMState.IDLE;
    }

}
