package state;

import models.ATM;

public final class CardInsertedState implements ATMState {

    @Override
    public boolean authenticate(ATM atm, String pin) {

        boolean authenticated = atm.getService()
                                   .authenticate(atm.getCurrentCard(), pin);

        if (authenticated) {
            atm.markAuthenticated();
        }

        return authenticated;
    }

    @Override
    public void ejectCard(ATM atm) {

        atm.endSession();
    }
}
