package graph.Model;

import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Robot;
import domain.Common.Room;
import edu.princeton.cs.algs4.CC;
import edu.princeton.cs.algs4.Digraph;
import edu.princeton.cs.algs4.DijkstraSP;
import edu.princeton.cs.algs4.DirectedEdge;
import edu.princeton.cs.algs4.EdgeWeightedDigraph;
import edu.princeton.cs.algs4.Graph;
import edu.princeton.cs.algs4.KosarajuSharirSCC;
import edu.princeton.cs.algs4.Queue;
import edu.princeton.cs.algs4.RedBlackBST;
import edu.princeton.cs.algs4.SET;
import edu.princeton.cs.algs4.SeparateChainingHashST;
import graph.Enums.RelationType;
import graph.Enums.WeightType;
import graph.Interfaces.GraphManagement;
import graph.Results.CollectionStats;
import graph.Results.PathResult;
import graph.Results.RobotPair;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Grafo dirigido, ponderado, heterogéneo e multi-relacional do labirinto.
 * Os vértices são entidades da BD; as arestas são {@link MultiEdge}.
 * As estruturas de dados auxiliares são da algs4 (SeparateChainingHashST, RedBlackBST, SET, Queue)
 * e os algoritmos também (DijkstraSP, CC, KosarajuSharirSCC). Os grafos da algs4
 * (EdgeWeightedDigraph, Graph, Digraph) são construídos a partir das arestas em cada consulta.
 * A única estrutura do java.util mantida é a lista de vértices, porque a algs4 não tem
 * uma lista dinâmica com acesso por índice.
 */
public class LabyrinthGraph implements GraphManagement, Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * Todas as arestas do grafo, pela ordem de inserção.
     */
    public transient Queue<MultiEdge> hasEdges = new Queue<>();

    /**
     * Todas as entidades-vértice; a posição é o índice do vértice.
     */
    public List<Entity> hasVertices = new ArrayList<>();

    /**
     * ID textual de cada vértice, pela mesma ordem de {@link #hasVertices}.
     */
    private final List<String> vertexIds = new ArrayList<>();

    /**
     * ID textual -> índice do vértice.
     */
    private transient SeparateChainingHashST<String, Integer> entityIdToIndex = new SeparateChainingHashST<>();

    /**
     * Cria um grafo vazio.
     */
    public LabyrinthGraph() {
    }

    /**
     * Mantido por compatibilidade: o grafo cresce sozinho, a capacidade é ignorada.
     *
     * @param expectedVertices número esperado de vértices (ignorado)
     */
    public LabyrinthGraph(int expectedVertices) {
    }

    // ---------------------------------------------------------------- R7: construção

    /**
     * Acrescenta um vértice (ignora IDs repetidos).
     *
     * @param id       ID textual do vértice
     * @param entidade entidade associada
     */
    public void adicionarVertice(String id, Entity entidade) {
        if (id == null || entidade == null) throw new IllegalArgumentException("ID ou entidade nulos");
        if (!entityIdToIndex.contains(id)) {
            entityIdToIndex.put(id, hasVertices.size());
            hasVertices.add(entidade);
            vertexIds.add(id);
        }
    }

    /**
     * Remove um vértice e todas as arestas incidentes, reindexando o grafo.
     *
     * @param id ID textual do vértice a remover
     * @return true se o vértice existia e foi removido
     */
    public boolean removerVertice(String id) {
        if (!contains(id)) return false;
        int removedIdx = entityIdToIndex.get(id);

        hasVertices.remove(removedIdx);
        vertexIds.remove(removedIdx);

        // Reconstrói o mapa ID -> índice
        List<String> keys = new ArrayList<>();
        for (String k : entityIdToIndex.keys()) keys.add(k);
        for (String k : keys) entityIdToIndex.delete(k);
        for (int i = 0; i < vertexIds.size(); i++) {
            entityIdToIndex.put(vertexIds.get(i), i);
        }

        // Filtra e remapeia arestas
        Queue<MultiEdge> newEdges = new Queue<>();
        for (MultiEdge e : hasEdges) {
            int oldFrom = e.from();
            int oldTo = e.to();
            if (oldFrom == removedIdx || oldTo == removedIdx) continue;

            int newFrom = oldFrom > removedIdx ? oldFrom - 1 : oldFrom;
            int newTo = oldTo > removedIdx ? oldTo - 1 : oldTo;

            newEdges.enqueue(new MultiEdge(
                    newFrom,
                    newTo,
                    e.getType(),
                    e.getDistance(),
                    e.getEnergyCost(),
                    e.getRadiationDangerLevel(),
                    e.getTransitTime(),
                    e.getEdgeTimestamp()
            ));
        }
        hasEdges = newEdges;
        return true;
    }

    /** Acrescenta uma aresta do tipo {@link RelationType#CORRIDOR}. */
    public void adicionarAresta(String idOrigem, String idDestino, double dist, double energy, double rad, double time, long timestamp) {
        adicionarAresta(idOrigem, idDestino, RelationType.CORRIDOR, dist, energy, rad, time, timestamp);
    }

    /**
     * Acrescenta uma aresta. Se algum vértice não existir, é ignorada.
     *
     * @throws IllegalArgumentException se algum peso for negativo (o Dijkstra não os aceita)
     */
    public void adicionarAresta(String idOrigem, String idDestino, RelationType type, double dist, double energy, double rad, double time, long timestamp) {
        if (idOrigem == null || idDestino == null) return;
        if (!entityIdToIndex.contains(idOrigem) || !entityIdToIndex.contains(idDestino)) return;
        int u = entityIdToIndex.get(idOrigem);
        int v = entityIdToIndex.get(idDestino);
        if (dist < 0 || energy < 0 || rad < 0 || time < 0)
            throw new IllegalArgumentException("Pesos negativos não são permitidos");
        hasEdges.enqueue(new MultiEdge(u, v, type, dist, energy, rad, time, timestamp));
    }

    /**
     * Acrescenta uma relação sem pesos (evento ou localização).
     */
    public void adicionarRelacao(String idOrigem, String idDestino, RelationType type, long timestamp) {
        adicionarAresta(idOrigem, idDestino, type, 0, 0, 0, 0, timestamp);
    }

    /**
     * @return número de vértices
     */
    public int getVertexCount() {
        return hasVertices.size();
    }

    /**
     * @return número de arestas
     */
    public int getEdgeCount() {
        return hasEdges.size();
    }

    /**
     * @return true se o vértice existe
     */
    public boolean contains(String id) {
        return id != null && entityIdToIndex.contains(id);
    }

    /**
     * @return a entidade do vértice, ou null se não existir
     */
    public Entity getEntity(String id) {
        if (!contains(id)) return null;
        return hasVertices.get(entityIdToIndex.get(id));
    }

    // ---------------------------------------------------------------- R8a: caminhos

    /**
     * Aresta do algs4 que guarda a MultiEdge original.
     */
    private static final class EdgeRef extends DirectedEdge {
        final MultiEdge edge;

        EdgeRef(MultiEdge e, double weight) {
            super(e.from(), e.to(), weight);
            this.edge = e;
        }
    }

    /**
     * Constrói o digrafo do algs4 só com as rotas, pesado pelo critério pedido.
     */
    private EdgeWeightedDigraph buildDigraph(WeightType type) {
        EdgeWeightedDigraph g = new EdgeWeightedDigraph(hasVertices.size());
        for (MultiEdge e : hasEdges)
            if (e.getType().isRoutable()) g.addEdge(new EdgeRef(e, type.of(e)));
        return g;
    }

    /**
     * Converte um caminho do Dijkstra num PathResult.
     */
    private Optional<PathResult> toResult(DijkstraSP sp, int s, int t) {
        if (!sp.hasPathTo(t)) return Optional.empty();
        List<String> vs = new ArrayList<>();
        List<MultiEdge> es = new ArrayList<>();
        vs.add(vertexIds.get(s));
        for (DirectedEdge e : sp.pathTo(t)) {
            es.add(((EdgeRef) e).edge);
            vs.add(vertexIds.get(e.to()));
        }
        return Optional.of(new PathResult(vs, es, sp.distTo(t)));
    }

    @Override
    public Optional<PathResult> getShortestPath(String from, String to, WeightType type) {
        if (!contains(from) || !contains(to)) return Optional.empty();
        int s = entityIdToIndex.get(from);
        int t = entityIdToIndex.get(to);
        return toResult(new DijkstraSP(buildDigraph(type), s), s, t);
    }

    // ---------------------------------------------------------------- R8c: conectividade

    @Override
    public boolean isConnected() {
        int n = hasVertices.size();
        if (n <= 1) return true;
        Graph g = new Graph(n);
        for (MultiEdge e : hasEdges)
            if (e.getType().isRoutable()) g.addEdge(e.from(), e.to());
        return new CC(g).count() == 1;
    }

    @Override
    public boolean isStronglyConnected() {
        int n = hasVertices.size();
        if (n <= 1) return true;
        Digraph g = new Digraph(n);
        for (MultiEdge e : hasEdges)
            if (e.getType().isRoutable()) g.addEdge(e.from(), e.to());
        return new KosarajuSharirSCC(g).count() == 1;
    }

    @Override
    public List<String> findIsolatedVertices() {
        boolean[] touched = new boolean[hasVertices.size()];
        for (MultiEdge e : hasEdges)
            if (e.getType().isRoutable()) {
                touched[e.from()] = true;
                touched[e.to()] = true;
            }
        List<String> isolated = new ArrayList<>();
        for (int i = 0; i < touched.length; i++)
            if (!touched[i]) isolated.add(vertexIds.get(i));
        return isolated;
    }

    // ---------------------------------------------------------------- R8b: subgrafos

    @Override
    public LabyrinthGraph extractSubgraph(Predicate<Entity> vertexFilter) {
        LabyrinthGraph sub = new LabyrinthGraph();
        for (int i = 0; i < hasVertices.size(); i++)
            if (vertexFilter.test(hasVertices.get(i))) sub.adicionarVertice(vertexIds.get(i), hasVertices.get(i));
        for (MultiEdge e : hasEdges) {
            String a = vertexIds.get(e.from());
            String b = vertexIds.get(e.to());
            if (sub.contains(a) && sub.contains(b))
                sub.adicionarAresta(a, b, e.getType(), e.getDistance(), e.getEnergyCost(),
                        e.getRadiationDangerLevel(), e.getTransitTime(), e.getEdgeTimestamp());
        }
        return sub;
    }

    @Override
    public LabyrinthGraph extractHighHazardSubgraph(double minHazard) {
        return extractSubgraph(e -> e instanceof Room r && r.getHazardIndex() >= minHazard);
    }

    @Override
    public LabyrinthGraph extractRobotSubgraph() {
        return extractSubgraph(e -> e instanceof Robot);
    }

    // ---------------------------------------------------------------- R8d: recomendação

    @Override
    public Optional<PathResult> recommendOptimalRoute(String robotId, double minScientificValue,
                                                      double maxRadiation) {
        if (!contains(robotId)) return Optional.empty();
        int s = entityIdToIndex.get(robotId);
        Entity origin = hasVertices.get(s);
        if (!(origin instanceof Robot)) return Optional.empty();
        Robot robot = (Robot) origin;

        DijkstraSP sp = new DijkstraSP(buildDigraph(WeightType.ENERGY), s);
        PathResult best = null;
        for (int v = 0; v < hasVertices.size(); v++) {
            Entity ent = hasVertices.get(v);
            if (!(ent instanceof Artifact)) continue;
            Artifact a = (Artifact) ent;
            if (a.getCollectedTimestamp() > 0 || a.getScientificValue() < minScientificValue) continue;
            Optional<PathResult> path = toResult(sp, s, v);
            if (path.isEmpty()) continue;
            PathResult p = path.get();
            if (p.totalEnergy() > robot.getBatteryLevel()) continue;
            if (p.totalRadiation() > maxRadiation) continue;
            if (best == null || p.cost() < best.cost()) best = p;
        }
        return Optional.ofNullable(best);
    }

    // ---------------------------------------------------------------- R8e-g: pesquisas temporais

    @Override
    public CollectionStats getArtifactStatsBetweenTimestamps(String sectorId,
                                                             Class<? extends Artifact> category,
                                                             long from, long to) {
        SET<Integer> inSector = null;
        if (sectorId != null) {
            if (!contains(sectorId)) return new CollectionStats(0, 0, 0, 0);
            int sec = entityIdToIndex.get(sectorId);
            inSector = new SET<>();
            for (MultiEdge e : hasEdges)
                if (e.getType() == RelationType.LOCATION && e.from() == sec) inSector.add(e.to());
        }

        SET<Integer> counted = new SET<>();
        int count = 0;
        double weight = 0;
        int science = 0;
        for (MultiEdge e : hasEdges) {
            if (e.getType() != RelationType.COLLECTS) continue;
            long ts = e.getEdgeTimestamp();
            if (ts < from || ts > to) continue;
            Entity ent = hasVertices.get(e.to());
            if (!(ent instanceof Artifact)) continue;
            if (category != null && !category.isInstance(ent)) continue;
            if (inSector != null && !inSector.contains(e.to())) continue;
            if (counted.contains(e.to())) continue;
            counted.add(e.to());
            Artifact a = (Artifact) ent;
            count++;
            weight += a.getWeight();
            science += a.getScientificValue();
        }
        return new CollectionStats(count, weight, science, count == 0 ? 0 : (double) science / count);
    }

    @Override
    public List<Robot> findRobotsThroughHazardousSectors(double minHazard, long from, long to) {
        SET<Integer> seen = new SET<>();
        List<Robot> result = new ArrayList<>();
        for (MultiEdge e : hasEdges) {
            if (e.getType() != RelationType.TRAVERSAL) continue;
            long ts = e.getEdgeTimestamp();
            if (ts < from || ts > to) continue;
            Entity r = hasVertices.get(e.from());
            Entity s = hasVertices.get(e.to());
            if (r instanceof Robot && s instanceof Room && ((Room) s).getHazardIndex() >= minHazard
                    && !seen.contains(e.from())) {
                seen.add(e.from());
                result.add((Robot) r);
            }
        }
        return result;
    }

    @Override
    public List<RobotPair> findRobotsInSameSector(long from, long to) {
        RedBlackBST<Integer, RedBlackBST<Integer, Robot>> bySector = new RedBlackBST<>();
        for (MultiEdge e : hasEdges) {
            if (e.getType() != RelationType.TRAVERSAL) continue;
            long ts = e.getEdgeTimestamp();
            if (ts < from || ts > to) continue;
            Entity r = hasVertices.get(e.from());
            if (!(r instanceof Robot) || !(hasVertices.get(e.to()) instanceof Room)) continue;
            if (!bySector.contains(e.to())) bySector.put(e.to(), new RedBlackBST<>());
            bySector.get(e.to()).put(r.getId(), (Robot) r);
        }
        List<RobotPair> pairs = new ArrayList<>();
        for (int sector : bySector.keys()) {
            RedBlackBST<Integer, Robot> inner = bySector.get(sector);
            List<Robot> robots = new ArrayList<>();
            for (int id : inner.keys()) robots.add(inner.get(id));
            for (int i = 0; i < robots.size(); i++)
                for (int j = i + 1; j < robots.size(); j++)
                    pairs.add(new RobotPair(robots.get(i), robots.get(j), vertexIds.get(sector)));
        }
        return pairs;
    }

    // ---------------------------------------------------------------- R11: serialização binária

    private void writeObject(ObjectOutputStream out) throws IOException {
        out.defaultWriteObject(); // grava hasVertices e vertexIds
        List<MultiEdge> edgesList = new ArrayList<>();
        for (MultiEdge e : hasEdges) {
            edgesList.add(e);
        }
        out.writeObject(edgesList); // grava as arestas como ArrayList (serializável)
    }

    @SuppressWarnings("unchecked")
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject(); // lê hasVertices e vertexIds

        // Reconstrói o mapa ID -> índice da algs4
        entityIdToIndex = new SeparateChainingHashST<>();
        for (int i = 0; i < vertexIds.size(); i++) {
            entityIdToIndex.put(vertexIds.get(i), i);
        }

        // Reconstrói a Queue de arestas da algs4
        hasEdges = new Queue<>();
        List<MultiEdge> edgesList = (List<MultiEdge>) in.readObject();
        for (MultiEdge e : edgesList) {
            hasEdges.enqueue(e);
        }
    }
}