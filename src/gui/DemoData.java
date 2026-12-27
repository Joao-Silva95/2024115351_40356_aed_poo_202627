package gui;

import domain.Artifacts.EnergyCrystal;
import domain.Artifacts.RadioactiveMaterial;
import domain.Artifacts.TechRelic;
import domain.Robots.CarrierRobot;
import domain.Robots.ExplorerRobot;
import graph.Enums.RelationType;
import graph.Model.LabyrinthGraph;
import repository.DatabaseManager;

import java.time.LocalDate;

/**
 * Dados iniciais de demonstração para a GUI (sem dependência de test.*).
 */
public final class DemoData {

    private DemoData() {
    }

    public static void populate(DatabaseManager db) {
        db.insertEntity(new ExplorerRobot(10, "Explorer-A", 90, LocalDate.of(2026, 1, 15), "ACTIVE", 25));
        db.insertEntity(new ExplorerRobot(11, "Explorer-B", 90, LocalDate.of(2026, 2, 1), "ACTIVE", 30));
        db.insertEntity(new CarrierRobot(12, "Carrier-C", 70, LocalDate.of(2026, 3, 1), "CHARGING", 200));
        db.insertEntity(new CarrierRobot(13, "Carrier-D", 20, LocalDate.of(2026, 3, 5), "IDLE", 150));

        db.insertEntity(new RadioactiveMaterial(30, "Uranio", 12.5, 80, 9, 4.2));
        db.insertEntity(new TechRelic(31, "Disco antigo", 3.2, 70, 2, "Pre-Collapse"));
        db.insertEntity(new EnergyCrystal(32, "Cristal azul", 1.5, 85, 4, 120.0));
        db.insertEntity(new EnergyCrystal(33, "Cristal verde", 2.0, 85, 3, 90.0));

        db.insertEntity(new domain.Common.Room(20, "R-01", "STORAGE", 2, 1.5, LocalDate.of(2026, 2, 10), true));
        db.insertEntity(new domain.Common.Room(21, "R-02", "REACTOR", 5, 9.0, LocalDate.of(2026, 2, 12), false));
        db.insertEntity(new domain.Common.Room(22, "R-03", "CORRIDOR", 1, 5.0, LocalDate.of(2026, 2, 15), false));
    }

    public static LabyrinthGraph buildScenario(DatabaseManager db) {
        LabyrinthGraph g = new LabyrinthGraph();
        db.listAllEntities().forEach(e -> g.adicionarVertice(String.valueOf(e.getId()), e));

        corridor(g, 20, 21, 10, 20, 8, 5);
        corridor(g, 20, 22, 6, 5, 1, 4);
        corridor(g, 22, 21, 6, 5, 1, 4);
        corridor(g, 21, 20, 10, 20, 8, 5);

        relation(g, 10, 20, RelationType.LOCATION, 0);
        relation(g, 13, 20, RelationType.LOCATION, 0);
        relation(g, 11, 22, RelationType.LOCATION, 0);
        relation(g, 12, 22, RelationType.LOCATION, 0);
        relation(g, 21, 30, RelationType.LOCATION, 0);
        relation(g, 21, 32, RelationType.LOCATION, 0);
        relation(g, 22, 31, RelationType.LOCATION, 0);
        relation(g, 22, 33, RelationType.LOCATION, 0);

        relation(g, 10, 32, RelationType.COLLECTS, 1000);
        relation(g, 11, 31, RelationType.COLLECTS, 2000);
        relation(g, 11, 33, RelationType.COLLECTS, 3000);

        relation(g, 10, 20, RelationType.TRAVERSAL, 1000);
        relation(g, 10, 21, RelationType.TRAVERSAL, 1500);
        relation(g, 11, 22, RelationType.TRAVERSAL, 2000);
        relation(g, 11, 21, RelationType.TRAVERSAL, 2500);
        relation(g, 12, 22, RelationType.TRAVERSAL, 4000);

        relation(g, 10, 11, RelationType.COMMUNICATION, 3500);
        relation(g, 11, 12, RelationType.COMMUNICATION, 3600);
        return g;
    }

    private static void corridor(LabyrinthGraph g, int a, int b, double dist, double energy, double rad, double time) {
        g.adicionarAresta(String.valueOf(a), String.valueOf(b), dist, energy, rad, time, 0);
    }

    private static void relation(LabyrinthGraph g, int a, int b, RelationType t, long ts) {
        g.adicionarRelacao(String.valueOf(a), String.valueOf(b), t, ts);
    }
}