package model;

import enums.TicketStatus;

import java.time.LocalDateTime;

public class ParkingTicket {
    private final String ticketId;
    private TicketStatus ticketStatus;
    private final Vehicle vehicle;
    private final ParkingSpot parkingSpot;
    private final String floorId;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;


    public ParkingTicket(String ticketId, Vehicle vehicle, ParkingSpot parkingSpot, String floorId) {
        this.ticketId = ticketId;
        this.ticketStatus = TicketStatus.ACTIVE;
        this.vehicle = vehicle;
        this.parkingSpot = parkingSpot;
        this.floorId = floorId;
        this.entryTime=LocalDateTime.now();
    }

    public String getTicketId(){
        return ticketId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public TicketStatus getTicketStatus(){
        return ticketStatus;
    }

    public String getFloorId() {
        return floorId;
    }

    public ParkingSpot getParkingSpot() {
        return parkingSpot;
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public boolean isActive() {
        return ticketStatus == TicketStatus.ACTIVE;
    }

    public void closeTicket() {

        if (ticketStatus == TicketStatus.CLOSED) {
            throw new IllegalStateException(
                    "Ticket is already closed");
        }

        this.exitTime = LocalDateTime.now();
        this.ticketStatus = TicketStatus.CLOSED;
    }
}
