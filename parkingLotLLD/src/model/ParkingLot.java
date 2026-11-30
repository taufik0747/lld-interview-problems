package model;

import strategy.PricingStrategy;

import java.util.*;

public class ParkingLot {

    private final List<ParkingFloor> parkingFloors;

    private final Map<String, ParkingTicket> activeTickets;

    private final PricingStrategy pricingStrategy;

    public ParkingLot(List<ParkingFloor> parkingFloors, PricingStrategy pricingStrategy) {
        this.parkingFloors = new ArrayList<>(parkingFloors);
        this.pricingStrategy = Objects.requireNonNull(pricingStrategy,"Pricing strategy cannot be null");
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

    public Payment checkout(String ticketId) {

        ParkingTicket ticket = activeTickets.get(ticketId);

        if (ticket == null) {
            throw new IllegalArgumentException("Invalid ticket");
        }

        int amount = pricingStrategy.calculateFee(ticket);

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
