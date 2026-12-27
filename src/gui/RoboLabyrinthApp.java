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
import graph.Enums.RelationType;
import graph.Enums.WeightType;
import graph.Model.LabyrinthGraph;
import graph.Results.CollectionStats;
import graph.Results.PathResult;
import graph.Results.RobotPair;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import repository.DatabaseManager;
import test.Common.TestUtil;
import test.R8.GraphAlgorithmsTest;

import java.time.LocalDate;
import java.util.*;

/**
 * Interface gráfica JavaFX para o RoboLabyrinth (R9).
 */
public class RoboLabyrinthApp extends Application {

    private DatabaseManager db;
    private LabyrinthGraph graph;

    private final ObservableList<Entity> entityItems = FXCollections.observableArrayList();
    private final GraphCanvas graphCanvas = new GraphCanvas();
    private final TextArea resultsArea = new TextArea();
    private final ComboBox<String> cbOrigin = new ComboBox<>();
    private final ComboBox<String> cbDest = new ComboBox<>();
    private final ComboBox<String> cbRecoRobot = new ComboBox<>();

    @Override
    public void start(Stage stage) {
        db = new DatabaseManager("gui_archive.txt");
        TestUtil.populate(db);
        graph = GraphAlgorithmsTest.buildScenario(db);

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(
                new Tab("Entidades & Pesquisas", buildEntitiesTab()),
                new Tab("Labirinto & Grafo", buildGraphTab()),
                new Tab("Resultados & Simulação", buildSimulationTab())
        );

        refreshAll();

        Scene scene = new Scene(tabs, 1120, 720);
        stage.setTitle("RoboLabyrinth — R9 (JavaFX)");
        stage.setScene(scene);
        stage.show();
    }

    // ---------------------------------------------------------------- TAB 1: Entidades & Pesquisas

    private BorderPane buildEntitiesTab() {
        ListView<Entity> listView = new ListView<>(entityItems);
        listView.setPrefWidth(480);

        // Barra de pesquisa rápida (ST/BST)
        TextField tfSearch = new TextField();
        tfSearch.setPromptText("Substring (nome, código, descrição ou ID)...");
        Button btnSub = new Button("Pesquisar Substring");
        btnSub.setOnAction(e -> entityItems.setAll(db.searchBySubstring(tfSearch.getText())));

        TextField tfMin = new TextField();
        tfMin.setPromptText("Mín");
        tfMin.setPrefWidth(65);
        TextField tfMax = new TextField();
        tfMax.setPromptText("Máx");
        tfMax.setPrefWidth(65);
        ComboBox<String> cbBst = new ComboBox<>(FXCollections.observableArrayList(
                "Bateria (Robôs)", "Valor Científico (Artefactos)", "Índice de Perigo (Salas)"));
        cbBst.getSelectionModel().selectFirst();
        Button btnBst = new Button("Filtrar BST");
        btnBst.setOnAction(e -> {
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
        });

        Button btnListAll = new Button("Listar Tudo");
        btnListAll.setOnAction(e -> entityItems.setAll(db.listAllEntities()));
        Button btnConsistency = new Button("Validar Consistência (R4)");
        btnConsistency.setOnAction(e -> {
            List<String> problems = db.validateConsistency();
            if (problems.isEmpty()) showAlert("Consistência OK", "Sem problemas entre as ST e as BST.");
            else showAlert("Problemas detetados", String.join("\n", problems));
        });

        HBox searchRow1 = new HBox(8, tfSearch, btnSub, btnListAll, btnConsistency);
        HBox searchRow2 = new HBox(8, cbBst, tfMin, tfMax, btnBst);
        VBox top = new VBox(8, searchRow1, searchRow2);
        top.setPadding(new Insets(10));

        // Formulário de inserção/remoção
        ComboBox<String> cbType = new ComboBox<>(FXCollections.observableArrayList(
                "ExplorerRobot", "CarrierRobot", "Room", "EnergyCrystal", "RadioactiveMaterial", "TechRelic"));
        cbType.getSelectionModel().selectFirst();
        TextField tfName = new TextField();
        tfName.setPromptText("Nome / Código / Descrição");
        TextField tfA = new TextField();
        tfA.setPromptText("Bateria / Peso / Zona");
        TextField tfB = new TextField();
        tfB.setPromptText("Estado / Valor Cient. / Perigo");
        TextField tfC = new TextField();
        tfC.setPromptText("Extra (raio, cap., yield, rad, era)");

        Button btnAdd = new Button("Inserir Entidade");
        btnAdd.setOnAction(e -> {
            try {
                Entity created = createEntity(cbType.getValue(), tfName.getText(), tfA.getText(), tfB.getText(), tfC.getText());
                int id = db.insertEntity(created);
                graph.adicionarVertice(String.valueOf(id), created);
                refreshAll();
                showAlert("Sucesso", "Entidade inserida com ID " + id + ".");
            } catch (Exception ex) {
                showAlert("Erro ao inserir", ex.getMessage());
            }
        });

        Button btnEditBattery = new Button("Editar Bateria/Valor/Perigo (+1)");
        btnEditBattery.setOnAction(e -> {
            Entity sel = listView.getSelectionModel().getSelectedItem();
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
        });

        Button btnRemove = new Button("Remover Selecionada (Arquivar)");
        btnRemove.setOnAction(e -> {
            Entity sel = listView.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            db.removeEntity(sel.getId());
            refreshAll();
        });

        VBox form = new VBox(8,
                new Label("Nova entidade (ID automático):"),
                cbType, tfName, tfA, tfB, tfC,
                new HBox(8, btnAdd),
                new Separator(),
                new Label("Ações sobre a entidade selecionada:"),
                btnEditBattery, btnRemove
        );
        form.setPadding(new Insets(12));
        form.setPrefWidth(360);

        BorderPane root = new BorderPane();
        root.setTop(top);
        root.setCenter(listView);
        root.setRight(form);
        return root;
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

    // ---------------------------------------------------------------- TAB 2: Labirinto & Grafo

    private BorderPane buildGraphTab() {
        HBox controls = new HBox(10);
        controls.setPadding(new Insets(8));

        CheckBox cbLabels = new CheckBox("Etiquetas");
        cbLabels.setSelected(true);
        cbLabels.setOnAction(e -> graphCanvas.setShowLabels(cbLabels.isSelected()));

        Map<RelationType, CheckBox> relChecks = new EnumMap<>(RelationType.class);
        for (RelationType rt : RelationType.values()) {
            CheckBox cb = new CheckBox(rt.name());
            cb.setSelected(true);
            cb.setOnAction(e -> {
                Set<RelationType> active = EnumSet.noneOf(RelationType.class);
                relChecks.forEach((k, v) -> { if (v.isSelected()) active.add(k); });
                graphCanvas.setVisibleRelations(active);
            });
            relChecks.put(rt, cb);
            controls.getChildren().add(cb);
        }
        controls.getChildren().add(cbLabels);

        Button btnFull = new Button("Grafo Completo");
        btnFull.setOnAction(e -> graphCanvas.setGraph(graph));
        Button btnHazard = new Button("Subgrafo Perigoso (>=5)");
        btnHazard.setOnAction(e -> graphCanvas.setGraph(graph.extractHighHazardSubgraph(5.0)));
        Button btnRobots = new Button("Subgrafo Robôs");
        btnRobots.setOnAction(e -> graphCanvas.setGraph(graph.extractRobotSubgraph()));
        Button btnConn = new Button("Verificar Conectividade");
        btnConn.setOnAction(e -> showAlert("Conectividade",
                "Conexo (fraco): " + graph.isConnected() +
                        "\nFortemente conexo: " + graph.isStronglyConnected() +
                        "\nIsolados: " + graph.findIsolatedVertices()));

        HBox subBar = new HBox(8, btnFull, btnHazard, btnRobots, btnConn);
        subBar.setPadding(new Insets(0, 8, 8, 8));

        BorderPane pane = new BorderPane();
        pane.setTop(new VBox(controls, subBar));
        pane.setCenter(graphCanvas);
        return pane;
    }

    // ---------------------------------------------------------------- TAB 3: Resultados & Simulação

    private BorderPane buildSimulationTab() {
        ComboBox<WeightType> cbWeight = new ComboBox<>(FXCollections.observableArrayList(WeightType.values()));
        cbWeight.getSelectionModel().select(WeightType.ENERGY);

        Button btnPath = new Button("Calcular Caminho Mais Curto");
        btnPath.setOnAction(e -> {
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
        });

        TextField tfMinSci = new TextField("80");
        tfMinSci.setPrefWidth(65);
        TextField tfMaxRad = new TextField("10");
        tfMaxRad.setPrefWidth(65);
        Button btnReco = new Button("Recomendar Rota (R8d)");
        btnReco.setOnAction(e -> {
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
        });

        Button btnStats = new Button("Estatísticas 0..5000 (R8e)");
        btnStats.setOnAction(e -> {
            CollectionStats s = graph.getArtifactStatsBetweenTimestamps(null, null, 0, 5000);
            resultsArea.setText(String.format(
                    "Estatísticas de recolha (0 a 5000 ms):\n  Recolhas: %d\n  Peso total: %.2f kg\n  Valor científico total: %d\n  Média científica: %.2f",
                    s.count(), s.totalWeight(), s.totalScientificValue(), s.averageScientificValue()));
        });

        Button btnHazardRobots = new Button("Robôs em Perigo >=5 (R8f)");
        btnHazardRobots.setOnAction(e -> {
            List<Robot> list = graph.findRobotsThroughHazardousSectors(5.0, 0, 5000);
            resultsArea.setText("Robôs que atravessaram setores com perigo >= 5 (0..5000):\n" + list);
        });

        Button btnPairs = new Button("Pares no Mesmo Setor (R8g)");
        btnPairs.setOnAction(e -> {
            List<RobotPair> pairs = graph.findRobotsInSameSector(0, 5000);
            StringBuilder sb = new StringBuilder("Pares de robôs no mesmo setor (0..5000):\n");
            for (RobotPair pair : pairs) {
                sb.append("  Setor ").append(pair.sector()).append(": ")
                        .append(pair.first().getName()).append(" <-> ").append(pair.second().getName()).append("\n");
            }
            resultsArea.setText(sb.toString());
        });

        resultsArea.setEditable(false);
        resultsArea.setStyle("-fx-font-family: monospace; -fx-font-size: 13;");

        VBox top = new VBox(8,
                new HBox(8, new Label("Origem:"), cbOrigin, new Label("Destino:"), cbDest, cbWeight, btnPath),
                new HBox(8, new Label("Robô:"), cbRecoRobot, new Label("Val. Cient. mín:"), tfMinSci,
                        new Label("Rad. máx:"), tfMaxRad, btnReco),
                new HBox(8, btnStats, btnHazardRobots, btnPairs)
        );
        top.setPadding(new Insets(10));

        BorderPane pane = new BorderPane();
        pane.setTop(top);
        pane.setCenter(resultsArea);
        return pane;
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

    public static void main(String[] args) {
        launch(args);
    }
}
