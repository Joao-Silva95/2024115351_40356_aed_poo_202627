package test.R11;

import domain.Common.Robot;
import graph.Model.LabyrinthGraph;
import io.BinaryFileManager;
import test.R10.TestR10;

import java.nio.file.Files;
import java.nio.file.Path;

import static test.Common.TestUtil.*;

/**
 * Testes do R11: serialização binária do grafo.
 */
public class TestR11 {

    /** Gravar e voltar a ler o grafo preserva o seu conteúdo. */
    public static void testSaveAndLoad() throws Exception {
        section("R11 - Gravar e ler em binário");
        LabyrinthGraph original = TestR10.loadSample("r11_dados.txt");
        String binPath = Path.of(DIR, "r11_labyrinth.bin").toString();

        BinaryFileManager.saveGraph(binPath, original);
        check("Ficheiro binário foi criado", Files.exists(Path.of(binPath)));

        LabyrinthGraph loaded = BinaryFileManager.loadGraph(binPath);
        check("Mesmo número de vértices", loaded.getVertexCount() == original.getVertexCount());
        check("Mesmo número de arestas", loaded.getEdgeCount() == original.getEdgeCount());

        Robot before = (Robot) original.getEntity("100");
        Robot after = (Robot) loaded.getEntity("100");
        check("Robô 100 existe no grafo lido", after != null);
        check("Robô 100 mantém a bateria",
                after != null && after.getBatteryLevel() == before.getBatteryLevel());
    }

    /** Executa os testes do R11. */
    public static void runAll() throws Exception {
        testSaveAndLoad();
    }

    /** @param args não utilizado */
    public static void main(String[] args) throws Exception {
        runAll();
        summary();
    }
}