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

        BankService bankService =
                new BankService();

        CashDispenser cashDispenser =
                new SimpleCashDispenser(100000);

        ATMService service =
                new ATMService(bankService, cashDispenser);

        ATM atm = new ATM("ATM101", service);

        System.out.println(atm.getStateName());

        atm.insertCard(card);

        System.out.println(atm.getStateName());

        if (atm.authenticate("1234")) {

            System.out.println(atm.getStateName());

            System.out.println(
                    "Balance: " + atm.checkBalance());

            atm.withdraw(5000);

            System.out.println(
                    "Updated balance: " + atm.checkBalance());
        }

        atm.ejectCard();

        System.out.println(atm.getStateName());
    }
}