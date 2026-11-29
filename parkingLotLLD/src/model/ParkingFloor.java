package model;

import java.util.ArrayList;
import java.util.List;

public class ParkingFloor {
    private final String floorId;
    private final List<ParkingSpot> parkingSpots;

   public ParkingFloor(String floorId,List<ParkingSpot> parkingSpots){
        this.floorId=floorId;
        this.parkingSpots=new ArrayList<>(parkingSpots);
    }

    public String getFloorId(){
        return floorId;
    }

    public ParkingSpot findAvailableSpot(Vehicle vehicle){
        for(ParkingSpot spot: parkingSpots){
            if(spot.isAvailable() && spot.canFitVehicle(vehicle)){
                return spot;
            }
        }
        return null;
    }

}
