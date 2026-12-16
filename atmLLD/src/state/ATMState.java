package state;

import models.ATM;
import models.Card;

public interface ATMState {

    default void insertCard(ATM atm, Card card) {
        throw unsupportedOperation();
    }

    default boolean authenticate(ATM atm, String pin) {
        throw unsupportedOperation();
    }

    default void withdraw(ATM atm, long amount) {
        throw unsupportedOperation();
    }

    default long checkBalance(ATM atm) {
        throw unsupportedOperation();
    }

    default void changePin(ATM atm, String oldPin,
                           String newPin) {
        throw unsupportedOperation();
    }

    default void ejectCard(ATM atm) {
        throw unsupportedOperation();
    }

    private IllegalStateException unsupportedOperation() {
        return new IllegalStateException(
                "Operation not allowed in "
                        + getClass().getSimpleName());
    }
}
