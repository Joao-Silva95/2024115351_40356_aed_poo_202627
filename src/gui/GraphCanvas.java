package gui;

import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Robot;
import domain.Common.Room;
import graph.Enums.RelationType;
import graph.Model.LabyrinthGraph;
import graph.Model.MultiEdge;
import graph.Results.PathResult;
import javafx.geometry.Point2D;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Painel JavaFX para desenhar o {@link LabyrinthGraph} e destacar caminhos/subgrafos (R9b/c).
 */
public class GraphCanvas extends Pane {

    private LabyrinthGraph graph;
    private PathResult highlightedPath;
    private Set<RelationType> visibleRelations = new HashSet<>(Set.of(RelationType.values()));
    private boolean showLabels = true;
    private final Map<String, Point2D> positions = new HashMap<>();

    public GraphCanvas() {
        setMinSize(600, 420);
        setStyle("-fx-background-color: #181a20; -fx-border-color: #303440; -fx-border-width: 1;");
        widthProperty().addListener((obs, o, n) -> redraw());
        heightProperty().addListener((obs, o, n) -> redraw());
    }

    public void setGraph(LabyrinthGraph graph) {
        this.graph = graph;
        this.highlightedPath = null;
        redraw();
    }

    public void setHighlightedPath(PathResult path) {
        this.highlightedPath = path;
        redraw();
    }

    public void setVisibleRelations(Set<RelationType> relations) {
        this.visibleRelations = new HashSet<>(relations);
        redraw();
    }

    public void setShowLabels(boolean showLabels) {
        this.showLabels = showLabels;
        redraw();
    }

    public void redraw() {
        getChildren().clear();
        positions.clear();

        if (graph == null || graph.hasVertices.isEmpty()) {
            Text empty = new Text(24, 36, "Grafo vazio.");
            empty.setFill(Color.LIGHTGRAY);
            getChildren().add(empty);
            return;
        }

        double w = Math.max(getWidth(), 640);
        double h = Math.max(getHeight(), 440);
        computeLayout(w, h);

        Set<MultiEdge> pathEdges = new HashSet<>();
        Set<String> pathVertices = new HashSet<>();
        if (highlightedPath != null) {
            pathEdges.addAll(highlightedPath.edges());
            pathVertices.addAll(highlightedPath.vertices());
        }

        // 1. Arestas
        for (MultiEdge e : graph.hasEdges) {
            if (!visibleRelations.contains(e.getType())) continue;
            Entity fromEnt = graph.hasVertices.get(e.from());
            Entity toEnt = graph.hasVertices.get(e.to());
            String fromId = String.valueOf(fromEnt.getId());
            String toId = String.valueOf(toEnt.getId());
            Point2D p1 = positions.get(fromId);
            Point2D p2 = positions.get(toId);
            if (p1 == null || p2 == null) continue;

            boolean isHi = pathEdges.contains(e);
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
            Point2D p = positions.get(id);
            if (p == null) continue;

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

    /**
     * Organiza salas no círculo central, robôs em arco superior/esquerdo e artefactos no exterior.
     */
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
}