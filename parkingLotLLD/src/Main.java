import enums.VehicleSize;
import model.*;
import strategy.PricingStrategy;
import strategy.HourlyPricingStrategy;
import strategy.FlatRatePricingStrategy;

import java.util.List;

public class Main {

    public static void main(String[] args) {

        System.out.println("===== HOURLY PRICING STRATEGY =====");

        testParkingLot(new HourlyPricingStrategy());

        System.out.println("\n===== FLAT RATE PRICING STRATEGY =====");

        testParkingLot(new FlatRatePricingStrategy());
    }

    private static void testParkingLot(PricingStrategy pricingStrategy) {

        // 1. Create parking spots for Floor 1
        ParkingSpot spot1 = new ParkingSpot("S1", VehicleSize.SMALL);
        ParkingSpot spot2 = new ParkingSpot("S2", VehicleSize.MEDIUM);
        ParkingSpot spot3 = new ParkingSpot("S3", VehicleSize.LARGE);

        // 2. Create parking spots for Floor 2
        ParkingSpot spot4 = new ParkingSpot("S4", VehicleSize.SMALL);
        ParkingSpot spot5 = new ParkingSpot("S5", VehicleSize.MEDIUM);
        ParkingSpot spot6 = new ParkingSpot("S6", VehicleSize.LARGE);

        // 3. Create parking floors
        ParkingFloor floor1 = new ParkingFloor(
                "F1", List.of(spot1, spot2, spot3));

        ParkingFloor floor2 = new ParkingFloor(
                "F2", List.of(spot4, spot5, spot6));

        // 4. Inject pricing strategy into ParkingLot
        ParkingLot parkingLot = new ParkingLot(
                List.of(floor1, floor2),
                pricingStrategy
        );

        // 5. Create vehicles
        Vehicle bike = new Bike("BIKE-101");
        Vehicle car1 = new Car("CAR-101");
        Vehicle car2 = new Car("CAR-102");
        Vehicle car3 = new Car("CAR-103");
        Vehicle truck = new Truck("TRUCK-101");

        // 6. Park vehicles
        System.out.println("\n===== VEHICLE ENTRY =====");

        ParkingTicket bikeTicket = parkingLot.parkVehicle(bike);
        printTicket(bikeTicket);

        ParkingTicket carTicket1 = parkingLot.parkVehicle(car1);
        printTicket(carTicket1);

        ParkingTicket truckTicket = parkingLot.parkVehicle(truck);
        printTicket(truckTicket);

        ParkingTicket carTicket2 = parkingLot.parkVehicle(car2);
        printTicket(carTicket2);

        // 7. Test when no compatible spot is available
        System.out.println("\n===== PARKING FULL TEST =====");

        try {
            parkingLot.parkVehicle(car3);
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }

        // 8. Checkout first car
        System.out.println("\n===== VEHICLE CHECKOUT =====");

        Payment payment = parkingLot.checkout(
                carTicket1.getTicketId());

        printPayment(payment);

        // 9. Verify ticket status and parking spot availability
        System.out.println("Ticket status: "
                + carTicket1.getTicketStatus());

        System.out.println("Exit time: "
                + carTicket1.getExitTime());

        System.out.println("Spot S2 available: "
                + spot2.isAvailable());

        // 10. Park another car in the released spot
        System.out.println("\n===== REUSE RELEASED SPOT =====");

        ParkingTicket carTicket3 = parkingLot.parkVehicle(car3);
        printTicket(carTicket3);

        // 11. Test duplicate checkout
        System.out.println("\n===== DUPLICATE CHECKOUT TEST =====");

        try {
            parkingLot.checkout(carTicket1.getTicketId());
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }

        // 12. Test invalid ticket
        System.out.println("\n===== INVALID TICKET TEST =====");

        try {
            parkingLot.checkout("INVALID-TICKET");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static void printTicket(ParkingTicket ticket) {

        System.out.println("----------------------------");
        System.out.println("Ticket ID: " + ticket.getTicketId());

        System.out.println("Vehicle: "
                + ticket.getVehicle().getVehicleNumber());

        System.out.println("Floor: " + ticket.getFloorId());

        System.out.println("Parking Spot: "
                + ticket.getParkingSpot().getSpotId());

        System.out.println("Spot Size: "
                + ticket.getParkingSpot().getSpotSize());

        System.out.println("Entry Time: " + ticket.getEntryTime());

        System.out.println("Ticket Status: "
                + ticket.getTicketStatus());
    }

    private static void printPayment(Payment payment) {

        System.out.println("----------------------------");
        System.out.println("Payment ID: " + payment.getPaymentId());

        System.out.println("Ticket ID: "
                + payment.getTicketId());

        System.out.println("Amount: Rs. " + payment.getAmount());

        System.out.println("Payment Status: "
                + payment.getPaymentStatus());
    }
}