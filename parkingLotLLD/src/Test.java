import enums.VehicleSize;
import model.*;
import strategy.PricingStrategy;
import strategy.HourlyPricingStrategy;
import strategy.FlatRatePricingStrategy;

import java.util.List;
import java.util.Scanner;

public class Test {

    public static void main(String[] args) {

        try (Scanner scanner = new Scanner(System.in)) {

            // Initialize parking spots
            ParkingSpot spot1 = new ParkingSpot("S1", VehicleSize.SMALL);
            ParkingSpot spot2 = new ParkingSpot("S2", VehicleSize.MEDIUM);
            ParkingSpot spot3 = new ParkingSpot("S3", VehicleSize.LARGE);

            ParkingSpot spot4 = new ParkingSpot("S4", VehicleSize.SMALL);
            ParkingSpot spot5 = new ParkingSpot("S5", VehicleSize.MEDIUM);
            ParkingSpot spot6 = new ParkingSpot("S6", VehicleSize.LARGE);

            List<ParkingSpot> floor1Spots =
                    List.of(spot1, spot2, spot3);

            List<ParkingSpot> floor2Spots =
                    List.of(spot4, spot5, spot6);

            // Initialize parking floors
            ParkingFloor floor1 = new ParkingFloor(
                    "F1", floor1Spots);

            ParkingFloor floor2 = new ParkingFloor(
                    "F2", floor2Spots);

            // Select pricing strategy
            PricingStrategy pricingStrategy =
                    selectPricingStrategy(scanner);

            // Initialize parking lot
            ParkingLot parkingLot = new ParkingLot(
                    List.of(floor1, floor2),
                    pricingStrategy
            );

            // Run the application
            while (true) {

                printMenu();

                String choice = scanner.nextLine().trim();

                try {

                    switch (choice) {

                        case "1" -> parkVehicle(scanner, parkingLot);

                        case "2" -> checkoutVehicle(scanner, parkingLot);

                        case "3" -> {
                            displayAvailability("F1", floor1Spots);
                            displayAvailability("F2", floor2Spots);
                        }

                        case "4" -> {
                            System.out.println("Exiting Parking Lot System");
                            return;
                        }

                        default -> System.out.println(
                                "Invalid choice. Please try again.");
                    }

                } catch (IllegalArgumentException |
                         IllegalStateException e) {

                    System.out.println("Error: " + e.getMessage());
                }
            }
        }
    }

    private static PricingStrategy selectPricingStrategy(
            Scanner scanner) {

        while (true) {

            System.out.println("\n===== SELECT PRICING STRATEGY =====");
            System.out.println("1. Hourly Pricing");
            System.out.println("2. Flat Rate Pricing");
            System.out.print("Enter choice: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {

                case "1":
                    return new HourlyPricingStrategy();

                case "2":
                    return new FlatRatePricingStrategy();

                default:
                    System.out.println("Invalid pricing strategy.");
            }
        }
    }

    private static void printMenu() {

        System.out.println("\n========== PARKING MENU ==========");
        System.out.println("1. Park Vehicle");
        System.out.println("2. Checkout Vehicle");
        System.out.println("3. Display Parking Availability");
        System.out.println("4. Exit Application");

        System.out.print("Enter choice: ");
    }

    private static void parkVehicle(
            Scanner scanner,
            ParkingLot parkingLot) {

        System.out.println("\n===== SELECT VEHICLE =====");
        System.out.println("1. Bike");
        System.out.println("2. Car");
        System.out.println("3. Truck");

        System.out.print("Enter vehicle type: ");
        String vehicleType = scanner.nextLine().trim();

        System.out.print("Enter vehicle number: ");
        String vehicleNumber = scanner.nextLine().trim();

        if (vehicleNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Vehicle number cannot be empty");
        }

        Vehicle vehicle = switch (vehicleType) {

            case "1" -> new Bike(vehicleNumber);

            case "2" -> new Car(vehicleNumber);

            case "3" -> new Truck(vehicleNumber);

            default -> throw new IllegalArgumentException(
                    "Invalid vehicle type");
        };

        ParkingTicket ticket = parkingLot.parkVehicle(vehicle);

        System.out.println("\nVehicle parked successfully!");

        printTicket(ticket);
    }

    private static void checkoutVehicle(
            Scanner scanner,
            ParkingLot parkingLot) {

        System.out.print("Enter ticket ID: ");

        String ticketId = scanner.nextLine().trim();

        Payment payment = parkingLot.checkout(ticketId);

        printPayment(payment);

        if (payment.isSuccessful()) {
            System.out.println("Checkout completed successfully!");
        } else {
            System.out.println("Payment failed. Please try again.");
        }
    }

    private static void displayAvailability(
            String floorId,
            List<ParkingSpot> parkingSpots) {

        System.out.println("\n===== FLOOR " + floorId + " =====");

        for (ParkingSpot spot : parkingSpots) {

            System.out.println(
                    "Spot ID: " + spot.getSpotId()
                            + " | Size: " + spot.getSpotSize()
                            + " | Status: "
                            + (spot.isAvailable()
                            ? "AVAILABLE"
                            : "OCCUPIED")
            );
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
        System.out.println("----------------------------");
    }

    private static void printPayment(Payment payment) {

        System.out.println("----------------------------");
        System.out.println("Payment ID: " + payment.getPaymentId());
        System.out.println("Ticket ID: " + payment.getTicketId());
        System.out.println("Amount: Rs. " + payment.getAmount());
        System.out.println("Payment Status: "
                + payment.getPaymentStatus());
        System.out.println("----------------------------");
    }
}