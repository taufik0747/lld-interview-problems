package models;

public class BankAccount {
    private final String accountNumber;
    private long balance;

    public BankAccount(String accountNumber, long balance){
        if(balance<0){
            throw new IllegalArgumentException("Initial balance cannot be negative");
        }

        this.accountNumber=accountNumber;
        this.balance=balance;
    }

    public String getAccountNumber(){
        return accountNumber;
    }

    public long getBalance(){
        return balance;
    }

    public void debit(long amount){
        if(amount<=0){
            throw new IllegalArgumentException("Invalid withdrawal amount");
        }

        if(amount>balance){
            throw new IllegalStateException("Insufficient account balance");
        }
        balance -= amount;
    }
}
