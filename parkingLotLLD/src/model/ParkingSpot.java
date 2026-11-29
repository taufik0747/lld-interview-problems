package model;

import enums.VehicleSize;

public class ParkingSpot {
    private final String spotId;
    private final VehicleSize spotSize;
    private Vehicle parkedVehicle;

    public ParkingSpot(String spotId, VehicleSize spotSize) {
        this.spotId = spotId;
        this.spotSize=spotSize;
    }

    public String getSpotId(){
        return spotId;
    }

    public VehicleSize getSpotSize(){
        return spotSize;
    }

    public Vehicle getParkedVehicle() {
        return parkedVehicle;
    }

    public boolean isAvailable() {
        return parkedVehicle == null;
    }

    public boolean canFitVehicle(Vehicle vehicle) {
        return vehicle != null
                && this.spotSize == vehicle.getVehicleSize();
    }

    public void parkVehicle(Vehicle vehicle) {

        if (!isAvailable()) {
            throw new IllegalStateException(
                    "Parking spot is already occupied"
            );
        }

        if (!canFitVehicle(vehicle)) {
            throw new IllegalArgumentException(
                    "Vehicle is not compatible with parking spot"
            );
        }

        this.parkedVehicle = vehicle;
    }

    public void removeVehicle() {

        if (isAvailable()) {
            throw new IllegalStateException(
                    "Parking spot is already empty"
            );
        }

        this.parkedVehicle = null;
    }

}
