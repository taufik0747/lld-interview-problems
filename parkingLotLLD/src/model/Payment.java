package model;

import enums.PaymentStatus;

public class Payment {
    private final String paymentId;
    private final String ticketId;
    private final int amount;
    private PaymentStatus paymentStatus;

    public Payment(String paymentId,String ticketId, int amount){
        if (amount < 0) {
            throw new IllegalArgumentException(
                    "Payment amount cannot be negative");
        }
        this.paymentId=paymentId;
        this.ticketId=ticketId;
        this.amount=amount;
        this.paymentStatus=PaymentStatus.PENDING;
    }

    public String getPaymentId(){
        return paymentId;
    }

    public String getTicketId(){
        return ticketId;
    }

    public int getAmount(){
        return amount;
    }

    public PaymentStatus getPaymentStatus(){
        return paymentStatus;
    }

    public void markSuccess() {

        if (paymentStatus != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "Payment is already finalized");
        }

        this.paymentStatus = PaymentStatus.SUCCESS;
    }

    public void markFailure(){
        if(paymentStatus!=PaymentStatus.PENDING){
            throw new IllegalStateException(
                    "Payment is already finalized");
        }

        this.paymentStatus=PaymentStatus.FAILED;
    }

    public boolean isSuccessful() {
        return paymentStatus == PaymentStatus.SUCCESS;
    }


}
