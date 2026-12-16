package service;

public interface CashDispenser {

    boolean canDispense(long amount);

    void dispense(long amount);

    long getAvailableCash();
}
