package models;

public class Card {
    private final String cardNumber;
    private String pin;
    private final BankAccount account;

    public Card(String cardNumber, String pin, BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException(
                    "Account cannot be null");
        }
        this.cardNumber = cardNumber;
        this.pin=pin;
        this.account = account;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public BankAccount getAccount() {
        return account;
    }

    public boolean validatePin(String enteredPin) {
        return pin.equals(enteredPin);
    }

    public void changePin(String oldPin, String newPin) {

        if (!validatePin(oldPin)) {
            throw new IllegalArgumentException(
                    "Incorrect existing PIN");
        }
        this.pin = newPin;
    }
}
