import models.ATM;
import models.BankAccount;
import models.Card;
import service.ATMService;
import service.BankService;
import service.CashDispenser;
import service.SimpleCashDispenser;

public class Main {

    public static void main(String[] args) {

        BankAccount account =
                new BankAccount("ACC101", 50000);

        Card card =
                new Card("CARD101", "1234", account);

        ATM atm = new ATM("ATM101");

        BankService bankService =
                new BankService();

        CashDispenser cashDispenser =
                new SimpleCashDispenser(100000);

        ATMService atmService =
                new ATMService(atm, bankService, cashDispenser);

        atmService.insertCard(card);

        if (atmService.authenticate("1234")) {

            atmService.withdraw(5000);

            System.out.println(atmService.checkBalance());
            System.out.println(cashDispenser.getAvailableCash());
        }

        atmService.ejectCard();
    }
}