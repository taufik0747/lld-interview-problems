package state;

import models.ATM;
import models.Card;

public final class IdleState implements ATMState {

    @Override
    public void insertCard(ATM atm, Card card) {

        atm.beginSession(card);
    }
}