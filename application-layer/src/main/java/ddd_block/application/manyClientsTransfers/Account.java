package ddd_block.application.manyClientsTransfers;

import javax.swing.text.html.Option;
import java.util.Optional;

public class Account {
    Long id;
    double amount;



    public void transfer(Account from, Account to, double amount) {
        Optional.ofNullable(from)
                .orElseThrow(() -> new IllegalArgumentException())
                .deposit(amount);

        Optional.ofNullable(to)
                .orElseThrow(() -> new RuntimeException())
                .credit(amount);
        System.out.println(" Read by: " + Thread.currentThread().getName() + " , current values from : " +from.amount + ";" + from.id + " to: " + to.amount + ";" + to.id );
    }

    private void deposit(double value) {
        amount -= value;
    }

    private void credit(double value) {
        amount += value;
    }
}

class Main1 {

    public static void main(String[] args) {
        Account dad = new Account();
        dad.id=1L;
        dad.amount=100;

        Account mom = new Account();
        mom.id=2L;
        mom.amount=100;

        Thread momT = new Thread(() -> mom.transfer(dad,mom,10));
        Thread dadT = new Thread(() -> dad.transfer(dad,mom,10));


        momT.start();
        dadT.start();

        try {
            momT.join();
            dadT.join();
        } catch (Exception e) {
            throw new RuntimeException();
        }

    }
}
