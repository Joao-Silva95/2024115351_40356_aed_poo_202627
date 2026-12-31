package test.R10;

import domain.Common.Artifact;
import domain.Common.Robot;
import graph.Model.LabyrinthGraph;
import io.TextFileManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Testes unitários para o requisito R10 (Importação, Exportação e Scripts em ficheiros de texto).
 */
public class TestR10 {

    public static void main(String[] args) {
        runAllTests();
    }

    /**
     * Executa os testes de R10b (importação), R10c (script de missão) e R10a (exportação).
     */
    public static void runAllTests() {
        System.out.println("=== TESTE R10: Persistência em Ficheiros de Texto ===");
        try {
            Path dataDir = Path.of("data");
            Files.createDirectories(dataDir);

            String dadosPath = "data/dados.txt";
            String missaoPath = "data/missao.txt";
            String relatorioPath = "data/relatorio.txt";

            // 1. Preparar ficheiro de dados de entrada (R10b)
            List<String> dados = List.of(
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
            );
            TextFileManager.exportTextReport(dadosPath, dados);

            // 2. Testar importação para o grafo (R10b)
            LabyrinthGraph graph = new LabyrinthGraph();
            TextFileManager.loadDataFromFile(dadosPath, graph);
            System.out.println("R10b OK -> Vértices carregados: " + graph.getVertexCount()
                    + " | Arestas carregadas: " + graph.getEdgeCount());

            // 3. Preparar ficheiro de missão (R10c)
            List<String> missao = List.of(
                    "# MOVE;robotId;origemId;destinoId;timestamp",
                    "MOVE;100;1;2;1010",
                    "# COLLECT;robotId;artifactId;timestamp",
                    "COLLECT;100;10;1020"
            );
            TextFileManager.exportTextReport(missaoPath, missao);

            // 4. Testar execução do script em batch (R10c)
            TextFileManager.runMissionScript(missaoPath, graph);

            Robot robot100 = (Robot) graph.getEntity("100");
            Artifact artifact10 = (Artifact) graph.getEntity("10");
            System.out.println("R10c OK -> Bateria final Robô 100: " + robot100.getBatteryLevel()
                    + " | Timestamp recolha Artefacto 10: " + artifact10.getCollectedTimestamp()
                    + " | Total de arestas após missão: " + graph.getEdgeCount());

            // 5. Exportar relatório final (R10a)
            List<String> relatorio = List.of(
                    "=== RELATORIO DE MISSAO (R10a) ===",
                    "Vertices no grafo: " + graph.getVertexCount(),
                    "Arestas no grafo: " + graph.getEdgeCount(),
                    "Estado final Robo 100: " + robot100,
                    "Artefacto 10 recolhido em: " + artifact10.getCollectedTimestamp()
            );
            TextFileManager.exportTextReport(relatorioPath, relatorio);
            System.out.println("R10a OK -> Relatório gravado em: " + relatorioPath);

        } catch (IOException e) {
            System.out.println("Erro no teste R10: " + e.getMessage());
        }
    }
}