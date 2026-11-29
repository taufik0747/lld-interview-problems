package model;

import enums.VehicleSize;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ParkingLot {

    private final List<ParkingFloor> parkingFloors;

    private final Map<String, ParkingTicket> activeTickets;

    public ParkingLot(List<ParkingFloor> parkingFloors) {
        this.parkingFloors = new ArrayList<>(parkingFloors);
        this.activeTickets = new HashMap<>();
    }

    public ParkingTicket parkVehicle(Vehicle vehicle) {

        for (ParkingFloor floor : parkingFloors) {

            ParkingSpot spot = floor.findAvailableSpot(vehicle);

            if (spot != null) {

                spot.parkVehicle(vehicle);

                String ticketId = UUID.randomUUID().toString();

                ParkingTicket ticket = new ParkingTicket(
                        ticketId,
                        vehicle,
                        spot,
                        floor.getFloorId()
                );

                activeTickets.put(ticketId, ticket);

                return ticket;
            }
        }

        throw new IllegalStateException(
                "No compatible parking spot available");
    }

    public int calculateParkingFee(ParkingTicket ticket){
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

    public Payment checkout(String ticketId) {

        ParkingTicket ticket = activeTickets.get(ticketId);

        if (ticket == null) {
            throw new IllegalArgumentException("Invalid ticket");
        }

        int amount = calculateParkingFee(ticket);

        String paymentId = UUID.randomUUID().toString();

        Payment payment = new Payment(
                paymentId,
                ticketId,
                amount
        );

        payment.markSuccess();

        if (payment.isSuccessful()) {

            ticket.getParkingSpot().removeVehicle();

            ticket.closeTicket();

            activeTickets.remove(ticketId);
        }


        return payment;
    }
}
