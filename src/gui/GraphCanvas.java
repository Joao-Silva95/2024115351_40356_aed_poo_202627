package gui;

import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Robot;
import domain.Common.Room;
import edu.princeton.cs.algs4.SET;
import edu.princeton.cs.algs4.SeparateChainingHashST;
import graph.Enums.RelationType;
import graph.Model.LabyrinthGraph;
import graph.Model.MultiEdge;
import graph.Results.PathResult;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Painel JavaFX para desenhar o {@link LabyrinthGraph} e destacar caminhos/subgrafos (R9b/c).
 * Usa estruturas auxiliares do algs4 (SeparateChainingHashST e SET) para coerência com o núcleo.
 */
public class GraphCanvas extends Pane {

    private LabyrinthGraph graph;
    private PathResult highlightedPath;
    private SET<RelationType> visibleRelations = defaultRelationSet();
    private boolean showLabels = true;
    private final SeparateChainingHashST<String, Point2D> positions = new SeparateChainingHashST<>();
    private final List<String> drawOrder = new ArrayList<>();
    private String draggingVertex = null;
    private double dragOffsetX;
    private double dragOffsetY;
    private double lastLayoutW = -1;
    private double lastLayoutH = -1;
    private static final double NODE_HIT_RADIUS = 24.0;
    private final SeparateChainingHashST<String, Point2D> savedPositions = new SeparateChainingHashST<>();

    public GraphCanvas() {
        setMinSize(600, 420);
        setStyle("-fx-background-color: #181a20; -fx-border-color: #303440; -fx-border-width: 1;");
        widthProperty().addListener((obs, o, n) -> redraw());
        heightProperty().addListener((obs, o, n) -> redraw());
        initDragHandlers();
    }

    private static SET<RelationType> defaultRelationSet() {
        SET<RelationType> set = new SET<>();
        for (RelationType rt : RelationType.values()) set.add(rt);
        return set;
    }

    public void setGraph(LabyrinthGraph graph) {
        this.graph = graph;
        this.highlightedPath = null;
        clearCurrentPositions();
        lastLayoutW = -1;
        lastLayoutH = -1;
        redraw();
    }

    public void resetLayout() {
        clearCurrentPositions();
        clearSavedPositions();
        lastLayoutW = -1;
        lastLayoutH = -1;
        redraw();
    }

    private void clearCurrentPositions() {
        List<String> keys = new ArrayList<>();
        for (String key : positions.keys()) keys.add(key);
        for (String key : keys) positions.delete(key);
    }

    private void clearSavedPositions() {
        List<String> keys = new ArrayList<>();
        for (String key : savedPositions.keys()) keys.add(key);
        for (String key : keys) savedPositions.delete(key);
    }

    public void setHighlightedPath(PathResult path) {
        this.highlightedPath = path;
        redraw();
    }

    public void setVisibleRelations(SET<RelationType> relations) {
        SET<RelationType> copy = new SET<>();
        if (relations != null) {
            for (RelationType rt : relations) copy.add(rt);
        }
        this.visibleRelations = copy;
        redraw();
    }

    public void setShowLabels(boolean showLabels) {
        this.showLabels = showLabels;
        redraw();
    }

    public void redraw() {
        getChildren().clear();
        drawOrder.clear();

        if (graph == null || graph.hasVertices.isEmpty()) {
            Text empty = new Text(24, 36, "Grafo vazio.");
            empty.setFill(Color.LIGHTGRAY);
            getChildren().add(empty);
            return;
        }

        double w = Math.max(getWidth(), 640);
        double h = Math.max(getHeight(), 440);
        ensurePositions(w, h);

        SET<Integer> pathEdgeIndices = new SET<>();
        SET<String> pathVertices = new SET<>();
        if (highlightedPath != null) {
            for (String vertex : highlightedPath.vertices()) pathVertices.add(vertex);
            for (MultiEdge target : highlightedPath.edges()) {
                int idx = 0;
                for (MultiEdge candidate : graph.hasEdges) {
                    if (candidate == target) {
                        pathEdgeIndices.add(idx);
                        break;
                    }
                    idx++;
                }
            }
        }

        // 1. Arestas
        int edgeIndex = 0;
        for (MultiEdge e : graph.hasEdges) {
            int currentIndex = edgeIndex++;
            if (!visibleRelations.contains(e.getType())) continue;
            Entity fromEnt = graph.hasVertices.get(e.from());
            Entity toEnt = graph.hasVertices.get(e.to());
            String fromId = String.valueOf(fromEnt.getId());
            String toId = String.valueOf(toEnt.getId());
            if (!positions.contains(fromId) || !positions.contains(toId)) continue;
            Point2D p1 = positions.get(fromId);
            Point2D p2 = positions.get(toId);

            boolean isHi = pathEdgeIndices.contains(currentIndex);
            Color color = isHi ? Color.web("#ffd166") : edgeColor(e.getType());
            double stroke = isHi ? 3.5 : (e.getType().isRoutable() ? 2.0 : 1.2);

            Line line = new Line(p1.getX(), p1.getY(), p2.getX(), p2.getY());
            line.setStroke(color);
            line.setStrokeWidth(stroke);
            if (!e.getType().isRoutable()) {
                line.getStrokeDashArray().addAll(6.0, 5.0);
            }
            getChildren().add(line);

            drawArrowHead(p1, p2, color, isHi ? 10 : 7);

            if (showLabels && (isHi || e.getType() == RelationType.CORRIDOR)) {
                double mx = (p1.getX() + p2.getX()) / 2.0;
                double my = (p1.getY() + p2.getY()) / 2.0 - 6;
                String txt = String.format("d=%.0f e=%.0f r=%.0f",
                        e.getDistance(), e.getEnergyCost(), e.getRadiationDangerLevel());
                Text label = new Text(mx - 28, my, txt);
                label.setFill(isHi ? Color.web("#ffd166") : Color.web("#b8c0d4"));
                label.setFont(Font.font("System", FontWeight.NORMAL, 10));
                getChildren().add(label);
            }
        }

        // 2. Vértices
        for (Entity entity : graph.hasVertices) {
            String id = String.valueOf(entity.getId());
            if (!positions.contains(id)) continue;
            Point2D p = positions.get(id);
            drawOrder.add(id);

            boolean isHi = pathVertices.contains(id);
            Shape node = createVertexShape(entity, p, isHi);
            getChildren().add(node);

            if (showLabels) {
                Text label = new Text(p.getX() - 26, p.getY() + 30, id + ": " + entity.getName());
                label.setFill(isHi ? Color.web("#ffd166") : Color.WHITE);
                label.setFont(Font.font("System", isHi ? FontWeight.BOLD : FontWeight.NORMAL, 11));
                getChildren().add(label);
            }
        }
    }

    private void ensurePositions(double w, double h) {
        boolean firstOrResized = lastLayoutW < 0 || lastLayoutH < 0
                || Math.abs(w - lastLayoutW) > 2 || Math.abs(h - lastLayoutH) > 2;

        if (!firstOrResized) {
            // Apenas garante posições para vértices novos (ex.: após inserir entidade)
            double cx = w / 2.0;
            double cy = h / 2.0;
            int idx = 0;
            for (Entity e : graph.hasVertices) {
                String id = String.valueOf(e.getId());
                if (!positions.contains(id)) {
                    double angle = (2 * Math.PI * idx) / Math.max(1, graph.hasVertices.size());
                    positions.put(id, new Point2D(cx + 120 * Math.cos(angle), cy + 120 * Math.sin(angle)));
                }
                idx++;
            }
            return;
        }

        SeparateChainingHashST<String, Point2D> previous = new SeparateChainingHashST<>();
        for (String key : positions.keys()) {
            previous.put(key, positions.get(key));
        }

        computeLayout(w, h);

        if (lastLayoutW > 0 && lastLayoutH > 0) {
            double sx = w / lastLayoutW;
            double sy = h / lastLayoutH;
            for (String key : previous.keys()) {
                if (positions.contains(key)) {
                    Point2D oldP = previous.get(key);
                    positions.put(key, new Point2D(oldP.getX() * sx, oldP.getY() * sy));
                }
            }
        }

        for (String id : savedPositions.keys()) {
            if (positions.contains(id)) {
                positions.put(id, savedPositions.get(id));
            }
        }
        lastLayoutW = w;
        lastLayoutH = h;
    }

    private void computeLayout(double w, double h) {
        List<Entity> rooms = new ArrayList<>();
        List<Entity> robots = new ArrayList<>();
        List<Entity> artifacts = new ArrayList<>();
        for (Entity e : graph.hasVertices) {
            if (e instanceof Room) rooms.add(e);
            else if (e instanceof Robot) robots.add(e);
            else artifacts.add(e);
        }

        double cx = w / 2.0;
        double cy = h / 2.0;
        double roomR = Math.min(w, h) * 0.22;
        double outerR = Math.min(w, h) * 0.40;

        placeOnCircle(rooms, cx, cy, rooms.size() <= 1 ? 0 : roomR, -Math.PI / 2);
        placeOnArc(robots, cx, cy, outerR, Math.PI * 0.65, Math.PI * 1.35);
        placeOnArc(artifacts, cx, cy, outerR, -Math.PI * 0.35, Math.PI * 0.35);
    }

    private void placeOnCircle(List<Entity> list, double cx, double cy, double r, double startAngle) {
        int n = list.size();
        for (int i = 0; i < n; i++) {
            double angle = startAngle + (2 * Math.PI * i) / Math.max(n, 1);
            positions.put(String.valueOf(list.get(i).getId()),
                    new Point2D(cx + r * Math.cos(angle), cy + r * Math.sin(angle)));
        }
    }

    private void placeOnArc(List<Entity> list, double cx, double cy, double r, double start, double end) {
        int n = list.size();
        if (n == 0) return;
        for (int i = 0; i < n; i++) {
            double t = (n == 1) ? 0.5 : (double) i / (n - 1);
            double angle = start + t * (end - start);
            positions.put(String.valueOf(list.get(i).getId()),
                    new Point2D(cx + r * Math.cos(angle), cy + r * Math.sin(angle)));
        }
    }

    private Shape createVertexShape(Entity entity, Point2D p, boolean highlighted) {
        Shape shape;
        if (entity instanceof Room r) {
            Circle c = new Circle(p.getX(), p.getY(), 18);
            double h = r.getHazardIndex();
            c.setFill(h >= 7 ? Color.web("#e63946") : (h >= 4 ? Color.web("#f4a261") : Color.web("#2a9d8f")));
            shape = c;
        } else if (entity instanceof Robot) {
            Rectangle rect = new Rectangle(p.getX() - 14, p.getY() - 14, 28, 28);
            rect.setArcWidth(6);
            rect.setArcHeight(6);
            rect.setFill(Color.web("#457b9d"));
            shape = rect;
        } else if (entity instanceof Artifact) {
            double x = p.getX(), y = p.getY(), s = 16;
            Polygon diamond = new Polygon(x, y - s, x + s, y, x, y + s, x - s, y);
            diamond.setFill(Color.web("#9b5de5"));
            shape = diamond;
        } else {
            shape = new Circle(p.getX(), p.getY(), 14, Color.GRAY);
        }

        shape.setStroke(highlighted ? Color.web("#ffd166") : Color.WHITE);
        shape.setStrokeWidth(highlighted ? 3.5 : 1.5);
        return shape;
    }

    private void drawArrowHead(Point2D from, Point2D to, Color color, double size) {
        double dx = to.getX() - from.getX();
        double dy = to.getY() - from.getY();
        double len = Math.hypot(dx, dy);
        if (len < 1) return;
        double ux = dx / len, uy = dy / len;
        double tipX = to.getX() - ux * 20;
        double tipY = to.getY() - uy * 20;
        double baseX = tipX - ux * size;
        double baseY = tipY - uy * size;
        double px = -uy * (size * 0.55);
        double py = ux * (size * 0.55);
        Polygon arrow = new Polygon(tipX, tipY, baseX + px, baseY + py, baseX - px, baseY - py);
        arrow.setFill(color);
        getChildren().add(arrow);
    }

    private Color edgeColor(RelationType type) {
        return switch (type) {
            case CORRIDOR -> Color.web("#8d99ae");
            case LOCATION -> Color.web("#06d6a0");
            case TRAVERSAL -> Color.web("#ef476f");
            case COLLECTS -> Color.web("#c77dff");
            case MAINTENANCE -> Color.web("#118ab2");
            case COMMUNICATION -> Color.web("#4cc9f0");
        };
    }

    private void initDragHandlers() {
        setOnMousePressed(e -> {
            if (graph == null) return;
            String hit = findVertexAt(e.getX(), e.getY());
            if (hit != null) {
                draggingVertex = hit;
                Point2D pos = positions.get(hit);
                dragOffsetX = e.getX() - pos.getX();
                dragOffsetY = e.getY() - pos.getY();
                setCursor(Cursor.CLOSED_HAND);
                e.consume();
            }
        });

        setOnMouseDragged(e -> {
            if (draggingVertex == null) return;
            double minX = NODE_HIT_RADIUS;
            double maxX = Math.max(minX, getWidth() - NODE_HIT_RADIUS);
            double minY = NODE_HIT_RADIUS;
            double maxY = Math.max(minY, getHeight() - NODE_HIT_RADIUS);

            double nx = Math.max(minX, Math.min(maxX, e.getX() - dragOffsetX));
            double ny = Math.max(minY, Math.min(maxY, e.getY() - dragOffsetY));

            Point2D updated = new Point2D(nx, ny);
            positions.put(draggingVertex, updated);
            savedPositions.put(draggingVertex, updated);

            redraw();
            e.consume();
        });

        setOnMouseReleased(e -> {
            draggingVertex = null;
            setCursor(Cursor.DEFAULT);
        });

        setOnMouseExited(e -> {
            if (draggingVertex == null) setCursor(Cursor.DEFAULT);
        });
    }

    private String findVertexAt(double x, double y) {
        for (int i = drawOrder.size() - 1; i >= 0; i--) {
            String vertexId = drawOrder.get(i);
            Point2D p = positions.get(vertexId);
            if (p != null && p.distance(x, y) <= NODE_HIT_RADIUS) {
                return vertexId;
            }
        }
        for (String vertexId : positions.keys()) {
            Point2D p = positions.get(vertexId);
            if (p != null && p.distance(x, y) <= NODE_HIT_RADIUS) {
                return vertexId;
            }
        }
        return null;
    }
    public void removeSavedPosition(String vertexId) {
        if (vertexId == null) return;
        if (positions.contains(vertexId)) positions.delete(vertexId);
        if (savedPositions.contains(vertexId)) savedPositions.delete(vertexId);
    }
}