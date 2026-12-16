package service;

public class SimpleCashDispenser implements CashDispenser{

    private long availableCash;

    public SimpleCashDispenser(long availableCash){
        if(availableCash<0){
            throw new IllegalArgumentException("Invalid initial cash");
        }
        this.availableCash=availableCash;
    }
    @Override
    public boolean canDispense(long amount){
        return amount>0 && amount<=availableCash;
    }

    @Override
    public void dispense(long amount){
        if(!canDispense(amount)){
            throw new IllegalStateException("Cannot dispense requested amount");
        }

        availableCash-=amount;
    }

    @Override
    public long getAvailableCash(){
        return availableCash;
    }
}
