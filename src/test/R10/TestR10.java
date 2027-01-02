package test.R10;

import domain.Common.Artifact;
import domain.Common.Robot;
import graph.Model.LabyrinthGraph;
import io.TextFileManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static test.Common.TestUtil.*;

/**
 * Testes do R10: importação, scripts de missão e exportação em ficheiros de texto.
 */
public class TestR10 {

    /** Grava os dados de exemplo no ficheiro indicado e carrega-os para um grafo novo. */
    public static LabyrinthGraph loadSample(String fileName) throws IOException {
        Files.createDirectories(Path.of(DIR));
        String path = Path.of(DIR, fileName).toString();
        TextFileManager.exportTextReport(path, List.of(
                "# Salas",
                "ROOM;1;S01;STORAGE;2;0.1;2026-10-01;true",
                "ROOM;2;S02;REACTOR;4;0.85;2026-10-02;false",
                "# Robôs",
                "CARRIER_ROBOT;100;Cargo-1;95.0;2026-09-15;ACTIVE;50.0;0.0",
                "EXPLORER_ROBOT;101;Explorer-1;100.0;2026-09-20;ACTIVE;15.5",
                "# Artefactos",
                "ENERGY_CRYSTAL;10;Cristal Alfa;2.5;150;1;50.0",
                "# Arestas (idOrigem;idDestino;tipo;dist;energy;rad;time;timestamp)",
                "EDGE;1;2;CORRIDOR;10.0;5.0;0.2;12.0;1000"
        ));
        LabyrinthGraph graph = new LabyrinthGraph();
        TextFileManager.loadDataFromFile(path, graph);
        return graph;
    }

    /** Executa o script de missão de exemplo sobre o grafo. */
    private static void runSampleMission(LabyrinthGraph graph) throws IOException {
        String path = Path.of(DIR, "r10_missao.txt").toString();
        TextFileManager.exportTextReport(path, List.of(
                "# MOVE;robotId;origemId;destinoId;timestamp",
                "MOVE;100;1;2;1010",
                "# COLLECT;robotId;artifactId;timestamp",
                "COLLECT;100;10;1020"
        ));
        TextFileManager.runMissionScript(path, graph);
    }

    /** R10b: as entidades e arestas do ficheiro são carregadas para o grafo. */
    public static void testImport() throws IOException {
        section("R10b - Importar dados de texto");
        LabyrinthGraph graph = loadSample("r10_dados.txt");

        check("Salas carregadas", graph.getEntity("1") != null && graph.getEntity("2") != null);
        check("Robôs carregados", graph.getEntity("100") != null && graph.getEntity("101") != null);
        check("Artefacto carregado", graph.getEntity("10") != null);
        check("Grafo tem vértices", graph.getVertexCount() > 0);
        check("Grafo tem arestas", graph.getEdgeCount() > 0);
    }

    /** R10c: o script de missão gasta bateria e regista a recolha. */
    public static void testMissionScript() throws IOException {
        section("R10c - Executar script de missão");
        LabyrinthGraph graph = loadSample("r10_dados.txt");
        int edgesBefore = graph.getEdgeCount();
        runSampleMission(graph);

        Robot robot = (Robot) graph.getEntity("100");
        Artifact artifact = (Artifact) graph.getEntity("10");
        check("Bateria do robô 100 diminuiu", robot.getBatteryLevel() < 95.0);
        check("Artefacto 10 recolhido no instante 1020", artifact.getCollectedTimestamp() == 1020);
        check("Nenhuma aresta se perdeu", graph.getEdgeCount() >= edgesBefore);
    }

    /** R10a: o relatório é gravado com as linhas pedidas. */
    public static void testExportReport() throws IOException {
        section("R10a - Exportar relatório");
        LabyrinthGraph graph = loadSample("r10_dados.txt");
        runSampleMission(graph);

        Artifact artifact = (Artifact) graph.getEntity("10");
        List<String> report = List.of(
                "=== RELATORIO DE MISSAO (R10a) ===",
                "Vertices no grafo: " + graph.getVertexCount(),
                "Arestas no grafo: " + graph.getEdgeCount(),
                "Estado final Robo 100: " + graph.getEntity("100"),
                "Artefacto 10 recolhido em: " + artifact.getCollectedTimestamp()
        );
        Path path = Path.of(DIR, "r10_relatorio.txt");
        TextFileManager.exportTextReport(path.toString(), report);

        check("Relatório foi criado", Files.exists(path));
        check("Relatório tem o conteúdo esperado", Files.readAllLines(path).equals(report));
    }

    /** Executa os testes do R10. */
    public static void runAll() throws IOException {
        testImport();
        testMissionScript();
        testExportReport();
    }

    /** @param args não utilizado */
    public static void main(String[] args) throws IOException {
        runAll();
        summary();
    }
}