package models;

public class User {
    private final String userId;
    private final String name;
    private final BankAccount account;

    public User(String userId, String name, BankAccount account) {
        this.userId = userId;
        this.name = name;
        this.account = account;
    }

    public String getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public BankAccount getAccount() {
        return account;
    }
}
