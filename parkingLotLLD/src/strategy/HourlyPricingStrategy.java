package strategy;

import enums.VehicleSize;
import model.ParkingTicket;

import java.time.Duration;
import java.time.LocalDateTime;

public class HourlyPricingStrategy implements PricingStrategy{
    @Override
    public int calculateFee(ParkingTicket ticket){
        LocalDateTime entryTime=ticket.getEntryTime();
        LocalDateTime currentTime=LocalDateTime.now();
        Duration duration = Duration.between(entryTime,currentTime);
        long hours = duration.toHours();
        if(duration.compareTo(Duration.ofHours(hours))>0) hours++;
        VehicleSize spotSize= ticket.getParkingSpot()
                                    .getSpotSize();
        int hourlyRate = switch (spotSize){
            case SMALL -> 20;
            case MEDIUM -> 40;
            case LARGE -> 80;
        };
        return Math.toIntExact(hours * hourlyRate);
    }
}
