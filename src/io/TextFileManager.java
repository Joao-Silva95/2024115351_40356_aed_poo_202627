package io;

import domain.Artifacts.EnergyCrystal;
import domain.Artifacts.RadioactiveMaterial;
import domain.Artifacts.TechRelic;
import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Robot;
import domain.Common.Room;
import domain.Robots.CarrierRobot;
import domain.Robots.ExplorerRobot;
import graph.Enums.RelationType;
import graph.Enums.WeightType;
import graph.Model.LabyrinthGraph;
import graph.Results.PathResult;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Gestão de importação, exportação e scripts de missão em ficheiros de texto (R10).
 */
public class TextFileManager {

    // ---------------------------------------------------------------- R10a: Exportação

    /**
     * Guarda linhas de texto (dados da BD ou resultados de pesquisas) num ficheiro.
     *
     * @param filePath caminho do ficheiro de destino (.txt / .csv)
     * @param lines    linhas a escrever
     * @throws IOException se ocorrer erro de escrita
     */
    public static void exportTextReport(String filePath, List<String> lines) throws IOException {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filePath))) {
            for (String line : lines) {
                bw.write(line);
                bw.newLine();
            }
        }
    }

    // ---------------------------------------------------------------- R10b: Importação

    /**
     * Carrega entidades (salas, artefactos e robôs) e arestas de um ficheiro .txt para o grafo.
     * Linhas vazias ou começadas por '#' são ignoradas.
     *
     * @param filePath caminho do ficheiro de entrada
     * @param graph    grafo onde os dados serão inseridos
     * @throws IOException se ocorrer erro de leitura
     */
    public static void loadDataFromFile(String filePath, LabyrinthGraph graph) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] p = line.split(";");
                String type = p[0];

                switch (type) {
                    case "CARRIER_ROBOT": {
                        // CARRIER_ROBOT;id;name;batteryLevel;systemVersionDate;operationalState;cargoCapacity;[currentCargoWeight]
                        CarrierRobot cr = new CarrierRobot(
                                Integer.parseInt(p[1]),
                                p[2],
                                Double.parseDouble(p[3]),
                                LocalDate.parse(p[4]),
                                p[5],
                                Double.parseDouble(p[6])
                        );
                        if (p.length > 7) {
                            cr.setCurrentCargoWeight(Double.parseDouble(p[7]));
                        }
                        graph.adicionarVertice(p[1], cr);
                        break;
                    }

                    case "EXPLORER_ROBOT": {
                        // EXPLORER_ROBOT;id;name;batteryLevel;systemVersionDate;operationalState;scanRadius
                        ExplorerRobot er = new ExplorerRobot(
                                Integer.parseInt(p[1]),
                                p[2],
                                Double.parseDouble(p[3]),
                                LocalDate.parse(p[4]),
                                p[5],
                                Double.parseDouble(p[6])
                        );
                        graph.adicionarVertice(p[1], er);
                        break;
                    }

                    case "ROOM":
                        // ROOM;id;name;zoneType;securityLevel;hazardIndex;detectionDate;maintenanceRoom
                        Room room = new Room(
                                Integer.parseInt(p[1]),
                                p[2],
                                p[3],
                                Integer.parseInt(p[4]),
                                Double.parseDouble(p[5]),
                                LocalDate.parse(p[6]),
                                Boolean.parseBoolean(p[7])
                        );
                        graph.adicionarVertice(p[1], room);
                        break;

                    case "ENERGY_CRYSTAL":
                        // ENERGY_CRYSTAL;id;name;weight;scientificValue;dangerLevel;energyYield
                        EnergyCrystal ec = new EnergyCrystal(
                                Integer.parseInt(p[1]),
                                p[2],
                                Double.parseDouble(p[3]),
                                Integer.parseInt(p[4]),
                                Integer.parseInt(p[5]),
                                Double.parseDouble(p[6])
                        );
                        graph.adicionarVertice(p[1], ec);
                        break;

                    case "RADIOACTIVE_MATERIAL":
                        // RADIOACTIVE_MATERIAL;id;name;weight;scientificValue;dangerLevel;radiationLevel
                        RadioactiveMaterial rm = new RadioactiveMaterial(
                                Integer.parseInt(p[1]),
                                p[2],
                                Double.parseDouble(p[3]),
                                Integer.parseInt(p[4]),
                                Integer.parseInt(p[5]),
                                Double.parseDouble(p[6])
                        );
                        graph.adicionarVertice(p[1], rm);
                        break;

                    case "TECH_RELIC":
                        // TECH_RELIC;id;name;weight;scientificValue;dangerLevel;historicalEra
                        TechRelic tr = new TechRelic(
                                Integer.parseInt(p[1]),
                                p[2],
                                Double.parseDouble(p[3]),
                                Integer.parseInt(p[4]),
                                Integer.parseInt(p[5]),
                                p[6]
                        );
                        graph.adicionarVertice(p[1], tr);
                        break;

                    case "EDGE":
                        // EDGE;idOrigem;idDestino;tipoRelacao;dist;energy;rad;time;timestamp
                        graph.adicionarAresta(
                                p[1],
                                p[2],
                                RelationType.valueOf(p[3]),
                                Double.parseDouble(p[4]),
                                Double.parseDouble(p[5]),
                                Double.parseDouble(p[6]),
                                Double.parseDouble(p[7]),
                                Long.parseLong(p[8])
                        );
                        break;

                    default:
                        System.out.println("Tipo desconhecido ignorado: " + type);
                        break;
                }
            }
        }
    }

    // ---------------------------------------------------------------- R10c: Script em batch

    /**
     * Executa um script de missão em batch sobre o grafo, atualizando o estado dos robôs,
     * artefactos e adicionando as respetivas relações temporais ao grafo.
     *
     * @param filePath caminho do ficheiro de script
     * @param graph    grafo onde a missão é simulada
     * @throws IOException se ocorrer erro de leitura
     */
    public static void runMissionScript(String filePath, LabyrinthGraph graph) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] p = line.split(";");
                String command = p[0];

                switch (command) {
                    case "MOVE": {
                        // MOVE;robotId;origemId;destinoId;timestamp
                        String robotId = p[1];
                        String origemId = p[2];
                        String destinoId = p[3];
                        long timestamp = Long.parseLong(p[4]);

                        Entity ent = graph.getEntity(robotId);
                        if (!(ent instanceof Robot robot)) {
                            System.out.println("MOVE ignorado: robô inválido " + robotId);
                            break;
                        }

                        Optional<PathResult> pathOpt = graph.getShortestPath(origemId, destinoId, WeightType.ENERGY);
                        if (pathOpt.isEmpty()) {
                            System.out.println("MOVE falhou: sem caminho de " + origemId + " para " + destinoId);
                            break;
                        }

                        PathResult path = pathOpt.get();
                        double newBattery = robot.getBatteryLevel() - path.totalEnergy();
                        if (newBattery < 0) {
                            System.out.println("MOVE falhou: bateria insuficiente para " + robotId);
                            break;
                        }

                        robot.setBatteryLevel(newBattery);
                        graph.adicionarRelacao(robotId, destinoId, RelationType.TRAVERSAL, timestamp);
                        System.out.println("MOVE OK: " + robotId + " -> " + destinoId + " (bateria=" + newBattery + ")");
                        break;
                    }

                    case "COLLECT": {
                        // COLLECT;robotId;artifactId;timestamp
                        String robotId = p[1];
                        String artifactId = p[2];
                        long timestamp = Long.parseLong(p[3]);

                        Entity rEnt = graph.getEntity(robotId);
                        Entity aEnt = graph.getEntity(artifactId);
                        if (!(rEnt instanceof Robot) || !(aEnt instanceof Artifact artifact)) {
                            System.out.println("COLLECT ignorado: entidade inválida");
                            break;
                        }

                        artifact.setCollectedTimestamp(timestamp);
                        graph.adicionarRelacao(robotId, artifactId, RelationType.COLLECTS, timestamp);
                        System.out.println("COLLECT OK: " + robotId + " recolheu " + artifactId);
                        break;
                    }

                    default:
                        System.out.println("Comando desconhecido ignorado: " + command);
                        break;
                }
            }
        }
    }
}