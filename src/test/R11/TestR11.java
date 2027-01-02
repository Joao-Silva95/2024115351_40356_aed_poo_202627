package test.R11;


import domain.Common.Robot;
import graph.Model.LabyrinthGraph;
import io.BinaryFileManager;
import io.TextFileManager;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Testes unitários para o requisito R11 (Serialização binária).
 */
public class TestR11 {

    public static void main(String[] args) {
        runAllTests();
    }

    /**
     * Testa a gravação e leitura binária de um LabyrinthGraph.
     */
    public static void runAllTests() {
        System.out.println("=== TESTE R11: Serialização Binária ===");
        try {
            Files.createDirectories(Path.of("data"));
            String binPath = "data/labyrinth.bin";

            // 1. Criar e popular um grafo a partir do ficheiro de dados já criado no R10
            LabyrinthGraph original = new LabyrinthGraph();
            TextFileManager.loadDataFromFile("data/dados.txt", original);

            // 2. Gravar em ficheiro binário
            BinaryFileManager.saveGraph(binPath, original);
            System.out.println("R11 Export OK -> Grafo guardado em " + binPath);

            // 3. Ler do ficheiro binário para um novo objeto
            LabyrinthGraph loaded = BinaryFileManager.loadGraph(binPath);
            Robot r100 = (Robot) loaded.getEntity("100");

            System.out.println("R11 Import OK -> Vértices: " + loaded.getVertexCount()
                    + " | Arestas: " + loaded.getEdgeCount()
                    + " | Robô 100: " + r100);

        } catch (Exception e) {
            System.out.println("Erro no teste R11: " + e.getMessage());
            e.printStackTrace();
        }
    }
}