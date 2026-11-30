package strategy;

import enums.VehicleSize;
import model.ParkingTicket;

public class FlatRatePricingStrategy implements PricingStrategy {

    @Override
    public int calculateFee(ParkingTicket ticket) {

        VehicleSize spotSize = ticket.getParkingSpot()
                                     .getSpotSize();

        return switch (spotSize) {
            case SMALL -> 50;
            case MEDIUM -> 100;
            case LARGE -> 200;
        };
    }
}