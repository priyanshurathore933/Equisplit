import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.sql.*;
import java.util.*;

/**
 * EquiSplit — Full Desktop Expense Manager
 *
 * Sections:
 *   1. Add Expense Form
 *   2. Expenses Table  (TableView — shows all expenses from MySQL via JDBC)
 *   3. Split Bill Panel (equal share per friend)
 *   4. Stats Bar       (total, count, ML prediction)
 *
 * JDBC  → MySQL directly for Add / Delete / Load
 * HTTP  → Spring Boot :8080 for ML prediction
 */
public class Main extends Application {

    // ── DB CONFIG (matches your setup exactly) ──────────────────────────────
    private static final String DB_URL  = "jdbc:mysql://localhost:3306/equisplit"
            + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "0908";

    // ── Spring Boot endpoint ─────────────────────────────────────────────────
    private static final String PREDICT_URL = "http://localhost:8080/api/expenses/predict";

    // ── Runtime state ────────────────────────────────────────────────────────
    private final ObservableList<ExpenseRow> tableData = FXCollections.observableArrayList();
    private TableView<ExpenseRow> table;

    // Stats bar labels
    private Label totalLabel;
    private Label countLabel;
    private Label predLabel;
    private Label backendLabel;

    // Split panel
    private VBox splitPanel;

    // ── Form fields ──────────────────────────────────────────────────────────
    private TextField amountField;
    private TextField descField;
    private TextField friendField;
    private ComboBox<String> categoryBox;

    // ────────────────────────────────────────────────────────────────────────
    @Override
    public void start(Stage stage) {

        // ── Root layout ──────────────────────────────────────────────────────
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #0f0f1a;");

        root.setTop(buildHeader());
        root.setLeft(buildFormPanel());
        root.setCenter(buildMainContent());   // table + split bill stacked
        root.setBottom(buildStatsBar());

        Scene scene = new Scene(root, 1150, 730);
        stage.setScene(scene);
        stage.setTitle("EquiSplit – Expense Manager");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.show();

        loadFromDB();
        checkBackend();
    }

    // ════════════════════════════════════════════════════════════════════════
    //  HEADER
    // ════════════════════════════════════════════════════════════════════════
    private HBox buildHeader() {
        HBox bar = new HBox();
        bar.setPadding(new Insets(14, 24, 14, 24));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: #12122a; -fx-border-color: #2a2a4a; -fx-border-width: 0 0 1 0;");

        Label logo = new Label("💰 EquiSplit");
        logo.setFont(Font.font("Segoe UI", FontWeight.BOLD, 24));
        logo.setTextFill(Color.web("#e94560"));

        Label sub = new Label("  Smart Expense Manager");
        sub.setFont(Font.font("Segoe UI", 13));
        sub.setTextFill(Color.web("#7a7aaa"));

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        backendLabel = new Label("⚙ Backend: checking...");
        backendLabel.setFont(Font.font("Segoe UI", 12));
        backendLabel.setTextFill(Color.web("#666688"));

        bar.getChildren().addAll(logo, sub, sp, backendLabel);
        return bar;
    }

    // ════════════════════════════════════════════════════════════════════════
    //  LEFT – ADD EXPENSE FORM
    // ════════════════════════════════════════════════════════════════════════
    private VBox buildFormPanel() {
        VBox panel = new VBox(11);
        panel.setPadding(new Insets(22, 18, 22, 18));
        panel.setPrefWidth(260);
        panel.setStyle("-fx-background-color: #12122a; -fx-border-color: #2a2a4a; -fx-border-width: 0 1 0 0;");

        Label title = label("➕  Add Expense", "#e94560", 15, true);

        amountField  = field("Amount (₹)");
        descField    = field("Description");
        friendField  = field("Friend name");

        categoryBox = new ComboBox<>();
        categoryBox.getItems().addAll("Food", "Travel", "Rent", "Others");
        categoryBox.setPromptText("Category");
        categoryBox.setMaxWidth(Double.MAX_VALUE);
        styleCombo(categoryBox);

        Button addBtn = bigBtn("✅  Add Expense", "#e94560");
        addBtn.setOnAction(e -> handleAdd());

        Separator sep = sep();

        Button deleteBtn = bigBtn("🗑  Delete Selected", "#3a3a6a");
        deleteBtn.setOnAction(e -> handleDelete());

        Button predictBtn = bigBtn("🔮  Predict Next (ML)", "#1a3a5a");
        predictBtn.setStyle(predictBtn.getStyle()
                + "-fx-border-color:#4ecca3; -fx-border-width:1; -fx-border-radius:6;");
        predictBtn.setTextFill(Color.web("#4ecca3"));
        predictBtn.setOnAction(e -> handlePredict());

        Button refreshBtn = bigBtn("🔄  Refresh", "#2a2a4a");
        refreshBtn.setOnAction(e -> { loadFromDB(); checkBackend(); });

        panel.getChildren().addAll(
            title,
            label("Amount (₹)", "#9090bb", 11, false), amountField,
            label("Description",  "#9090bb", 11, false), descField,
            label("Category",     "#9090bb", 11, false), categoryBox,
            label("Friend Name",  "#9090bb", 11, false), friendField,
            addBtn, sep, deleteBtn, predictBtn, refreshBtn
        );
        return panel;
    }

    // ════════════════════════════════════════════════════════════════════════
    //  CENTER – TABLE + SPLIT BILL
    // ════════════════════════════════════════════════════════════════════════
    private VBox buildMainContent() {
        VBox center = new VBox(0);
        center.setStyle("-fx-background-color: #0f0f1a;");

        // ── Expense Table ────────────────────────────────────────────────────
        VBox tableSection = new VBox(8);
        tableSection.setPadding(new Insets(18, 18, 10, 18));
        VBox.setVgrow(tableSection, Priority.ALWAYS);

        Label tblTitle = label("📋  All Expenses", "#a0a0cc", 14, true);

        table = new TableView<>(tableData);
        table.setStyle("-fx-background-color:#12122a; -fx-text-fill:white; -fx-border-color:#2a2a4a;");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(table, Priority.ALWAYS);

        TableColumn<ExpenseRow,Integer> cId   = col("ID",          "id",          60);
        TableColumn<ExpenseRow,Integer> cAmt  = col("Amount (₹)",  "amount",      110);
        TableColumn<ExpenseRow,String>  cDesc = col("Description",  "description", 220);
        TableColumn<ExpenseRow,String>  cCat  = col("Category",    "category",    110);
        TableColumn<ExpenseRow,String>  cFr   = col("Friend",      "friend",      130);

        // colour amount cells
        cAmt.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(Integer v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); return; }
                setText("₹" + v);
                setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
                setTextFill(v >= 1000 ? Color.web("#e94560") : Color.web("#4ecca3"));
            }
        });

        table.getColumns().addAll(cId, cAmt, cDesc, cCat, cFr);
        tableSection.getChildren().addAll(tblTitle, table);

        // ── Split Bill Panel ─────────────────────────────────────────────────
        splitPanel = new VBox(8);
        splitPanel.setPadding(new Insets(12, 18, 14, 18));
        splitPanel.setStyle("-fx-background-color:#12122a; -fx-border-color:#2a2a4a; -fx-border-width:1 0 0 0;");

        Label splitTitle = label("🤝  Split Bill  –  Equal Share Per Friend", "#e94560", 14, true);
        splitPanel.getChildren().add(splitTitle);

        center.getChildren().addAll(tableSection, splitPanel);
        return center;
    }

    // ════════════════════════════════════════════════════════════════════════
    //  BOTTOM STATS BAR
    // ════════════════════════════════════════════════════════════════════════
    private HBox buildStatsBar() {
        HBox bar = new HBox(30);
        bar.setPadding(new Insets(12, 24, 12, 24));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color:#12122a; -fx-border-color:#2a2a4a; -fx-border-width:1 0 0 0;");

        totalLabel = label("💵  Total: ₹0",          "#4ecca3", 15, true);
        countLabel = label("📦  Expenses: 0",         "#a0a0cc", 13, false);
        predLabel  = label("🔮  Press 'Predict' →",  "#666688", 12, false);

        bar.getChildren().addAll(totalLabel, countLabel, predLabel);
        return bar;
    }

    // ════════════════════════════════════════════════════════════════════════
    //  LOAD ALL DATA FROM MYSQL VIA JDBC
    // ════════════════════════════════════════════════════════════════════════
    private void loadFromDB() {
        tableData.clear();
        int total = 0;

        try (Connection c = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             Statement  s = c.createStatement();
             ResultSet  r = s.executeQuery(
                 "SELECT id, amount, description, category, friend FROM expenses ORDER BY id ASC")) {

            while (r.next()) {
                tableData.add(new ExpenseRow(
                    r.getInt("id"),
                    r.getInt("amount"),
                    r.getString("description"),
                    r.getString("category"),
                    r.getString("friend")
                ));
                total += r.getInt("amount");
            }

        } catch (SQLException ex) {
            showAlert("DB Error", "Cannot connect to MySQL.\n" + ex.getMessage(), Alert.AlertType.ERROR);
        }

        int finalTotal = total;
        Platform.runLater(() -> {
            totalLabel.setText("💵  Total: ₹" + finalTotal);
            countLabel.setText("📦  Expenses: " + tableData.size());
            refreshSplitPanel();
        });
    }

    // ════════════════════════════════════════════════════════════════════════
    //  SPLIT BILL — equal share of the TOTAL across all unique friends
    // ════════════════════════════════════════════════════════════════════════
    private void refreshSplitPanel() {
        // Keep only the title label (index 0), remove old cards
        while (splitPanel.getChildren().size() > 1)
            splitPanel.getChildren().remove(1);

        if (tableData.isEmpty()) {
            splitPanel.getChildren().add(label("  No expenses yet.", "#666688", 12, false));
            return;
        }

        // total & unique friends
        int grandTotal = tableData.stream().mapToInt(ExpenseRow::getAmount).sum();
        Set<String> friendSet = new LinkedHashSet<>();
        for (ExpenseRow r : tableData) friendSet.add(r.getFriend().trim());

        int numFriends = friendSet.size();
        int equalShare = numFriends > 0 ? grandTotal / numFriends : 0;

        // ── Summary line ─────────────────────────────────────────────────────
        Label summary = label(
            String.format("  Grand Total: ₹%,d   |   %d friends   |   Each pays: ₹%,d",
                          grandTotal, numFriends, equalShare),
            "#4ecca3", 13, true);
        splitPanel.getChildren().add(summary);

        // ── One card per friend ───────────────────────────────────────────────
        HBox cards = new HBox(12);
        cards.setPadding(new Insets(6, 0, 4, 0));

        for (String friend : friendSet) {
            // expenses this friend was tagged on
            int taggedTotal = tableData.stream()
                    .filter(r -> r.getFriend().trim().equalsIgnoreCase(friend))
                    .mapToInt(ExpenseRow::getAmount)
                    .sum();
            long taggedCount = tableData.stream()
                    .filter(r -> r.getFriend().trim().equalsIgnoreCase(friend))
                    .count();

            // balance = how much they owe vs their equal share
            int paid    = taggedTotal;   // treated as "responsible for" what was tagged to them
            int owes    = equalShare - paid;

            VBox card = new VBox(5);
            card.setPadding(new Insets(10, 16, 10, 16));
            card.setMinWidth(160);
            card.setStyle("-fx-background-color:#1a1a35; -fx-background-radius:8; "
                        + "-fx-border-color:#3a3a6a; -fx-border-width:1; -fx-border-radius:8;");
            card.setAlignment(Pos.TOP_LEFT);

            Label nameL  = label("👤 " + friend, "#ffffff", 13, true);
            Label shaL   = label("Equal share:  ₹" + String.format("%,d", equalShare),  "#a0a0cc", 11, false);
            Label tagL   = label("Tagged spend: ₹" + String.format("%,d", taggedTotal)
                               + "  (" + taggedCount + " items)", "#a0a0cc", 11, false);

            String owesText; Color owesColor;
            if (owes > 0) {
                owesText  = "⬆ Owes: ₹" + String.format("%,d", owes);
                owesColor = Color.web("#e94560");
            } else if (owes < 0) {
                owesText  = "⬇ Gets back: ₹" + String.format("%,d", Math.abs(owes));
                owesColor = Color.web("#4ecca3");
            } else {
                owesText  = "✅ Settled";
                owesColor = Color.web("#8888ff");
            }
            Label owesL = new Label(owesText);
            owesL.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
            owesL.setTextFill(owesColor);

            card.getChildren().addAll(nameL, shaL, tagL, new Separator(), owesL);
            cards.getChildren().add(card);
        }

        ScrollPane sp = new ScrollPane(cards);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setFitToHeight(true);
        sp.setStyle("-fx-background:transparent; -fx-background-color:transparent;");
        sp.setPrefHeight(130);

        splitPanel.getChildren().add(sp);
    }

    // ════════════════════════════════════════════════════════════════════════
    //  ADD EXPENSE (JDBC INSERT)
    // ════════════════════════════════════════════════════════════════════════
    private void handleAdd() {
        String amtTxt  = amountField.getText().trim();
        String desc    = descField.getText().trim();
        String cat     = categoryBox.getValue();
        String friend  = friendField.getText().trim();

        if (amtTxt.isEmpty() || desc.isEmpty() || cat == null || friend.isEmpty()) {
            showAlert("Validation", "Please fill in all fields.", Alert.AlertType.WARNING);
            return;
        }
        int amount;
        try { amount = Integer.parseInt(amtTxt); if (amount <= 0) throw new NumberFormatException(); }
        catch (NumberFormatException ex) {
            showAlert("Invalid Amount", "Enter a positive whole number.", Alert.AlertType.WARNING);
            return;
        }

        try (Connection c = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             PreparedStatement ps = c.prepareStatement(
                 "INSERT INTO expenses(amount, description, category, friend) VALUES (?,?,?,?)")) {

            ps.setInt(1, amount);
            ps.setString(2, desc);
            ps.setString(3, cat);
            ps.setString(4, friend);
            ps.executeUpdate();

        } catch (SQLException ex) {
            showAlert("DB Error", "Insert failed: " + ex.getMessage(), Alert.AlertType.ERROR);
            return;
        }

        amountField.clear(); descField.clear(); friendField.clear(); categoryBox.setValue(null);
        loadFromDB();
    }

    // ════════════════════════════════════════════════════════════════════════
    //  DELETE EXPENSE (JDBC DELETE by ID)
    // ════════════════════════════════════════════════════════════════════════
    private void handleDelete() {
        ExpenseRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) {
            showAlert("No Selection", "Click a row in the table first.", Alert.AlertType.WARNING);
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
            "Delete: " + sel.getDescription() + " ₹" + sel.getAmount() + "?",
            ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText(null);
        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.YES) return;

        try (Connection c = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             PreparedStatement ps = c.prepareStatement("DELETE FROM expenses WHERE id=?")) {

            ps.setInt(1, sel.getId());
            ps.executeUpdate();

        } catch (SQLException ex) {
            showAlert("DB Error", "Delete failed: " + ex.getMessage(), Alert.AlertType.ERROR);
            return;
        }
        loadFromDB();
    }

    // ════════════════════════════════════════════════════════════════════════
    //  ML PREDICTION — calls Spring Boot on background thread
    // ════════════════════════════════════════════════════════════════════════
    private void handlePredict() {
        predLabel.setText("🔮  Asking ML model...");
        predLabel.setTextFill(Color.web("#888899"));

        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(PREDICT_URL).openConnection();
                con.setRequestMethod("GET");
                con.setConnectTimeout(5000);
                con.setReadTimeout(5000);

                BufferedReader br = new BufferedReader(new InputStreamReader(con.getInputStream()));
                String response = br.readLine();
                br.close();

                Platform.runLater(() -> {
                    predLabel.setText("🔮  " + response);
                    predLabel.setTextFill(Color.web("#4ecca3"));
                });

            } catch (Exception ex) {
                Platform.runLater(() -> {
                    predLabel.setText("🔮  Backend offline — start Spring Boot first");
                    predLabel.setTextFill(Color.web("#e94560"));
                });
            }
        }).start();
    }

    // ════════════════════════════════════════════════════════════════════════
    //  CHECK BACKEND STATUS
    // ════════════════════════════════════════════════════════════════════════
    private void checkBackend() {
        new Thread(() -> {
            boolean alive = false;
            try {
                HttpURLConnection con = (HttpURLConnection)
                    new URL("http://localhost:8080/api/expenses/health").openConnection();
                con.setConnectTimeout(3000);
                con.setReadTimeout(3000);
                alive = (con.getResponseCode() == 200);
            } catch (Exception ignored) {}
            boolean finalAlive = alive;
            Platform.runLater(() -> {
                backendLabel.setText(finalAlive ? "⚙ Backend: 🟢 Online" : "⚙ Backend: 🔴 Offline");
                backendLabel.setTextFill(finalAlive ? Color.web("#4ecca3") : Color.web("#e94560"));
            });
        }).start();
    }

    // ════════════════════════════════════════════════════════════════════════
    //  UI HELPERS
    // ════════════════════════════════════════════════════════════════════════
    private Label label(String text, String hex, int size, boolean bold) {
        Label l = new Label(text);
        l.setFont(Font.font("Segoe UI", bold ? FontWeight.BOLD : FontWeight.NORMAL, size));
        l.setTextFill(Color.web(hex));
        return l;
    }

    private TextField field(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setStyle("-fx-background-color:#1e1e38; -fx-text-fill:white; "
                  + "-fx-prompt-text-fill:#555577; -fx-font-size:13px; "
                  + "-fx-padding:7; -fx-background-radius:5;");
        return tf;
    }

    private Button bigBtn(String text, String bgHex) {
        Button b = new Button(text);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setStyle("-fx-background-color:" + bgHex + "; -fx-text-fill:white; "
                 + "-fx-font-size:13px; -fx-padding:9; -fx-background-radius:6; "
                 + "-fx-font-family:'Segoe UI';");
        return b;
    }

    private void styleCombo(ComboBox<?> cb) {
        cb.setStyle("-fx-background-color:#1e1e38; -fx-text-fill:white; "
                  + "-fx-font-size:13px; -fx-background-radius:5;");
    }

    private Separator sep() {
        Separator s = new Separator();
        s.setStyle("-fx-background-color:#2a2a4a;");
        return s;
    }

    @SuppressWarnings("unchecked")
    private <S, T> TableColumn<S, T> col(String title, String prop, double maxW) {
        TableColumn<S, T> c = new TableColumn<>(title);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setMaxWidth(maxW);
        c.setStyle("-fx-alignment:CENTER-LEFT;");
        return c;
    }

    private void showAlert(String title, String msg, Alert.AlertType type) {
        Alert a = new Alert(type);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    // ════════════════════════════════════════════════════════════════════════
    //  TABLE ROW MODEL  (JavaFX TableView needs public getters)
    // ════════════════════════════════════════════════════════════════════════
    public static class ExpenseRow {
        private final int    id, amount;
        private final String description, category, friend;

        public ExpenseRow(int id, int amount, String description, String category, String friend) {
            this.id          = id;
            this.amount      = amount;
            this.description = description;
            this.category    = category;
            this.friend      = friend;
        }

        public int    getId()          { return id; }
        public int    getAmount()      { return amount; }
        public String getDescription() { return description; }
        public String getCategory()    { return category; }
        public String getFriend()      { return friend; }
    }

    // ────────────────────────────────────────────────────────────────────────
    public static void main(String[] args) { launch(args); }
}
