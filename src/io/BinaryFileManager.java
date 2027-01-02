package io;

import graph.Model.LabyrinthGraph;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

/**
 * Gestão de serialização binária do estado do sistema (R11).
 */
public class BinaryFileManager {

    /**
     * Grava o grafo (e todas as entidades/arestas associadas) num ficheiro binário (.bin).
     *
     * @param filePath caminho do ficheiro de destino
     * @param graph    grafo a serializar
     * @throws IOException se ocorrer erro de escrita
     */
    public static void saveGraph(String filePath, LabyrinthGraph graph) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(filePath))) {
            oos.writeObject(graph);
        }
    }

    /**
     * Carrega um grafo a partir de um ficheiro binário (.bin).
     *
     * @param filePath caminho do ficheiro de entrada
     * @return grafo desserializado
     * @throws IOException            se ocorrer erro de leitura
     * @throws ClassNotFoundException se a classe gravada não for encontrada
     */
    public static LabyrinthGraph loadGraph(String filePath) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(filePath))) {
            return (LabyrinthGraph) ois.readObject();
        }
    }
}