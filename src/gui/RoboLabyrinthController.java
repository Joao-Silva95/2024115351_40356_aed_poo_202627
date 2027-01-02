package gui;

import domain.Artifacts.EnergyCrystal;
import domain.Artifacts.RadioactiveMaterial;
import domain.Artifacts.TechRelic;
import domain.Common.Artifact;
import domain.Common.Entity;
import domain.Common.Robot;
import domain.Common.Room;
import domain.Robots.CarrierRobot;
import domain.Robots.ExplorerRobot;
import edu.princeton.cs.algs4.SET;
import edu.princeton.cs.algs4.SeparateChainingHashST;
import graph.Enums.RelationType;
import graph.Enums.WeightType;
import graph.Model.LabyrinthGraph;
import graph.Results.CollectionStats;
import graph.Results.PathResult;
import graph.Results.RobotPair;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.control.DatePicker;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import repository.DatabaseManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class RoboLabyrinthController {

    @FXML private TextField tfSearch;
    @FXML private ComboBox<String> cbBst;
    @FXML private TextField tfMin;
    @FXML private TextField tfMax;
    @FXML private ListView<Entity> entityListView;

    @FXML private ComboBox<String> cbType;
    @FXML private TextField tfName;
    @FXML private TextField tfA;
    @FXML private TextField tfB;
    @FXML private TextField tfC;

    @FXML private BorderPane graphTabPane;
    @FXML private HBox relationFiltersBox;
    @FXML private CheckBox cbLabels;
    @FXML private ToggleButton tbMazeLayout;

    @FXML private ComboBox<String> cbOrigin;
    @FXML private ComboBox<String> cbDest;
    @FXML private ComboBox<WeightType> cbWeight;
    @FXML private ComboBox<String> cbRecoRobot;
    @FXML private TextField tfMinSci;
    @FXML private TextField tfMaxRad;
    @FXML private TextArea resultsArea;

    @FXML private TextField tfFromTime;
    @FXML private TextField tfToTime;
    @FXML private TextField tfHazardThreshold;

    @FXML private ComboBox<String> cbAdvancedMode;
    @FXML private ComboBox<String> cbSubType;
    @FXML private TextField tfFilterText;
    @FXML private TextField tfAdvMin;
    @FXML private TextField tfAdvMax;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private TextField tfArtMinDanger;
    @FXML private TextField tfArtMaxDanger;
    @FXML private TextField tfArtMinScience;
    @FXML private ComboBox<String> cbEdgeFrom;
    @FXML private ComboBox<String> cbEdgeTo;
    @FXML private ComboBox<RelationType> cbRelationType;
    @FXML private TextField tfEdgeDist;
    @FXML private TextField tfEdgeEnergy;
    @FXML private TextField tfEdgeRad;
    @FXML private TextField tfEdgeTime;
    @FXML private TextField tfEdgeTs;

    private DatabaseManager db;
    private LabyrinthGraph graph;
    private final GraphCanvas graphCanvas = new GraphCanvas();
    private final ObservableList<Entity> entityItems = FXCollections.observableArrayList();
    private final SeparateChainingHashST<RelationType, CheckBox> relChecks = new SeparateChainingHashST<>();

    @FXML
    public void initialize() {
        db = new DatabaseManager("gui_archive.txt");
        DemoData.populate(db);
        graph = DemoData.buildScenario(db);

        db.addRemovalListener(id -> {
            String vertexId = String.valueOf(id);
            graph.removerVertice(vertexId);
            graphCanvas.removeSavedPosition(vertexId);
        });

        if (cbAdvancedMode != null) {
            cbAdvancedMode.setItems(FXCollections.observableArrayList(
                    "Robôs (R3a/b)",
                    "Artefactos (R3c/d)",
                    "Salas (R3e/f)",
                    "Recolhidos por Timestamp (R3g)"
            ));
            cbAdvancedMode.setOnAction(e -> syncAdvancedControls());
            cbAdvancedMode.getSelectionModel().selectFirst();
        }

        syncAdvancedControls();

        if (cbSubType != null) {
            cbSubType.setItems(FXCollections.observableArrayList(
                    "Todos",
                    "ExplorerRobot", "CarrierRobot",
                    "EnergyCrystal", "RadioactiveMaterial", "TechRelic"
            ));
            cbSubType.getSelectionModel().selectFirst();
        }

        entityListView.setItems(entityItems);
        graphTabPane.setCenter(graphCanvas);

        cbBst.setItems(FXCollections.observableArrayList(
                "Bateria (Robôs)", "Valor Científico (Artefactos)", "Índice de Perigo (Salas)"));
        cbBst.getSelectionModel().selectFirst();

        cbType.setItems(FXCollections.observableArrayList(
                "ExplorerRobot", "CarrierRobot", "Room", "EnergyCrystal", "RadioactiveMaterial", "TechRelic"));
        cbType.getSelectionModel().selectFirst();

        cbWeight.setItems(FXCollections.observableArrayList(WeightType.values()));
        cbWeight.getSelectionModel().select(WeightType.ENERGY);

        if (tfFromTime != null) tfFromTime.setText("0");
        if (tfToTime != null) tfToTime.setText("5000");
        if (tfHazardThreshold != null) tfHazardThreshold.setText("5.0");

        for (RelationType rt : RelationType.values()) {
            CheckBox cb = new CheckBox(rt.name());
            cb.setSelected(true);
            cb.setOnAction(e -> {
                SET<RelationType> active = new SET<>();
                for (RelationType k : RelationType.values()) {
                    if (relChecks.get(k).isSelected()) active.add(k);
                }
                graphCanvas.setVisibleRelations(active);
            });
            relChecks.put(rt, cb);
            relationFiltersBox.getChildren().add(relationFiltersBox.getChildren().size() - 1, cb);
        }
        if (cbRelationType != null) {
            cbRelationType.setItems(FXCollections.observableArrayList(RelationType.values()));
            cbRelationType.getSelectionModel().select(RelationType.CORRIDOR);
        }
        syncMazeToggleText();
        refreshAll();
    }

    @FXML private void onSearchSubstring() {
        entityItems.setAll(db.searchBySubstring(tfSearch.getText()));
    }

    @FXML private void onListAll() {
        entityItems.setAll(db.listAllEntities());
    }

    @FXML private void onValidateConsistency() {
        List<String> problems = db.validateConsistency();
        if (problems.isEmpty()) showAlert("Consistência OK", "Sem problemas entre as ST e as BST.");
        else showAlert("Problemas detetados", String.join("\n", problems));
    }

    @FXML private void onFilterBst() {
        try {
            double lo = Double.parseDouble(tfMin.getText().trim());
            double hi = Double.parseDouble(tfMax.getText().trim());
            String mode = cbBst.getValue();
            if (mode.startsWith("Bateria")) entityItems.setAll(db.searchRobotsByBatteryRange(lo, hi));
            else if (mode.startsWith("Valor")) entityItems.setAll(db.searchArtifactsByScientificValue(lo, hi));
            else entityItems.setAll(db.searchRoomsByHazardIndex(lo, hi));
        } catch (Exception ex) {
            showAlert("Erro", "Indica limites numéricos válidos para a pesquisa BST.");
        }
    }

    @FXML private void onInsertEntity() {
        try {
            Entity created = createEntity(cbType.getValue(), tfName.getText(), tfA.getText(), tfB.getText(), tfC.getText());
            int id = db.insertEntity(created);
            graph.adicionarVertice(String.valueOf(id), created);
            refreshAll();
            showAlert("Sucesso", "Entidade inserida com ID " + id + ".");
        } catch (Exception ex) {
            showAlert("Erro ao inserir", ex.getMessage());
        }
    }

    @FXML
    private void onRemoveSelected() {
        Entity sel = entityListView.getSelectionModel().getSelectedItem();
        if (sel == null) return;

        db.removeEntity(sel.getId());
        refreshAll();
    }

    @FXML private void onToggleLabels() {
        graphCanvas.setShowLabels(cbLabels.isSelected());
    }

    @FXML private void onToggleMazeLayout() {
        boolean enabled = tbMazeLayout != null ? tbMazeLayout.isSelected() : !graphCanvas.isMazeLayoutMode();
        graphCanvas.setMazeLayoutMode(enabled);
        syncMazeToggleText();
    }

    @FXML private void onResetLayout() {
        graphCanvas.resetLayout();
    }

    private void syncMazeToggleText() {
        if (tbMazeLayout == null) return;
        boolean maze = graphCanvas.isMazeLayoutMode();
        tbMazeLayout.setSelected(maze);
        tbMazeLayout.setText(maze ? "Modo: Labirinto" : "Modo: Círculo");
    }

    @FXML private void onShowFullGraph() {
        graphCanvas.setGraph(graph);
    }

    @FXML private void onShowHazardSubgraph() {
        try {
            graphCanvas.setGraph(graph.extractHighHazardSubgraph(getHazardThreshold()));
        } catch (NumberFormatException ex) {
            showAlert("Erro", "Indica um limiar de perigo numérico válido.");
        }
    }

    @FXML private void onShowRobotSubgraph() {
        graphCanvas.setGraph(graph.extractRobotSubgraph());
    }

    @FXML private void onCheckConnectivity() {
        showAlert("Conectividade",
                "Conexo (fraco): " + graph.isConnected() +
                        "\nFortemente conexo: " + graph.isStronglyConnected() +
                        "\nIsolados: " + graph.findIsolatedVertices());
    }

    @FXML private void onShortestPath() {
        String from = cbOrigin.getValue();
        String to = cbDest.getValue();
        WeightType wt = cbWeight.getValue();
        Optional<PathResult> res = graph.getShortestPath(from, to, wt);
        if (res.isEmpty()) {
            resultsArea.setText("Sem caminho de " + from + " para " + to + " (" + wt + ").");
            graphCanvas.setHighlightedPath(null);
        } else {
            PathResult p = res.get();
            graphCanvas.setHighlightedPath(p);
            resultsArea.setText(formatPath("Caminho mais curto (" + wt + ")", p));
        }
    }

    @FXML private void onRecommendRoute() {
        try {
            String rid = cbRecoRobot.getValue();
            double minSci = Double.parseDouble(tfMinSci.getText().trim());
            double maxRad = Double.parseDouble(tfMaxRad.getText().trim());
            Optional<PathResult> res = graph.recommendOptimalRoute(rid, minSci, maxRad);
            if (res.isEmpty()) {
                resultsArea.setText("Nenhuma rota viável para o robô " + rid + ".");
                graphCanvas.setHighlightedPath(null);
            } else {
                graphCanvas.setHighlightedPath(res.get());
                resultsArea.setText(formatPath("Rota recomendada para " + rid, res.get()));
            }
        } catch (Exception ex) {
            showAlert("Erro", "Verifica os valores numéricos de valor científico e radiação.");
        }
    }

    @FXML private void onStats() {
        try {
            long[] w = getTimeWindow();
            CollectionStats s = graph.getArtifactStatsBetweenTimestamps(null, null, w[0], w[1]);
            resultsArea.setText(String.format(
                    "Estatísticas de recolha (%d a %d ms):\n  Recolhas: %d\n  Peso total: %.2f kg\n  Valor científico total: %d\n  Média científica: %.2f",
                    w[0], w[1], s.count(), s.totalWeight(), s.totalScientificValue(), s.averageScientificValue()));
        } catch (NumberFormatException ex) {
            showAlert("Erro", "Indica timestamps numéricos válidos.");
        }
    }

    @FXML private void onHazardRobots() {
        try {
            long[] w = getTimeWindow();
            double threshold = getHazardThreshold();
            List<Robot> list = graph.findRobotsThroughHazardousSectors(threshold, w[0], w[1]);
            resultsArea.setText(String.format("Robôs que atravessaram setores com perigo >= %.1f (%d..%d):\n%s",
                    threshold, w[0], w[1], list));
        } catch (NumberFormatException ex) {
            showAlert("Erro", "Indica limiar e timestamps numéricos válidos.");
        }
    }

    @FXML private void onSameSectorPairs() {
        try {
            long[] w = getTimeWindow();
            List<RobotPair> pairs = graph.findRobotsInSameSector(w[0], w[1]);
            StringBuilder sb = new StringBuilder(String.format("Pares de robôs no mesmo setor (%d..%d):\n", w[0], w[1]));
            for (RobotPair pair : pairs) {
                sb.append("  Setor ").append(pair.sector()).append(": ")
                        .append(pair.first().getName()).append(" <-> ").append(pair.second().getName()).append("\n");
            }
            resultsArea.setText(sb.toString());
        } catch (NumberFormatException ex) {
            showAlert("Erro", "Indica timestamps numéricos válidos.");
        }
    }

    @FXML
    private void onAdvancedSearch() {
        try {
            String mode = cbAdvancedMode.getValue();
            String sub = cbSubType.getValue();
            String txt = blankToNull(tfFilterText.getText());
            Double min = parseOptionalDouble(tfAdvMin.getText());
            Double max = parseOptionalDouble(tfAdvMax.getText());
            LocalDate fromDate = dpFromDate.getValue();
            LocalDate toDate = dpToDate.getValue();

            if (mode.startsWith("Robôs")) {
                Class<? extends Robot> type = switch (sub) {
                    case "ExplorerRobot" -> ExplorerRobot.class;
                    case "CarrierRobot" -> CarrierRobot.class;
                    default -> null;
                };
                entityItems.setAll(db.searchRobots(type, min, max, fromDate, toDate, txt));
            } else if (mode.startsWith("Artefactos")) {
                Class<? extends Artifact> type = switch (sub) {
                    case "EnergyCrystal" -> EnergyCrystal.class;
                    case "RadioactiveMaterial" -> RadioactiveMaterial.class;
                    case "TechRelic" -> TechRelic.class;
                    default -> null;
                };
                Integer minDanger = parseOptionalInt(tfArtMinDanger.getText());
                Integer maxDanger = parseOptionalInt(tfArtMaxDanger.getText());
                Integer minSci = parseOptionalInt(tfArtMinScience.getText());
                entityItems.setAll(db.searchArtifacts(type, min, max, minDanger, maxDanger, minSci, txt));
            } else if (mode.startsWith("Salas")) {
                entityItems.setAll(db.searchRooms(
                        txt,        // zoneType (ex.: STORAGE)
                        null,       // minSecurity
                        null,       // maxSecurity
                        fromDate,   // fromDetected
                        toDate,     // toDetected
                        min,        // minHazard (Double)
                        max,        // maxHazard (Double)
                        null        // codeSubstring (ou txt, se preferires filtrar por código)
                ));
            } else {
                Class<? extends Artifact> type = switch (sub) {
                    case "EnergyCrystal" -> EnergyCrystal.class;
                    case "RadioactiveMaterial" -> RadioactiveMaterial.class;
                    case "TechRelic" -> TechRelic.class;
                    default -> null;
                };
                Long fromTs = parseOptionalLong(tfAdvMin.getText());
                Long toTs = parseOptionalLong(tfAdvMax.getText());
                entityItems.setAll(db.searchCollectedArtifacts(type, fromTs, toTs));
            }
        } catch (NumberFormatException ex) {
            showAlert("Erro", "Verifica os valores numéricos dos filtros combinados.");
        }
    }

    @FXML
    private void onClearAdvancedFilters() {
        tfFilterText.clear();
        tfAdvMin.clear();
        tfAdvMax.clear();
        dpFromDate.setValue(null);
        dpToDate.setValue(null);
        tfArtMinDanger.clear();
        tfArtMaxDanger.clear();
        tfArtMinScience.clear();
        syncAdvancedControls();
        entityItems.setAll(db.listAllEntities());
    }
    @FXML
    private void onEditSelected() {
        Entity sel = entityListView.getSelectionModel().getSelectedItem();
        if (sel == null) {
            showAlert("Aviso", "Seleciona uma entidade na lista.");
            return;
        }

        try {
            if (sel instanceof Robot r) {
                Dialog<ButtonType> dialog = buildEditDialog("Editar Robô #" + r.getId());
                GridPane grid = (GridPane) dialog.getDialogPane().getContent();

                TextField tfEditName = addField(grid, 0, "Nome:", r.getName());
                TextField tfBattery = addField(grid, 1, "Bateria (0-100):", String.valueOf(r.getBatteryLevel()));
                TextField tfState = addField(grid, 2, "Estado:", r.getOperationalState());

                Optional<ButtonType> res = dialog.showAndWait();
                if (res.isPresent() && res.get() == ButtonType.OK) {
                    String newName = requireNonBlank(tfEditName.getText(), "Nome obrigatório.");
                    double newBattery = parseRange(tfBattery.getText(), 0, 100, "Bateria");
                    String newState = requireNonBlank(tfState.getText(), "Estado obrigatório.");

                    db.editEntity(r.getId(), Robot.class, target -> {
                        target.setName(newName);
                        target.setBatteryLevel(newBattery);
                        target.setOperationalState(newState);
                    });
                    refreshAll();
                }
            } else if (sel instanceof Artifact a) {
                Dialog<ButtonType> dialog = buildEditDialog("Editar Artefacto #" + a.getId());
                GridPane grid = (GridPane) dialog.getDialogPane().getContent();

                TextField tfEditName = addField(grid, 0, "Nome:", a.getName());
                TextField tfWeight = addField(grid, 1, "Peso:", String.valueOf(a.getWeight()));
                TextField tfScience = addField(grid, 2, "Valor científico:", String.valueOf(a.getScientificValue()));
                TextField tfDanger = addField(grid, 3, "Nível perigo:", String.valueOf(a.getDangerLevel()));

                Optional<ButtonType> res = dialog.showAndWait();
                if (res.isPresent() && res.get() == ButtonType.OK) {
                    String newName = requireNonBlank(tfEditName.getText(), "Nome obrigatório.");
                    double newWeight = Double.parseDouble(tfWeight.getText().trim());
                    int newScience = Integer.parseInt(tfScience.getText().trim());
                    int newDanger = Integer.parseInt(tfDanger.getText().trim());

                    db.editEntity(a.getId(), Artifact.class, target -> {
                        target.setName(newName);
                        target.setWeight(newWeight);
                        target.setScientificValue(newScience);
                        target.setDangerLevel(newDanger);
                    });
                    refreshAll();
                }
            } else if (sel instanceof Room rm) {
                Dialog<ButtonType> dialog = buildEditDialog("Editar Sala #" + rm.getId());
                GridPane grid = (GridPane) dialog.getDialogPane().getContent();

                TextField tfEditName = addField(grid, 0, "Nome/Código:", rm.getName());
                TextField tfZone = addField(grid, 1, "Zona:", rm.getZoneType());
                TextField tfHazard = addField(grid, 2, "Índice perigo:", String.valueOf(rm.getHazardIndex()));
                TextField tfSecurity = addField(grid, 3, "Segurança:", String.valueOf(rm.getSecurityLevel()));

                Optional<ButtonType> res = dialog.showAndWait();
                if (res.isPresent() && res.get() == ButtonType.OK) {
                    String newName = requireNonBlank(tfEditName.getText(), "Nome obrigatório.");
                    String newZone = requireNonBlank(tfZone.getText(), "Zona obrigatória.");
                    double newHazard = Double.parseDouble(tfHazard.getText().trim());
                    int newSecurity = Integer.parseInt(tfSecurity.getText().trim());

                    db.editEntity(rm.getId(), Room.class, target -> {
                        target.setName(newName);
                        target.setZoneType(newZone);
                        target.setHazardIndex(newHazard);
                        target.setSecurityLevel(newSecurity);
                    });
                    refreshAll();
                }
            }
        } catch (Exception ex) {
            showAlert("Erro ao editar", ex.getMessage());
        }
    }
    @FXML
    private void onAddRelation() {
        String from = cbEdgeFrom != null ? cbEdgeFrom.getValue() : null;
        String to = cbEdgeTo != null ? cbEdgeTo.getValue() : null;
        RelationType type = cbRelationType != null ? cbRelationType.getValue() : RelationType.CORRIDOR;
        if (from == null || to == null || type == null) return;

        try {
            long ts = Long.parseLong(tfEdgeTs.getText().trim());
            if (type == RelationType.CORRIDOR) {
                double dist = Double.parseDouble(tfEdgeDist.getText().trim());
                double energy = Double.parseDouble(tfEdgeEnergy.getText().trim());
                double rad = Double.parseDouble(tfEdgeRad.getText().trim());
                double time = Double.parseDouble(tfEdgeTime.getText().trim());
                graph.adicionarAresta(from, to, dist, energy, rad, time, ts);
            } else {
                graph.adicionarRelacao(from, to, type, ts);
            }
            graphCanvas.setGraph(graph);
            resultsArea.setText("Relação adicionada: " + from + " -> " + to + " (" + type + ").");
        } catch (Exception ex) {
            showAlert("Erro ao adicionar relação", ex.getMessage());
        }
    }

    @FXML
    private void onRemoveRelation() {
        String from = cbEdgeFrom != null ? cbEdgeFrom.getValue() : null;
        String to = cbEdgeTo != null ? cbEdgeTo.getValue() : null;
        RelationType type = cbRelationType != null ? cbRelationType.getValue() : null;
        if (from == null || to == null || type == null) return;

        edu.princeton.cs.algs4.Queue<graph.Model.MultiEdge> kept = new edu.princeton.cs.algs4.Queue<>();
        int removed = 0;
        for (graph.Model.MultiEdge e : graph.hasEdges) {
            boolean match = e.from() >= 0 && e.from() < graph.hasVertices.size()
                    && e.to() >= 0 && e.to() < graph.hasVertices.size()
                    && String.valueOf(graph.hasVertices.get(e.from()).getId()).equals(from)
                    && String.valueOf(graph.hasVertices.get(e.to()).getId()).equals(to)
                    && e.getType() == type;
            if (match) removed++;
            else kept.enqueue(e);
        }
        graph.hasEdges = kept;

        if (removed > 0) {
            graphCanvas.setGraph(graph);
            resultsArea.setText("Removidas " + removed + " aresta(s) " + type + " de " + from + " para " + to + ".");
        } else {
            showAlert("Aviso", "Não foram encontradas arestas correspondentes para remover.");
        }
    }
    private Dialog<ButtonType> buildEditDialog(String title) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(grid);
        return dialog;
    }

    private TextField addField(GridPane grid, int row, String label, String value) {
        grid.add(new Label(label), 0, row);
        TextField tf = new TextField(value);
        grid.add(tf, 1, row);
        return tf;
    }

    private static String requireNonBlank(String val, String msg) {
        if (val == null || val.isBlank()) throw new IllegalArgumentException(msg);
        return val.trim();
    }

    private static double parseRange(String raw, double min, double max, String label) {
        double v = Double.parseDouble(raw.trim());
        if (v < min || v > max) throw new IllegalArgumentException(label + " fora de [" + min + ", " + max + "].");
        return v;
    }
    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private static Double parseOptionalDouble(String s) {
        String v = blankToNull(s);
        return (v == null) ? null : Double.parseDouble(v);
    }

    private static Integer parseOptionalInt(String s) {
        String v = blankToNull(s);
        return (v == null) ? null : Integer.parseInt(v);
    }

    private static Long parseOptionalLong(String s) {
        String v = blankToNull(s);
        return (v == null) ? null : Long.parseLong(v);
    }

    private double getHazardThreshold() {
        if (tfHazardThreshold == null || tfHazardThreshold.getText().isBlank()) return 5.0;
        return Double.parseDouble(tfHazardThreshold.getText().trim());
    }

    private long[] getTimeWindow() {
        long from = (tfFromTime == null || tfFromTime.getText().isBlank())
                ? 0L : Long.parseLong(tfFromTime.getText().trim());
        long to = (tfToTime == null || tfToTime.getText().isBlank())
                ? 5000L : Long.parseLong(tfToTime.getText().trim());
        return new long[]{from, to};
    }

    private Entity createEntity(String type, String name, String a, String b, String c) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Nome obrigatório.");
        return switch (type) {
            case "ExplorerRobot" -> new ExplorerRobot(Entity.UNASSIGNED_ID, name,
                    Double.parseDouble(a), LocalDate.now(), b.isBlank() ? "ACTIVE" : b, Double.parseDouble(c));
            case "CarrierRobot" -> new CarrierRobot(Entity.UNASSIGNED_ID, name,
                    Double.parseDouble(a), LocalDate.now(), b.isBlank() ? "IDLE" : b, Double.parseDouble(c));
            case "Room" -> new Room(Entity.UNASSIGNED_ID, name, a.isBlank() ? "STORAGE" : a,
                    2, Double.parseDouble(b), LocalDate.now(), false);
            case "EnergyCrystal" -> new EnergyCrystal(Entity.UNASSIGNED_ID, name,
                    Double.parseDouble(a), Integer.parseInt(b), 3, Double.parseDouble(c));
            case "RadioactiveMaterial" -> new RadioactiveMaterial(Entity.UNASSIGNED_ID, name,
                    Double.parseDouble(a), Integer.parseInt(b), 8, Double.parseDouble(c));
            default -> new TechRelic(Entity.UNASSIGNED_ID, name,
                    Double.parseDouble(a), Integer.parseInt(b), 2, c.isBlank() ? "Unknown" : c);
        };
    }

    private String formatPath(String title, PathResult p) {
        return String.format("%s\n  Vértices: %s\n  Custo (critério): %.2f\n  Distância: %.2f | Energia: %.2f | Radiação: %.2f | Tempo: %.2f\n",
                title, String.join(" -> ", p.vertices()), p.cost(),
                p.totalDistance(), p.totalEnergy(), p.totalRadiation(), p.totalTime());
    }

    private void refreshAll() {
        entityItems.setAll(db.listAllEntities());

        List<String> allIds = db.listAllEntities().stream().map(e -> String.valueOf(e.getId())).toList();
        List<String> robotIds = db.listRobots().stream().map(r -> String.valueOf(r.getId())).toList();
        cbOrigin.setItems(FXCollections.observableArrayList(allIds));
        cbDest.setItems(FXCollections.observableArrayList(allIds));
        cbRecoRobot.setItems(FXCollections.observableArrayList(robotIds));
        if (cbEdgeFrom != null) cbEdgeFrom.setItems(FXCollections.observableArrayList(allIds));
        if (cbEdgeTo != null) cbEdgeTo.setItems(FXCollections.observableArrayList(allIds));
        if (!allIds.isEmpty()) {
            if (cbEdgeFrom != null && cbEdgeFrom.getValue() == null) cbEdgeFrom.getSelectionModel().selectFirst();
            if (cbEdgeTo != null && cbEdgeTo.getValue() == null) cbEdgeTo.getSelectionModel().selectLast();
        }
        if (!allIds.isEmpty()) {
            cbOrigin.getSelectionModel().selectFirst();
            cbDest.getSelectionModel().selectLast();
        }
        if (!robotIds.isEmpty()) cbRecoRobot.getSelectionModel().selectFirst();

        graphCanvas.setGraph(graph);
    }

    private void showAlert(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
    private void syncAdvancedControls() {
        syncSubTypeOptions();

        String mode = (cbAdvancedMode != null) ? cbAdvancedMode.getValue() : "Robôs (R3a/b)";
        boolean isRobots = mode != null && mode.startsWith("Robôs");
        boolean isArtifacts = mode != null && mode.startsWith("Artefactos");
        boolean isRooms = mode != null && mode.startsWith("Salas");
        boolean isCollected = mode != null && mode.startsWith("Recolhidos");

        if (tfFilterText != null) {
            tfFilterText.setDisable(isCollected);
            if (isRobots) tfFilterText.setPromptText("Estado (ex. ACTIVE)");
            else if (isArtifacts) tfFilterText.setPromptText("Substring descrição");
            else if (isRooms) tfFilterText.setPromptText("Tipo zona (ex. STORAGE)");
            else tfFilterText.setPromptText("N/A");
        }

        if (tfAdvMin != null) {
            tfAdvMin.setDisable(false);
            if (isRobots) tfAdvMin.setPromptText("Bateria mín.");
            else if (isArtifacts) tfAdvMin.setPromptText("Peso mín.");
            else if (isRooms) tfAdvMin.setPromptText("Perigo mín.");
            else if (isCollected) tfAdvMin.setPromptText("Timestamp de (ms)");
            else tfAdvMin.setPromptText("N/A");
        }

        if (tfAdvMax != null) {
            tfAdvMax.setDisable(false);
            if (isRobots) tfAdvMax.setPromptText("Bateria máx.");
            else if (isArtifacts) tfAdvMax.setPromptText("Peso máx.");
            else if (isRooms) tfAdvMax.setPromptText("Perigo máx.");
            else if (isCollected) tfAdvMax.setPromptText("Timestamp até (ms)");
            else tfAdvMax.setPromptText("N/A");
        }

        boolean useDates = isRobots || isRooms;
        if (dpFromDate != null) dpFromDate.setDisable(!useDates);
        if (dpToDate != null) dpToDate.setDisable(!useDates);

        if (tfArtMinDanger != null) tfArtMinDanger.setDisable(!isArtifacts);
        if (tfArtMaxDanger != null) tfArtMaxDanger.setDisable(!isArtifacts);
        if (tfArtMinScience != null) tfArtMinScience.setDisable(!isArtifacts);
    }

    private void syncSubTypeOptions() {
        if (cbSubType == null || cbAdvancedMode == null) return;

        String mode = cbAdvancedMode.getValue();
        ObservableList<String> items;

        if (mode != null && mode.startsWith("Robôs")) {
            items = FXCollections.observableArrayList("Todos", "ExplorerRobot", "CarrierRobot");
        } else if (mode != null && (mode.startsWith("Artefactos") || mode.startsWith("Recolhidos"))) {
            items = FXCollections.observableArrayList("Todos", "EnergyCrystal", "RadioactiveMaterial", "TechRelic");
        } else {
            items = FXCollections.observableArrayList("Todos");
        }

        cbSubType.setItems(items);
        cbSubType.getSelectionModel().selectFirst();
    }
}