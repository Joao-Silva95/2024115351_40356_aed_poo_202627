package test.R3;

import domain.Artifacts.EnergyCrystal;
import domain.Artifacts.RadioactiveMaterial;
import domain.Artifacts.TechRelic;
import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Room;
import domain.Common.Robot;
import domain.Robots.CarrierRobot;
import domain.Robots.ExplorerRobot;
import repository.DatabaseManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static test.Common.TestUtil.*;

/**
 * Testes do R3: pesquisas por intervalo nas Red-Black BST e pesquisa por substring.
 */
public class SearchTest {

    /** Pesquisa de robôs por intervalo de bateria. */
    public static void testBatteryRange() {
        section("R3 - Robôs por intervalo de bateria");
        DatabaseManager db = freshDb("r3_battery.txt");
        populate(db);

        check("80-100 devolve os robôs 10 e 11 (mesma chave 90)", ids(db.searchRobotsByBatteryRange(80, 100)).equals(Set.of(10, 11)));
        check("60-80 devolve o robô 12", ids(db.searchRobotsByBatteryRange(60, 80)).equals(Set.of(12)));
        check("Limites são inclusivos (90-90)", ids(db.searchRobotsByBatteryRange(90, 90)).equals(Set.of(10, 11)));
        check("0-100 devolve os 4 robôs", db.searchRobotsByBatteryRange(0, 100).size() == 4);
        check("Intervalo sem robôs devolve lista vazia", db.searchRobotsByBatteryRange(30, 50).isEmpty());
    }

    /** Pesquisa de artefactos por intervalo de valor científico. */
    public static void testScientificValueRange() {
        section("R3 - Artefactos por valor científico");
        DatabaseManager db = freshDb("r3_science.txt");
        populate(db);

        check("80-100 devolve 30, 32 e 33", ids(db.searchArtifactsByScientificValue(80, 100)).equals(Set.of(30, 32, 33)));
        check("70-70 devolve só o 31", ids(db.searchArtifactsByScientificValue(70, 70)).equals(Set.of(31)));
        check("85-85 devolve os dois cristais", ids(db.searchArtifactsByScientificValue(85, 85)).equals(Set.of(32, 33)));
        check("Intervalo sem artefactos devolve lista vazia", db.searchArtifactsByScientificValue(0, 50).isEmpty());
    }

    /** Pesquisa de salas por intervalo de índice de perigo. */
    public static void testHazardRange() {
        section("R3 - Salas por índice de perigo");
        DatabaseManager db = freshDb("r3_hazard.txt");
        populate(db);

        check("0-2 devolve a sala 20", ids(db.searchRoomsByHazardIndex(0, 2)).equals(Set.of(20)));
        check("5-9 devolve 21 e 22 (limites inclusivos)", ids(db.searchRoomsByHazardIndex(5, 9)).equals(Set.of(21, 22)));
        check("0-10 devolve as 3 salas", db.searchRoomsByHazardIndex(0, 10).size() == 3);
        check("Intervalo sem salas devolve lista vazia", db.searchRoomsByHazardIndex(2, 4).isEmpty());
    }

    /** Pesquisa por substring em robôs, artefactos e salas. */
    public static void testSubstring() {
        section("R3 - Pesquisa por substring");
        DatabaseManager db = freshDb("r3_substring.txt");
        populate(db);

        check("\"explorer\" encontra os robôs 10 e 11", ids(db.searchBySubstring("explorer")).equals(Set.of(10, 11)));
        check("Ignora maiúsculas/minúsculas (\"EXPLORER\")", ids(db.searchBySubstring("EXPLORER")).equals(Set.of(10, 11)));
        check("\"cristal\" encontra 32 e 33 (descrição)", ids(db.searchBySubstring("cristal")).equals(Set.of(32, 33)));
        check("\"R-0\" encontra as 3 salas (código)", ids(db.searchBySubstring("R-0")).equals(Set.of(20, 21, 22)));
        check("\"30\" encontra o artefacto 30 (por ID)", ids(db.searchBySubstring("30")).equals(Set.of(30)));
        check("Sem correspondência devolve lista vazia", db.searchBySubstring("xyz").isEmpty());
        check("Texto nulo devolve lista vazia", db.searchBySubstring(null).isEmpty());
        check("Texto em branco devolve lista vazia", db.searchBySubstring("  ").isEmpty());
    }

    /** As pesquisas acompanham edições e remoções. */
    public static void testSearchAfterEditAndRemove() {
        section("R3 - Pesquisas após editar e remover");
        DatabaseManager db = freshDb("r3_after.txt");
        populate(db);

        db.editEntity(10, Robot.class, r -> r.setBatteryLevel(15));
        check("Robô 10 deixou o intervalo 80-100", ids(db.searchRobotsByBatteryRange(80, 100)).equals(Set.of(11)));
        check("Robô 10 aparece no intervalo 10-20 (com o 13)", ids(db.searchRobotsByBatteryRange(10, 20)).equals(Set.of(10, 13)));

        db.editEntity(32, Artifact.class, a -> a.setScientificValue(60));
        check("Artefacto 32 aparece em 60-60", ids(db.searchArtifactsByScientificValue(60, 60)).equals(Set.of(32)));

        db.editEntity(21, Room.class, r -> r.setHazardIndex(0.5));
        check("Sala 21 aparece em 0-1", ids(db.searchRoomsByHazardIndex(0, 1)).equals(Set.of(21)));

        db.removeEntity(11);
        check("Robô removido deixa de aparecer na pesquisa por bateria",
                !ids(db.searchRobotsByBatteryRange(0, 100)).contains(11));
        check("Robô removido deixa de aparecer na pesquisa por substring", db.searchBySubstring("explorer-b").isEmpty());
    }

    /** Pesquisas numa base de dados vazia. */
    public static void testEmptyDatabase() {
        section("R3 - Base de dados vazia");
        DatabaseManager db = freshDb("r3_empty.txt");

        check("Bateria devolve vazio", db.searchRobotsByBatteryRange(0, 100).isEmpty());
        check("Valor científico devolve vazio", db.searchArtifactsByScientificValue(0, 100).isEmpty());
        check("Índice de perigo devolve vazio", db.searchRoomsByHazardIndex(0, 100).isEmpty());
        check("Substring devolve vazio", db.searchBySubstring("a").isEmpty());
    }

    // ---------------------------------------------------------------- auxiliares (R3 combinadas)
    

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }

    /** 4 robôs: 2 exploradores e 2 de transporte, com bateria, versão e estado diferentes. */
    private static DatabaseManager robotsDb(String file) {
        DatabaseManager db = freshDb(file);
        db.insertEntity(new ExplorerRobot(1, "Scout-A", 90, d(2026, 1, 10), "ACTIVE", 10));
        db.insertEntity(new ExplorerRobot(2, "Scout-B", 40, d(2025, 6, 1), "CHARGING", 15));
        db.insertEntity(new CarrierRobot(3, "Hauler-A", 70, d(2026, 3, 15), "ACTIVE", 100));
        db.insertEntity(new CarrierRobot(4, "Hauler-B", 20, d(2024, 12, 31), "ACTIVE", 50));
        return db;
    }

    /** 4 artefactos de 3 subtipos. */
    private static DatabaseManager artifactsDb(String file) {
        DatabaseManager db = freshDb(file);
        db.insertEntity(new TechRelic(10, "Relic-Alpha", 5, 90, 2, "Pre-Collapse"));
        db.insertEntity(new TechRelic(11, "Relic-Beta", 12, 40, 1, "Early-Age"));
        db.insertEntity(new EnergyCrystal(12, "Crystal-Gamma", 3, 70, 6, 50));
        db.insertEntity(new RadioactiveMaterial(13, "Uranium-Delta", 20, 95, 9, 8.5));
        return db;
    }

    /** 4 salas com zonas, segurança, perigo e datas diferentes. */
    private static DatabaseManager roomsDb(String file) {
        DatabaseManager db = freshDb(file);
        db.insertEntity(new Room(20, "R-A1", "STORAGE", 1, 1.0, d(2026, 2, 1), false));
        db.insertEntity(new Room(21, "R-B2", "REACTOR", 5, 8.0, d(2026, 5, 10), false));
        db.insertEntity(new Room(22, "R-C3", "STORAGE", 3, 4.5, d(2025, 11, 20), false));
        db.insertEntity(new Room(23, "R-D4", "REACTOR", 4, 6.0, d(2026, 7, 1), true));
        return db;
    }

    // ---------------------------------------------------------------- searchRobots

    /** Pesquisa combinada de robôs: tipo, bateria, data de versão e estado. */
    public static void testSearchRobots() {
        section("R3 - searchRobots (combinada)");
        DatabaseManager db = robotsDb("r3_robots.txt");

        check("Sem filtros devolve os 4", ids(db.searchRobots(null, null, null, null, null, null)).equals(Set.of(1, 2, 3, 4)));
        check("Tipo ExplorerRobot -> 1 e 2", ids(db.searchRobots(ExplorerRobot.class, null, null, null, null, null)).equals(Set.of(1, 2)));
        check("Tipo CarrierRobot -> 3 e 4", ids(db.searchRobots(CarrierRobot.class, null, null, null, null, null)).equals(Set.of(3, 4)));
        check("Tipo Robot (superclasse) -> todos", ids(db.searchRobots(Robot.class, null, null, null, null, null)).equals(Set.of(1, 2, 3, 4)));

        check("Bateria 50-100 -> 1 e 3", ids(db.searchRobots(null, 50.0, 100.0, null, null, null)).equals(Set.of(1, 3)));
        check("Só mínimo 70 (limites inclusivos) -> 1 e 3", ids(db.searchRobots(null, 70.0, null, null, null, null)).equals(Set.of(1, 3)));
        check("Só máximo 40 (inclusivo) -> 2 e 4", ids(db.searchRobots(null, null, 40.0, null, null, null)).equals(Set.of(2, 4)));
        check("Bateria 50-100 + CarrierRobot -> 3", ids(db.searchRobots(CarrierRobot.class, 50.0, 100.0, null, null, null)).equals(Set.of(3)));

        check("Estado ACTIVE -> 1, 3 e 4", ids(db.searchRobots(null, null, null, null, null, "ACTIVE")).equals(Set.of(1, 3, 4)));
        check("Estado ignora maiúsculas (\"active\")", ids(db.searchRobots(null, null, null, null, null, "active")).equals(Set.of(1, 3, 4)));
        check("ExplorerRobot + ACTIVE -> 1", ids(db.searchRobots(ExplorerRobot.class, null, null, null, null, "ACTIVE")).equals(Set.of(1)));

        check("Versão em 2026 -> 1 e 3", ids(db.searchRobots(null, null, null, d(2026, 1, 1), d(2026, 12, 31), null)).equals(Set.of(1, 3)));
        check("Só 'desde' 2026-01-10 (inclusivo) -> 1 e 3", ids(db.searchRobots(null, null, null, d(2026, 1, 10), null, null)).equals(Set.of(1, 3)));
        check("Só 'até' 2025-12-31 -> 2 e 4", ids(db.searchRobots(null, null, null, null, d(2025, 12, 31), null)).equals(Set.of(2, 4)));
        check("Bateria >=60 + versão desde 2026 + ACTIVE -> 1 e 3",
                ids(db.searchRobots(null, 60.0, null, d(2026, 1, 1), null, "ACTIVE")).equals(Set.of(1, 3)));

        check("Sem correspondência -> vazio", db.searchRobots(ExplorerRobot.class, 95.0, 100.0, null, null, null).isEmpty());
        check("Estado inexistente -> vazio", db.searchRobots(null, null, null, null, null, "BROKEN").isEmpty());
    }

    /** Robô com data de versão nula: só aparece quando não há filtro de data. */
    public static void testSearchRobotsNullDate() {
        section("R3 - searchRobots com data nula");
        DatabaseManager db = robotsDb("r3_robots_null.txt");
        db.insertEntity(new ExplorerRobot(5, "Scout-X", 50, null, "ACTIVE", 5));

        check("Sem filtro de data inclui o robô 5", ids(db.searchRobots(null, null, null, null, null, null)).contains(5));
        check("Com filtro de data exclui o robô 5 (sem exceção)",
                !ids(db.searchRobots(null, null, null, d(2000, 1, 1), d(2100, 1, 1), null)).contains(5));
    }

    // ---------------------------------------------------------------- searchArtifacts

    /** Pesquisa combinada de artefactos: tipo, peso, perigo, valor científico e descrição. */
    public static void testSearchArtifacts() {
        section("R3 - searchArtifacts (combinada)");
        DatabaseManager db = artifactsDb("r3_artifacts.txt");

        check("Sem filtros devolve os 4", ids(db.searchArtifacts(null, null, null, null, null, null, null)).equals(Set.of(10, 11, 12, 13)));
        check("Tipo TechRelic -> 10 e 11", ids(db.searchArtifacts(TechRelic.class, null, null, null, null, null, null)).equals(Set.of(10, 11)));
        check("Tipo EnergyCrystal -> 12", ids(db.searchArtifacts(EnergyCrystal.class, null, null, null, null, null, null)).equals(Set.of(12)));
        check("Tipo RadioactiveMaterial -> 13", ids(db.searchArtifacts(RadioactiveMaterial.class, null, null, null, null, null, null)).equals(Set.of(13)));
        check("Tipo Artifact (superclasse) -> todos", ids(db.searchArtifacts(Artifact.class, null, null, null, null, null, null)).equals(Set.of(10, 11, 12, 13)));

        check("Peso 4-15 -> 10 e 11", ids(db.searchArtifacts(null, 4.0, 15.0, null, null, null, null)).equals(Set.of(10, 11)));
        check("Só peso máximo 5 (inclusivo) -> 10 e 12", ids(db.searchArtifacts(null, null, 5.0, null, null, null, null)).equals(Set.of(10, 12)));
        check("Só peso mínimo 20 (inclusivo) -> 13", ids(db.searchArtifacts(null, 20.0, null, null, null, null, null)).equals(Set.of(13)));

        check("Perigo mínimo 6 -> 12 e 13", ids(db.searchArtifacts(null, null, null, 6, null, null, null)).equals(Set.of(12, 13)));
        check("Perigo 1-2 -> 10 e 11", ids(db.searchArtifacts(null, null, null, 1, 2, null, null)).equals(Set.of(10, 11)));

        check("Valor científico mínimo 70 (inclusivo) -> 10, 12 e 13", ids(db.searchArtifacts(null, null, null, null, null, 70, null)).equals(Set.of(10, 12, 13)));
        check("Valor >= 70 + perigo <= 6 -> 10 e 12", ids(db.searchArtifacts(null, null, null, null, 6, 70, null)).equals(Set.of(10, 12)));
        check("TechRelic + valor >= 80 -> 10", ids(db.searchArtifacts(TechRelic.class, null, null, null, null, 80, null)).equals(Set.of(10)));

        check("Descrição \"relic\" -> 10 e 11", ids(db.searchArtifacts(null, null, null, null, null, null, "relic")).equals(Set.of(10, 11)));
        check("Descrição ignora maiúsculas (\"DELTA\") -> 13", ids(db.searchArtifacts(null, null, null, null, null, null, "DELTA")).equals(Set.of(13)));
        check("Descrição em branco = sem filtro", ids(db.searchArtifacts(null, null, null, null, null, null, "  ")).size() == 4);

        check("Todos os filtros juntos -> 13",
                ids(db.searchArtifacts(RadioactiveMaterial.class, 15.0, 25.0, 8, 10, 90, "uranium")).equals(Set.of(13)));
        check("Peso >=4 + perigo >=5 + valor >=50 -> 13 (o 12 pesa 3)",
                ids(db.searchArtifacts(null, 4.0, null, 5, null, 50, null)).equals(Set.of(13)));
        check("Sem correspondência -> vazio", db.searchArtifacts(EnergyCrystal.class, null, null, null, null, 90, null).isEmpty());
    }

    // ---------------------------------------------------------------- searchRooms

    /** Pesquisa combinada de salas: zona, segurança, data de deteção, perigo e código. */
    public static void testSearchRooms() {
        section("R3 - searchRooms (combinada)");
        DatabaseManager db = roomsDb("r3_rooms.txt");

        check("Sem filtros devolve as 4", ids(db.searchRooms(null, null, null, null, null, null, null, null)).equals(Set.of(20, 21, 22, 23)));
        check("Zona STORAGE -> 20 e 22", ids(db.searchRooms("STORAGE", null, null, null, null, null, null, null)).equals(Set.of(20, 22)));
        check("Zona ignora maiúsculas (\"reactor\") -> 21 e 23", ids(db.searchRooms("reactor", null, null, null, null, null, null, null)).equals(Set.of(21, 23)));

        check("Segurança 3-4 -> 22 e 23", ids(db.searchRooms(null, 3, 4, null, null, null, null, null)).equals(Set.of(22, 23)));
        check("Segurança mínima 4 -> 21 e 23", ids(db.searchRooms(null, 4, null, null, null, null, null, null)).equals(Set.of(21, 23)));
        check("Segurança máxima 1 -> 20", ids(db.searchRooms(null, null, 1, null, null, null, null, null)).equals(Set.of(20)));

        check("Perigo 4-7 -> 22 e 23", ids(db.searchRooms(null, null, null, null, null, 4.0, 7.0, null)).equals(Set.of(22, 23)));
        check("Só perigo mínimo 6 -> 21 e 23", ids(db.searchRooms(null, null, null, null, null, 6.0, null, null)).equals(Set.of(21, 23)));
        check("Perigo decimal exato 4.5-4.5 -> 22", ids(db.searchRooms(null, null, null, null, null, 4.5, 4.5, null)).equals(Set.of(22)));
        check("Perigo 4.4-4.49 -> vazio", db.searchRooms(null, null, null, null, null, 4.4, 4.49, null).isEmpty());

        check("Deteção 2026-01-01..2026-06-30 -> 20 e 21", ids(db.searchRooms(null, null, null, d(2026, 1, 1), d(2026, 6, 30), null, null, null)).equals(Set.of(20, 21)));
        check("Deteção desde 2026-07-01 (inclusivo) -> 23", ids(db.searchRooms(null, null, null, d(2026, 7, 1), null, null, null, null)).equals(Set.of(23)));
        check("Deteção até 2025-12-31 -> 22", ids(db.searchRooms(null, null, null, null, d(2025, 12, 31), null, null, null)).equals(Set.of(22)));

        check("Código \"b2\" -> 21", ids(db.searchRooms(null, null, null, null, null, null, null, "b2")).equals(Set.of(21)));
        check("Código \"R-\" -> as 4", ids(db.searchRooms(null, null, null, null, null, null, null, "R-")).size() == 4);

        check("REACTOR + segurança >= 5 -> 21", ids(db.searchRooms("REACTOR", 5, null, null, null, null, null, null)).equals(Set.of(21)));
        check("STORAGE + perigo <= 2 -> 20", ids(db.searchRooms("STORAGE", null, null, null, null, null, 2.0, null)).equals(Set.of(20)));
        check("REACTOR + perigo 7-9 + deteção desde 2026 -> 21",
                ids(db.searchRooms("REACTOR", null, null, d(2026, 1, 1), null, 7.0, 9.0, null)).equals(Set.of(21)));
        check("Sem correspondência -> vazio", db.searchRooms("STORAGE", 5, null, null, null, null, null, null).isEmpty());
    }

    // ---------------------------------------------------------------- consistência e BD vazia

    /** As pesquisas combinadas acompanham edições e remoções (a BST usada tem de estar atualizada). */
    public static void testCombinedSearchAfterEditAndRemove() {
        section("R3 - Pesquisas combinadas após editar e remover");

        DatabaseManager rdb = robotsDb("r3_comb_robots.txt");
        rdb.editEntity(2, Robot.class, r -> r.setBatteryLevel(95));
        check("Robô 2 passou a bateria 95 -> aparece em 90-100 com o 1",
                ids(rdb.searchRobots(null, 90.0, 100.0, null, null, null)).equals(Set.of(1, 2)));
        rdb.removeEntity(1);
        check("Robô 1 removido deixa de aparecer",
                ids(rdb.searchRobots(null, 90.0, 100.0, null, null, null)).equals(Set.of(2)));

        DatabaseManager adb = artifactsDb("r3_comb_artifacts.txt");
        adb.editEntity(11, Artifact.class, a -> a.setScientificValue(99));
        check("Artefacto 11 passou a valor 99 -> aparece com valor >= 95",
                ids(adb.searchArtifacts(null, null, null, null, null, 95, null)).equals(Set.of(11, 13)));
        adb.removeEntity(13);
        check("Artefacto 13 removido deixa de aparecer",
                ids(adb.searchArtifacts(null, null, null, null, null, 95, null)).equals(Set.of(11)));

        DatabaseManager sdb = roomsDb("r3_comb_rooms.txt");
        sdb.editEntity(22, Room.class, r -> r.setHazardIndex(9.0));
        check("Sala 22 passou a perigo 9 -> aparece com perigo >= 8",
                ids(sdb.searchRooms(null, null, null, null, null, 8.0, null, null)).equals(Set.of(21, 22)));
        sdb.removeEntity(21);
        check("Sala 21 removida deixa de aparecer",
                ids(sdb.searchRooms(null, null, null, null, null, 8.0, null, null)).equals(Set.of(22)));

        check("Consistência mantém-se (robôs)", rdb.validateConsistency().isEmpty());
        check("Consistência mantém-se (artefactos)", adb.validateConsistency().isEmpty());
        check("Consistência mantém-se (salas)", sdb.validateConsistency().isEmpty());
    }

    /** Pesquisas combinadas numa base de dados vazia. */
    public static void testCombinedEmptyDatabase() {
        section("R3 - Pesquisas combinadas com BD vazia");
        DatabaseManager db = freshDb("r3_comb_empty.txt");

        check("searchRobots devolve vazio", db.searchRobots(null, null, null, null, null, null).isEmpty());
        check("searchRobots com limites devolve vazio", db.searchRobots(null, 0.0, 100.0, null, null, null).isEmpty());
        check("searchArtifacts devolve vazio", db.searchArtifacts(null, null, null, null, null, null, null).isEmpty());
        check("searchArtifacts com mínimo devolve vazio", db.searchArtifacts(null, null, null, null, null, 0, null).isEmpty());
        check("searchRooms devolve vazio", db.searchRooms(null, null, null, null, null, null, null, null).isEmpty());
        check("searchRooms com limites devolve vazio", db.searchRooms(null, null, null, null, null, 0.0, 10.0, null).isEmpty());
    }
    /** 3b: pesquisa de robôs por substring de nome ou ID. */
    public static void testSearchRobotsBySubstring() {
        section("R3 - searchRobotsBySubstring");
        DatabaseManager db = robotsDb("r3_robot_sub.txt");

        check("\"scout\" -> 1 e 2", ids(db.searchRobotsBySubstring("scout")).equals(Set.of(1, 2)));
        check("Ignora maiúsculas (\"HAULER\") -> 3 e 4", ids(db.searchRobotsBySubstring("HAULER")).equals(Set.of(3, 4)));
        check("\"-a\" -> 1 e 3", ids(db.searchRobotsBySubstring("-a")).equals(Set.of(1, 3)));
        check("Por ID (\"3\") -> 3", ids(db.searchRobotsBySubstring("3")).equals(Set.of(3)));
        check("Sem correspondência -> vazio", db.searchRobotsBySubstring("xyz").isEmpty());
        check("Texto nulo -> vazio", db.searchRobotsBySubstring(null).isEmpty());
        check("Texto em branco -> vazio", db.searchRobotsBySubstring("  ").isEmpty());
    }

    /** 3g: artefactos recolhidos por intervalo de timestamp e subtipo. */
    public static void testSearchCollectedArtifacts() {
        section("R3 - searchCollectedArtifacts (timestamp de recolha)");
        DatabaseManager db = artifactsDb("r3_collected.txt");

        check("Antes de qualquer recolha -> vazio", db.searchCollectedArtifacts(null, null, null).isEmpty());

        db.editEntity(10, Artifact.class, a -> a.setCollectedTimestamp(1000));
        db.editEntity(12, Artifact.class, a -> a.setCollectedTimestamp(2000));
        db.editEntity(13, Artifact.class, a -> a.setCollectedTimestamp(3000));

        check("Sem limites -> 10, 12 e 13 (o 11 nunca foi recolhido)",
                ids(db.searchCollectedArtifacts(null, null, null)).equals(Set.of(10, 12, 13)));
        check("1500-3000 -> 12 e 13", ids(db.searchCollectedArtifacts(null, 1500L, 3000L)).equals(Set.of(12, 13)));
        check("Limites inclusivos (1000-1000) -> 10", ids(db.searchCollectedArtifacts(null, 1000L, 1000L)).equals(Set.of(10)));
        check("Só mínimo 2000 -> 12 e 13", ids(db.searchCollectedArtifacts(null, 2000L, null)).equals(Set.of(12, 13)));
        check("Só máximo 1000 -> 10", ids(db.searchCollectedArtifacts(null, null, 1000L)).equals(Set.of(10)));
        check("TechRelic 0-5000 -> 10", ids(db.searchCollectedArtifacts(TechRelic.class, 0L, 5000L)).equals(Set.of(10)));
        check("EnergyCrystal 0-5000 -> 12", ids(db.searchCollectedArtifacts(EnergyCrystal.class, 0L, 5000L)).equals(Set.of(12)));
        check("Intervalo invertido -> vazio", db.searchCollectedArtifacts(null, 3000L, 1000L).isEmpty());
        check("Consistência após as edições", db.validateConsistency().isEmpty());

        db.editEntity(12, Artifact.class, a -> a.setCollectedTimestamp(5000));
        check("Timestamp alterado: já não aparece em 1500-2500", db.searchCollectedArtifacts(null, 1500L, 2500L).isEmpty());
        check("Timestamp alterado: aparece em 4000-6000", ids(db.searchCollectedArtifacts(null, 4000L, 6000L)).equals(Set.of(12)));

        db.editEntity(10, Artifact.class, a -> a.setCollectedTimestamp(0));
        check("Timestamp posto a 0 sai da BST", !ids(db.searchCollectedArtifacts(null, null, null)).contains(10));

        db.removeEntity(13);
        check("Artefacto removido deixa de aparecer", !ids(db.searchCollectedArtifacts(null, null, null)).contains(13));
        check("Consistência no fim", db.validateConsistency().isEmpty());
    }

    /** 3g: robôs de transporte por capacidade de carga. */
    public static void testSearchCarriers() {
        section("R3 - searchCarriers (capacidade de carga)");
        DatabaseManager db = robotsDb("r3_carriers.txt");

        check("Sem limites -> 3 e 4 (exploradores ficam de fora)", ids(db.searchCarriers(null, null)).equals(Set.of(3, 4)));
        check("Mínimo 60 -> 3", ids(db.searchCarriers(60.0, null)).equals(Set.of(3)));
        check("Máximo 50 (inclusivo) -> 4", ids(db.searchCarriers(null, 50.0)).equals(Set.of(4)));
        check("50-100 (inclusivos) -> 3 e 4", ids(db.searchCarriers(50.0, 100.0)).equals(Set.of(3, 4)));
        check("Mínimo 200 -> vazio", db.searchCarriers(200.0, null).isEmpty());
    }

    /** Executa os testes do R3. */
    public static void runAll() {
        testBatteryRange();
        testScientificValueRange();
        testHazardRange();
        testSubstring();
        testSearchAfterEditAndRemove();
        testEmptyDatabase();
        testSearchRobots();
        testSearchRobotsNullDate();
        testSearchArtifacts();
        testSearchRooms();
        testCombinedSearchAfterEditAndRemove();
        testCombinedEmptyDatabase();
        testSearchRobotsBySubstring();
        testSearchCollectedArtifacts();
        testSearchCarriers();
    }

    /** @param args não utilizado */
    public static void main(String[] args) {
        runAll();
        summary();
    }
}