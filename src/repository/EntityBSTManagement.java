package repository;

import java.time.LocalDate;
import java.util.List;

import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Robot;
import domain.Common.Room;
import domain.Robots.CarrierRobot;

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
    /**
     * @param query texto a procurar no nome ou no ID (ignora maiúsculas/minúsculas)
     * @return robôs cujo nome ou ID contém o texto; vazio se o texto for nulo ou em branco
     */
    List<Robot> searchRobotsBySubstring(String query);

    /**
     * Artefactos já recolhidos (timestamp maior que 0), pesquisados na BST do timestamp de recolha.
     *
     * @param type subtipo de artefacto, ou null para todos
     * @param from timestamp mínimo em ms (inclusive), ou null sem limite
     * @param to   timestamp máximo em ms (inclusive), ou null sem limite
     * @return artefactos recolhidos dentro do intervalo
     */
    List<Artifact> searchCollectedArtifacts(Class<? extends Artifact> type, Long from, Long to);

    /**
     * @param minCapacity capacidade de carga mínima em kg (inclusive), ou null sem limite
     * @param maxCapacity capacidade de carga máxima em kg (inclusive), ou null sem limite
     * @return robôs de transporte dentro do intervalo de capacidade
     */
    List<CarrierRobot> searchCarriers(Double minCapacity, Double maxCapacity);
}