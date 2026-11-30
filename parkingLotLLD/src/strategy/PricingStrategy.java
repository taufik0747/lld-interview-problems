package strategy;

import model.ParkingTicket;

public interface PricingStrategy {
    int calculateFee(ParkingTicket ticket);
}
