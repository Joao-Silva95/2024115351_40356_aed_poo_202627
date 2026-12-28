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

public class GraphCanvas extends Pane {

    private LabyrinthGraph graph;
    private PathResult highlightedPath;
    private SET<RelationType> visibleRelations = defaultRelationSet();
    private boolean showLabels = true;
    private boolean mazeLayoutMode = true;

    private final SeparateChainingHashST<String, Point2D> positions = new SeparateChainingHashST<>();
    private final SeparateChainingHashST<String, Point2D> savedPositions = new SeparateChainingHashST<>();
    private final SeparateChainingHashST<String, Point2D> savedMazePositions = new SeparateChainingHashST<>();
    private final SeparateChainingHashST<String, Point2D> savedCirclePositions = new SeparateChainingHashST<>();
    private final List<String> drawOrder = new ArrayList<>();

    private String draggingVertex = null;
    private double dragOffsetX;
    private double dragOffsetY;
    private double lastLayoutW = -1;
    private double lastLayoutH = -1;

    private static final double NODE_HIT_RADIUS = 28.0;
    private static final double PARALLEL_OFFSET_STEP = 12.0;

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

    private SeparateChainingHashST<String, Point2D> activeSavedPositions() {
        return mazeLayoutMode ? savedMazePositions : savedCirclePositions;
    }

    public void setMazeLayoutMode(boolean enabled) {
        if (this.mazeLayoutMode == enabled) return;

        copyPositions(positions, activeSavedPositions());
        this.mazeLayoutMode = enabled;

        SeparateChainingHashST<String, Point2D> nextCache = activeSavedPositions();
        clearPositions(positions);
        clearPositions(savedPositions);
        copyPositions(nextCache, positions);
        copyPositions(nextCache, savedPositions);

        lastLayoutW = -1;
        lastLayoutH = -1;
        redraw();
    }

    private void copyPositions(SeparateChainingHashST<String, Point2D> src,
                               SeparateChainingHashST<String, Point2D> dst) {
        for (String key : src.keys()) {
            dst.put(key, src.get(key));
        }
    }

    public boolean isMazeLayoutMode() {
        return mazeLayoutMode;
    }

    public void setGraph(LabyrinthGraph graph) {
        if (this.graph != null && !positions.isEmpty()) {
            copyPositions(positions, activeSavedPositions());
            copyPositions(positions, savedPositions);
        }
        this.graph = graph;
        this.highlightedPath = null;
        clearPositions(positions);
        lastLayoutW = -1;
        lastLayoutH = -1;
        redraw();
    }

    public void resetLayout() {
        clearPositions(positions);
        clearPositions(savedPositions);
        clearPositions(savedMazePositions);
        clearPositions(savedCirclePositions);
        lastLayoutW = -1;
        lastLayoutH = -1;
        redraw();
    }

    public void removeSavedPosition(String vertexId) {
        if (vertexId == null) return;
        if (positions.contains(vertexId)) positions.delete(vertexId);
        if (savedPositions.contains(vertexId)) savedPositions.delete(vertexId);
        if (savedMazePositions.contains(vertexId)) savedMazePositions.delete(vertexId);
        if (savedCirclePositions.contains(vertexId)) savedCirclePositions.delete(vertexId);
    }

    private void clearPositions(SeparateChainingHashST<String, Point2D> table) {
        List<String> keys = new ArrayList<>();
        for (String key : table.keys()) keys.add(key);
        for (String key : keys) table.delete(key);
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

        // 1. Ligacoes / corredores
        SeparateChainingHashST<String, Integer> pairCounts = new SeparateChainingHashST<>();
        SeparateChainingHashST<String, Integer> pairSeen = new SeparateChainingHashST<>();
        for (MultiEdge e : graph.hasEdges) {
            if (!visibleRelations.contains(e.getType())) continue;
            if (!validEdge(e)) continue;
            String a = String.valueOf(graph.hasVertices.get(e.from()).getId());
            String b = String.valueOf(graph.hasVertices.get(e.to()).getId());
            String key = pairKey(a, b);
            pairCounts.put(key, (pairCounts.contains(key) ? pairCounts.get(key) : 0) + 1);
        }

        int edgeIndex = 0;
        for (MultiEdge e : graph.hasEdges) {
            int currentIndex = edgeIndex++;
            if (!visibleRelations.contains(e.getType())) continue;
            if (!validEdge(e)) continue;

            String fromId = String.valueOf(graph.hasVertices.get(e.from()).getId());
            String toId = String.valueOf(graph.hasVertices.get(e.to()).getId());
            if (!positions.contains(fromId) || !positions.contains(toId)) continue;

            Point2D p1 = positions.get(fromId);
            Point2D p2 = positions.get(toId);

            String key = pairKey(fromId, toId);
            int total = pairCounts.contains(key) ? pairCounts.get(key) : 1;
            int idx = pairSeen.contains(key) ? pairSeen.get(key) : 0;
            pairSeen.put(key, idx + 1);

            double offset = (total == 1) ? 0.0 : (idx - (total - 1) / 2.0) * PARALLEL_OFFSET_STEP;
            boolean isHi = pathEdgeIndices.contains(currentIndex);
            Color color = isHi ? Color.web("#ffd166") : edgeColor(e.getType());
            double stroke = isHi ? 3.5 : (e.getType() == RelationType.CORRIDOR ? 3.0 : (e.getType().isRoutable() ? 2.0 : 1.2));

            if (mazeLayoutMode && e.getType() == RelationType.CORRIDOR) {
                drawOrthogonalCorridor(p1, p2, offset, color, stroke, isHi, e);
            } else {
                Point2D[] shifted = offsetSegment(p1, p2, offset);
                Line line = new Line(shifted[0].getX(), shifted[0].getY(), shifted[1].getX(), shifted[1].getY());
                line.setStroke(color);
                line.setStrokeWidth(stroke);
                if (!e.getType().isRoutable()) {
                    line.getStrokeDashArray().addAll(6.0, 5.0);
                }
                getChildren().add(line);
                drawArrowHead(shifted[0], shifted[1], color, isHi ? 10 : 7);

                if (showLabels && isHi) {
                    double mx = (shifted[0].getX() + shifted[1].getX()) / 2.0;
                    double my = (shifted[0].getY() + shifted[1].getY()) / 2.0 - 6;
                    Text label = new Text(mx - 28, my, formatWeights(e));
                    label.setFill(Color.web("#ffd166"));
                    label.setFont(Font.font("System", FontWeight.NORMAL, 10));
                    getChildren().add(label);
                }
            }
        }

        // 2. Salas (caixas no modo labirinto) e entidades
        for (Entity entity : graph.hasVertices) {
            String id = String.valueOf(entity.getId());
            if (!positions.contains(id)) continue;
            Point2D p = positions.get(id);
            drawOrder.add(id);

            boolean isHi = pathVertices.contains(id);
            Shape node = createVertexShape(entity, p, isHi);
            getChildren().add(node);

            if (showLabels) {
                double yOff = (mazeLayoutMode && entity instanceof Room) ? -4 : 30;
                Text label = new Text(p.getX() - (entity instanceof Room ? 42 : 26), p.getY() + yOff,
                        id + ": " + entity.getName());
                label.setFill(isHi ? Color.web("#ffd166") : Color.WHITE);
                label.setFont(Font.font("System", isHi ? FontWeight.BOLD : FontWeight.NORMAL, 11));
                getChildren().add(label);
            }
        }
    }

    private void drawOrthogonalCorridor(Point2D p1, Point2D p2, double offset,
                                        Color color, double stroke, boolean isHi, MultiEdge e) {
        double midX = (p1.getX() + p2.getX()) / 2.0 + offset;
        Point2D c1 = new Point2D(midX, p1.getY());
        Point2D c2 = new Point2D(midX, p2.getY());

        addSegment(p1, c1, color, stroke);
        addSegment(c1, c2, color, stroke);
        addSegment(c2, p2, color, stroke);
        drawArrowHead(c2, p2, color, isHi ? 10 : 7);

        if (showLabels) {
            Text label = new Text(midX - 28, (p1.getY() + p2.getY()) / 2.0 - 6, formatWeights(e));
            label.setFill(isHi ? Color.web("#ffd166") : Color.web("#b8c0d4"));
            label.setFont(Font.font("System", FontWeight.NORMAL, 10));
            getChildren().add(label);
        }
    }

    private void addSegment(Point2D a, Point2D b, Color color, double stroke) {
        Line line = new Line(a.getX(), a.getY(), b.getX(), b.getY());
        line.setStroke(color);
        line.setStrokeWidth(stroke);
        getChildren().add(line);
    }

    private String formatWeights(MultiEdge e) {
        return String.format("d=%.0f e=%.0f r=%.0f",
                e.getDistance(), e.getEnergyCost(), e.getRadiationDangerLevel());
    }

    private boolean validEdge(MultiEdge e) {
        return e.from() >= 0 && e.from() < graph.hasVertices.size()
                && e.to() >= 0 && e.to() < graph.hasVertices.size();
    }

    private void ensurePositions(double w, double h) {
        boolean resized = lastLayoutW < 0 || lastLayoutH < 0
                || Math.abs(w - lastLayoutW) > 2 || Math.abs(h - lastLayoutH) > 2;

        SeparateChainingHashST<String, Point2D> modeCache = activeSavedPositions();

        if (resized) {
            double sx = (lastLayoutW > 0) ? (w / lastLayoutW) : 1.0;
            double sy = (lastLayoutH > 0) ? (h / lastLayoutH) : 1.0;

            if (lastLayoutW > 0 && lastLayoutH > 0) {
                rescaleCache(modeCache, sx, sy);
                rescaleCache(savedPositions, sx, sy);
            }

            SeparateChainingHashST<String, Point2D> temp = new SeparateChainingHashST<>();
            computeLayoutInto(temp, w, h);
            clearPositions(positions);
            for (Entity e : graph.hasVertices) {
                String id = String.valueOf(e.getId());
                if (modeCache.contains(id)) {
                    positions.put(id, modeCache.get(id));
                } else if (savedPositions.contains(id)) {
                    positions.put(id, savedPositions.get(id));
                } else if (temp.contains(id)) {
                    positions.put(id, temp.get(id));
                }
            }
            lastLayoutW = w;
            lastLayoutH = h;
        } else {
            for (Entity e : graph.hasVertices) {
                String id = String.valueOf(e.getId());
                if (modeCache.contains(id)) {
                    positions.put(id, modeCache.get(id));
                }
            }
        }
    }

    private void rescaleCache(SeparateChainingHashST<String, Point2D> cache, double sx, double sy) {
        List<String> keys = new ArrayList<>();
        for (String k : cache.keys()) keys.add(k);
        for (String k : keys) {
            Point2D p = cache.get(k);
            cache.put(k, new Point2D(p.getX() * sx, p.getY() * sy));
        }
    }

    private void computeLayoutInto(SeparateChainingHashST<String, Point2D> target, double w, double h) {
        if (mazeLayoutMode) {
            computeMazeGridLayoutInto(target, w, h);
        } else {
            computeCircleLayoutInto(target, w, h);
        }
    }

    private void computeMazeGridLayoutInto(SeparateChainingHashST<String, Point2D> target, double w, double h) {
        List<Room> rooms = new ArrayList<>();
        List<Entity> others = new ArrayList<>();
        for (Entity e : graph.hasVertices) {
            if (e instanceof Room r) rooms.add(r);
            else others.add(e);
        }

        int cols = Math.max(1, (int) Math.ceil(Math.sqrt(Math.max(1, rooms.size()))));
        int rows = Math.max(1, (int) Math.ceil((double) rooms.size() / cols));
        double marginX = 90;
        double marginY = 80;
        double cellW = Math.max(140, (w - marginX * 2) / cols);
        double cellH = Math.max(110, (h - marginY * 2) / rows);

        for (int i = 0; i < rooms.size(); i++) {
            int r = i / cols;
            int c = i % cols;
            double x = marginX + (c + 0.5) * cellW;
            double y = marginY + (r + 0.5) * cellH;
            target.put(String.valueOf(rooms.get(i).getId()), new Point2D(x, y));
        }

        int fallbackIdx = 0;
        for (Entity ent : others) {
            String id = String.valueOf(ent.getId());
            Point2D anchor = findLocationAnchorIn(target, ent);
            if (anchor != null) {
                double dx = (ent instanceof Robot) ? -42 : 42;
                double dy = 38;
                target.put(id, new Point2D(anchor.getX() + dx, anchor.getY() + dy));
            } else {
                double x = 70 + (fallbackIdx % 4) * 140;
                double y = h - 45;
                target.put(id, new Point2D(x, y));
                fallbackIdx++;
            }
        }
    }

    private Point2D findLocationAnchorIn(SeparateChainingHashST<String, Point2D> target, Entity ent) {
        int targetIdx = -1;
        for (int i = 0; i < graph.hasVertices.size(); i++) {
            if (graph.hasVertices.get(i) == ent) {
                targetIdx = i;
                break;
            }
        }
        if (targetIdx < 0) return null;

        for (MultiEdge e : graph.hasEdges) {
            if (e.getType() == RelationType.LOCATION && e.to() == targetIdx && validEdge(e)) {
                String roomId = String.valueOf(graph.hasVertices.get(e.from()).getId());
                if (target.contains(roomId)) return target.get(roomId);
            }
        }
        return null;
    }

    private void computeCircleLayoutInto(SeparateChainingHashST<String, Point2D> target, double w, double h) {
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

        placeOnCircleInto(target, rooms, cx, cy, rooms.size() <= 1 ? 0 : roomR, -Math.PI / 2);
        placeOnArcInto(target, robots, cx, cy, outerR, Math.PI * 0.65, Math.PI * 1.35);
        placeOnArcInto(target, artifacts, cx, cy, outerR, -Math.PI * 0.35, Math.PI * 0.35);
    }

    private void placeOnCircleInto(SeparateChainingHashST<String, Point2D> target, List<Entity> list,
                                   double cx, double cy, double r, double startAngle) {
        int n = list.size();
        for (int i = 0; i < n; i++) {
            double angle = startAngle + (2 * Math.PI * i) / Math.max(n, 1);
            target.put(String.valueOf(list.get(i).getId()),
                    new Point2D(cx + r * Math.cos(angle), cy + r * Math.sin(angle)));
        }
    }

    private void placeOnArcInto(SeparateChainingHashST<String, Point2D> target, List<Entity> list,
                                double cx, double cy, double r, double start, double end) {
        int n = list.size();
        if (n == 0) return;
        for (int i = 0; i < n; i++) {
            double t = (n == 1) ? 0.5 : (double) i / (n - 1);
            double angle = start + t * (end - start);
            target.put(String.valueOf(list.get(i).getId()),
                    new Point2D(cx + r * Math.cos(angle), cy + r * Math.sin(angle)));
        }
    }

    private Shape createVertexShape(Entity entity, Point2D p, boolean highlighted) {
        Shape shape;
        if (entity instanceof Room r) {
            if (mazeLayoutMode) {
                Rectangle box = new Rectangle(p.getX() - 56, p.getY() - 28, 112, 56);
                box.setArcWidth(10);
                box.setArcHeight(10);
                double h = r.getHazardIndex();
                box.setFill(h >= 7 ? Color.web("#5c1d24") : (h >= 4 ? Color.web("#5c3b1e") : Color.web("#1b433e")));
                shape = box;
            } else {
                Circle c = new Circle(p.getX(), p.getY(), 18);
                double h = r.getHazardIndex();
                c.setFill(h >= 7 ? Color.web("#e63946") : (h >= 4 ? Color.web("#f4a261") : Color.web("#2a9d8f")));
                shape = c;
            }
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

    private String pairKey(String a, String b) {
        return (a.compareTo(b) <= 0) ? (a + "|" + b) : (b + "|" + a);
    }

    private Point2D[] offsetSegment(Point2D p1, Point2D p2, double offset) {
        if (Math.abs(offset) < 0.001) return new Point2D[]{p1, p2};
        double dx = p2.getX() - p1.getX();
        double dy = p2.getY() - p1.getY();
        double len = Math.hypot(dx, dy);
        if (len < 1) return new Point2D[]{p1, p2};
        double nx = -dy / len;
        double ny = dx / len;
        return new Point2D[]{
                new Point2D(p1.getX() + nx * offset, p1.getY() + ny * offset),
                new Point2D(p2.getX() + nx * offset, p2.getY() + ny * offset)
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
            activeSavedPositions().put(draggingVertex, updated);

            redraw();
            e.consume();
        });

        setOnMouseReleased(e -> {
            if (draggingVertex != null && positions.contains(draggingVertex)) {
                Point2D finalPos = positions.get(draggingVertex);
                savedPositions.put(draggingVertex, finalPos);
                activeSavedPositions().put(draggingVertex, finalPos);
            }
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
            if (p != null && p.distance(x, y) <= NODE_HIT_RADIUS + 20) {
                return vertexId;
            }
        }
        return null;
    }
}