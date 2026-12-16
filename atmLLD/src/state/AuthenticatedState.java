package state;

import models.ATM;

public final class AuthenticatedState implements ATMState {

    @Override
    public void withdraw(ATM atm, long amount) {

        atm.getService().withdraw(
                atm.getCurrentCard(), amount);
    }

    @Override
    public long checkBalance(ATM atm) {

        return atm.getService().checkBalance(
                atm.getCurrentCard());
    }

    @Override
    public void changePin(ATM atm, String oldPin,
                          String newPin) {

        atm.getService().changePin(
                atm.getCurrentCard(), oldPin, newPin);
    }

    @Override
    public void ejectCard(ATM atm) {

        atm.endSession();
    }
}
