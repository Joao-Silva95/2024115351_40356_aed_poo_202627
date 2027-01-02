package test;

import test.R2.DatabaseManagerTest;
import test.R3.SearchTest;
import test.R4.ConsistencyTest;
import test.R7.TestR7;
import test.R8.*;
import test.R10.TestR10;
import test.R11.TestR11;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static test.Common.TestUtil.summary;

/**
 * Executa todos os testes (R2, R3 e R4) e guarda a saída em test_results/AllTests_output.txt.
 */
public class AllTests {

    /**
     * @param args não utilizado
     * @throws Exception se falhar a criação do ficheiro de resultados ou algum teste
     */
    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("test_results"));
        PrintStream console = System.out;
        PrintStream file = new PrintStream(new FileOutputStream("test_results/AllTests_output.txt"), true,
                StandardCharsets.UTF_8);
        System.setOut(new PrintStream(new OutputStream() {
            @Override
            public void write(int b) {
                console.write(b);
                file.write(b);
            }
        }, true, StandardCharsets.UTF_8));

        DatabaseManagerTest.runAll();
        SearchTest.runAll();
        ConsistencyTest.runAll();
        TestR7.runAll();
        GraphAlgorithmsTest.runAll();
        LargeScaleGraphTest.runAll();
        TestR10.runAll();
        TestR11.runAll();
        summary();
        file.close();
    }
}