package repository;

import java.time.LocalDate;
import java.util.List;

import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Robot;
import domain.Common.Room;

public interface EntityBSTManagement {

    List<Entity> searchRobotsByBatteryRange(double minBattery, double maxBattery);

    List<Entity> searchArtifactsByScientificValue(double minVal, double maxVal);

    List<Entity> searchRoomsByHazardIndex(double minHazard, double maxHazard);

    List<Entity> searchBySubstring(String query);

    List<Robot> searchRobots(Class<? extends Robot> type, Double minBattery, Double maxBattery,
                             LocalDate fromVersion, LocalDate toVersion, String state);
    List<Artifact> searchArtifacts(Class<? extends Artifact> type, Double minWeight, Double maxWeight,
                                   Integer minDanger, Integer maxDanger, Integer minScience, String descSubstring);
    List<Room> searchRooms(String zoneType, Integer minSecurity, Integer maxSecurity,
                           LocalDate fromDetected, LocalDate toDetected, Double minHazard, Double maxHazard, String codeSubstring);

}