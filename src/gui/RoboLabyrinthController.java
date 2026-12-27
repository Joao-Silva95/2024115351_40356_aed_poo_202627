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

    @FXML private void onEditSelected() {
        Entity sel = entityListView.getSelectionModel().getSelectedItem();
        if (sel == null) return;
        try {
            if (sel instanceof Robot) {
                db.editEntity(sel.getId(), Robot.class, r -> r.setBatteryLevel(Math.min(100, r.getBatteryLevel() + 1)));
            } else if (sel instanceof Artifact) {
                db.editEntity(sel.getId(), Artifact.class, a -> a.setScientificValue(a.getScientificValue() + 1));
            } else if (sel instanceof Room) {
                db.editEntity(sel.getId(), Room.class, rm -> rm.setHazardIndex(rm.getHazardIndex() + 1));
            }
            refreshAll();
        } catch (Exception ex) {
            showAlert("Erro ao editar", ex.getMessage());
        }
    }

    @FXML
    private void onRemoveSelected() {
        Entity sel = entityListView.getSelectionModel().getSelectedItem();
        if (sel == null) return;

        String vertexId = String.valueOf(sel.getId());
        db.removeEntity(sel.getId());
        graph.removerVertice(vertexId);
        graphCanvas.removeSavedPosition(vertexId);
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
        graphCanvas.setGraph(graph.extractHighHazardSubgraph(5.0));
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
        CollectionStats s = graph.getArtifactStatsBetweenTimestamps(null, null, 0, 5000);
        resultsArea.setText(String.format(
                "Estatísticas de recolha (0 a 5000 ms):\n  Recolhas: %d\n  Peso total: %.2f kg\n  Valor científico total: %d\n  Média científica: %.2f",
                s.count(), s.totalWeight(), s.totalScientificValue(), s.averageScientificValue()));
    }

    @FXML private void onHazardRobots() {
        List<Robot> list = graph.findRobotsThroughHazardousSectors(5.0, 0, 5000);
        resultsArea.setText("Robôs que atravessaram setores com perigo >= 5 (0..5000):\n" + list);
    }

    @FXML private void onSameSectorPairs() {
        List<RobotPair> pairs = graph.findRobotsInSameSector(0, 5000);
        StringBuilder sb = new StringBuilder("Pares de robôs no mesmo setor (0..5000):\n");
        for (RobotPair pair : pairs) {
            sb.append("  Setor ").append(pair.sector()).append(": ")
                    .append(pair.first().getName()).append(" <-> ").append(pair.second().getName()).append("\n");
        }
        resultsArea.setText(sb.toString());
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
}