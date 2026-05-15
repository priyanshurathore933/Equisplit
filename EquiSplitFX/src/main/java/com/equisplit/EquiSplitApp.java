package com.equisplit;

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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class EquiSplitApp extends Application {
    private String loggedInUser;
    private static final String PREDICT_URL = "http://localhost:8080/api/expenses/predict";
    private static final String HEALTH_URL  = "http://localhost:8080/api/expenses/health";

    private static final String BG_MAIN  = "#FDF6F0";
    private static final String BG_PANEL = "#FFF0F5";
    private static final String ACCENT   = "#D63F6C";
    private static final String TEXT_DARK = "#3D1A26";
    private static final String TEXT_MID  = "#7A4A5A";
    private static final String TEXT_SOFT = "#B07A8A";
    private static final String BORDER   = "#F0C0D0";
    private static final String GREEN    = "#4CAF82";
    private static final String RED      = "#E53935";

    private final ObservableList<ExpenseRow> tableData = FXCollections.observableArrayList();
    private TableView<ExpenseRow> table;
    private Label totalLabel, countLabel, predLabel, backendLabel;
    private VBox splitPanel;
    private TextField amountField, descField, friendField;
    private ComboBox<String> categoryBox;
    private final ExpenseDao expenseDao = new ExpenseDao(HibernateUtil.getSessionFactory());

    @Override
    public void start(Stage stage) {
        if (!showLoginDialog()) {
            System.exit((int)0);
        }
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color:" + BG_MAIN + ";");
        root.setTop(buildHeader());
        root.setLeft(buildFormPanel());
        root.setCenter(buildCenter());
        root.setBottom(buildStatsBar());

        Scene scene = new Scene(root, 1150, 760);
        stage.setScene(scene);
        stage.setTitle("EquiSplit - Expense Manager");
        stage.setMinWidth(950);
        stage.setMinHeight(640);
        stage.show();

        loadFromDB();
        pingBackend();
    }

    @Override
    public void stop() {
        HibernateUtil.shutdown();
    }

    private HBox buildHeader() {
    HBox bar = new HBox();
    bar.setPadding(new Insets(16, 28, 16, 28));
    bar.setAlignment(Pos.CENTER_LEFT);
    bar.setStyle("-fx-background-color:#FFFFFF;"
            + "-fx-border-color:" + BORDER + "; -fx-border-width:0 0 2 0;");

    Label logo = new Label("EquiSplit");
    logo.setFont(Font.font("Georgia", FontWeight.BOLD, 26));
    logo.setTextFill(Color.web(ACCENT));

    Label sub = new Label("   Expense Manager");
    sub.setFont(Font.font("Georgia", 14));
    sub.setTextFill(Color.web(TEXT_SOFT));

    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);

    backendLabel = lbl("Backend: checking...", TEXT_SOFT, 12, false);

    Button logoutBtn = new Button("Logout");
    logoutBtn.setStyle("-fx-background-color:#FFFFFF; -fx-text-fill:" + ACCENT + ";"
            + "-fx-border-color:" + ACCENT + "; -fx-border-radius:6; -fx-padding:6 12;");

    // ✅ ACTION (correct place)
    logoutBtn.setOnAction(e -> {
        loggedInUser = null;

        if (!showLoginDialog()) {
            System.exit(0);
        }

        loadFromDB();
    });

    // ✅ ADD TO UI (outside action)
    bar.getChildren().addAll(logo, sub, spacer, backendLabel, logoutBtn);

    return bar;
}

    private VBox buildFormPanel() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(24, 18, 24, 18));
        panel.setPrefWidth(260);
        panel.setStyle("-fx-background-color:" + BG_PANEL + ";"
                + "-fx-border-color:" + BORDER + "; -fx-border-width:0 2 0 0;");

        Label title = lbl("Add Expense", ACCENT, 16, true);

        amountField = field("Amount  e.g. 500");
        descField   = field("Description");
        friendField = field("Friend name  e.g. Alice");

        categoryBox = new ComboBox<>();
        categoryBox.getItems().addAll("Food", "Travel", "Rent", "Others");
        categoryBox.setPromptText("Select Category");
        categoryBox.setMaxWidth(Double.MAX_VALUE);
        categoryBox.setStyle("-fx-background-color:#FFFFFF; -fx-text-fill:" + TEXT_DARK + ";"
                + "-fx-font-size:13px; -fx-background-radius:6;"
                + "-fx-border-color:" + BORDER + "; -fx-border-width:1; -fx-border-radius:6;");

        Button addBtn     = btn("Add Expense",       ACCENT,   "#FFFFFF");
        Button deleteBtn  = btn("Delete Selected",   "#FFFFFF", ACCENT);
        Button predictBtn = btn("Predict Next (ML)", "#FCE4EC", ACCENT);
        Button refreshBtn = btn("Refresh",           "#FFFFFF", TEXT_MID);

        deleteBtn.setStyle(deleteBtn.getStyle()
                + "-fx-border-color:" + ACCENT + "; -fx-border-width:1.5; -fx-border-radius:6;");

        addBtn.setOnAction(e     -> handleAdd());
        deleteBtn.setOnAction(e  -> handleDelete());
        predictBtn.setOnAction(e -> handlePredict());
        refreshBtn.setOnAction(e -> { loadFromDB(); pingBackend(); });

        panel.getChildren().addAll(
                title, new Separator(),
                lbl("Amount (Rs.)", TEXT_MID, 11, false), amountField,
                lbl("Description",  TEXT_MID, 11, false), descField,
                lbl("Category",     TEXT_MID, 11, false), categoryBox,
                lbl("Friend Name",  TEXT_MID, 11, false), friendField,
                new Separator(),
                addBtn, deleteBtn, predictBtn, refreshBtn
        );
        return panel;
    }

    private VBox buildCenter() {
        VBox center = new VBox(0);
        center.setStyle("-fx-background-color:" + BG_MAIN + ";");

        VBox tableBox = new VBox(8);
        tableBox.setPadding(new Insets(18, 18, 10, 18));
        VBox.setVgrow(tableBox, Priority.ALWAYS);

        Label tTitle = lbl("All Expenses", TEXT_DARK, 15, true);

        table = new TableView<>(tableData);
        table.setStyle("-fx-background-color:#FFFFFF; -fx-border-color:" + BORDER + ";");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(table, Priority.ALWAYS);

        TableColumn<ExpenseRow, Integer> cId   = tcol("ID",           "id",          50);
        TableColumn<ExpenseRow, Integer> cAmt  = tcol("Amount (Rs.)", "amount",     120);
        TableColumn<ExpenseRow, String>  cDesc = tcol("Description",  "description",  0);
        TableColumn<ExpenseRow, String>  cCat  = tcol("Category",     "category",   110);
        TableColumn<ExpenseRow, String>  cFr   = tcol("Friend",       "friend",     120);

        cAmt.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Integer v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); return; }
                setText("Rs. " + v);
                setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
                setTextFill(v >= 1000 ? Color.web(RED) : Color.web(GREEN));
            }
        });

        table.getColumns().addAll(cId, cAmt, cDesc, cCat, cFr);
        tableBox.getChildren().addAll(tTitle, table);

        splitPanel = new VBox(8);
        splitPanel.setPadding(new Insets(14, 18, 16, 18));
        splitPanel.setStyle("-fx-background-color:#FFF5F8;"
                + "-fx-border-color:" + BORDER + "; -fx-border-width:2 0 0 0;");
        splitPanel.getChildren().add(
                lbl("Split Bill  -  Per Expense (Only Tagged Friends Pay)", ACCENT, 14, true));

        center.getChildren().addAll(tableBox, splitPanel);
        return center;
    }

    private HBox buildStatsBar() {
        HBox bar = new HBox(28);
        bar.setPadding(new Insets(12, 28, 12, 28));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color:#FFFFFF;"
                + "-fx-border-color:" + BORDER + "; -fx-border-width:2 0 0 0;");

        totalLabel = lbl("Total: Rs. 0",                           ACCENT,    15, true);
        countLabel = lbl("Expenses: 0",                            TEXT_MID,  13, false);
        predLabel  = lbl("Click Predict to estimate next expense", TEXT_SOFT, 12, false);

        bar.getChildren().addAll(totalLabel, countLabel, predLabel);
        return bar;
    }

    private void loadFromDB() {
        tableData.clear();
        int total = 0;
        try {
            for (Expense expense : expenseDao.findByUsername(loggedInUser)) {
                tableData.add(new ExpenseRow(
                        expense.getId(),
                        expense.getAmount(),
                        expense.getDescription(),
                        expense.getCategory(),
                        expense.getFriendName()));
                total += expense.getAmount();
            }
        } catch (RuntimeException ex) {
            alert("Hibernate Error", "Cannot load expenses.\n" + ex.getMessage(), Alert.AlertType.ERROR);
        }
        int t = total;
        Platform.runLater(() -> {
            totalLabel.setText("Total: Rs. " + String.format("%,d", t));
            countLabel.setText("Expenses: " + tableData.size());
            rebuildSplitPanel();
        });
    }

    private void rebuildSplitPanel() {
        while (splitPanel.getChildren().size() > 1)
            splitPanel.getChildren().remove(1);

        if (tableData.isEmpty()) {
            splitPanel.getChildren().add(lbl("No expenses yet.", TEXT_SOFT, 12, false));
            return;
        }

        // Each expense split only among friends tagged on THAT expense
        // Friend field supports comma separated: "Alice, Bob"
        Map<String, Double> friendOwes = new LinkedHashMap<>();
        for (ExpenseRow row : tableData) {
            String[] tagged = row.getFriend().split(",");
            double share = (double) row.getAmount() / tagged.length;
            for (String f : tagged) {
                String name = f.trim();
                if (!name.isEmpty())
                    friendOwes.merge(name, share, Double::sum);
            }
        }

        int grandTotal = tableData.stream().mapToInt(ExpenseRow::getAmount).sum();
        int numFriends = friendOwes.size();

        splitPanel.getChildren().add(lbl(
                String.format("Grand Total: Rs. %,d   |   %d friend%s",
                        grandTotal, numFriends, numFriends == 1 ? "" : "s"),
                TEXT_DARK, 12, true));

        HBox cards = new HBox(12);
        cards.setPadding(new Insets(6, 0, 2, 0));

        for (Map.Entry<String, Double> entry : friendOwes.entrySet()) {
            String friend  = entry.getKey();
            double owesAmt = entry.getValue();

            long expCount = tableData.stream()
                    .filter(r -> Arrays.stream(r.getFriend().split(","))
                            .map(String::trim)
                            .anyMatch(f -> f.equalsIgnoreCase(friend)))
                    .count();

            VBox card = new VBox(6);
            card.setPadding(new Insets(10, 14, 10, 14));
            card.setMinWidth(170);
            card.setStyle("-fx-background-color:#FFFFFF;"
                    + "-fx-background-radius:8;"
                    + "-fx-border-color:" + BORDER + ";"
                    + "-fx-border-width:1.5; -fx-border-radius:8;");

            Label nameLbl  = new Label(friend);
            nameLbl.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
            nameLbl.setStyle("-fx-text-fill: #3D1A26;");

            Label countLbl = new Label("Involved in " + expCount + " expense" + (expCount == 1 ? "" : "s"));
            countLbl.setFont(Font.font("Segoe UI", 11));
            countLbl.setStyle("-fx-text-fill: #7A4A5A;");

            Label owesLbl  = new Label("Needs to pay: Rs. " + String.format("%,.0f", owesAmt));
            owesLbl.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
            owesLbl.setStyle("-fx-text-fill: #D63F6C;");
            card.getChildren().addAll(nameLbl, new Separator(), countLbl, owesLbl);
            cards.getChildren().add(card);
        }

        ScrollPane sp = new ScrollPane(cards);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setFitToHeight(true);
        sp.setPrefHeight(130);
        sp.setStyle("-fx-background:transparent; -fx-background-color:transparent;");
        splitPanel.getChildren().add(sp);
    }

    private void handleAdd() {
        String amtTxt = amountField.getText().trim();
        String desc   = descField.getText().trim();
        String cat    = categoryBox.getValue();
        String friend = friendField.getText().trim();

        if (amtTxt.isEmpty() || desc.isEmpty() || cat == null || friend.isEmpty()) {
            alert("Validation", "Please fill in all fields.", Alert.AlertType.WARNING);
            return;
        }
        int amount;
        try {
            amount = Integer.parseInt(amtTxt);
            if (amount <= 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            alert("Invalid Amount", "Enter a positive whole number.", Alert.AlertType.WARNING);
            return;
        }
        try {
            expenseDao.save(new Expense(amount, desc, cat, friend, loggedInUser));
        } catch (RuntimeException ex) {
            alert("Hibernate Error", "Insert failed:\n" + ex.getMessage(), Alert.AlertType.ERROR);
            return;
        }
        amountField.clear(); descField.clear();
        friendField.clear(); categoryBox.setValue(null);
        loadFromDB();
    }

    private void handleDelete() {
        ExpenseRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) {
            alert("No Selection", "Click a row in the table first.", Alert.AlertType.WARNING);
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete \"" + sel.getDescription() + "\"  Rs. " + sel.getAmount() + "?",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText(null);
        if (confirm.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;

        try {
            expenseDao.deleteByIdAndUsername(sel.getId(), loggedInUser);
        } catch (RuntimeException ex) {
            alert("Hibernate Error", "Delete failed:\n" + ex.getMessage(), Alert.AlertType.ERROR);
            return;
        }
        loadFromDB();
    }

    private void handlePredict() {
        predLabel.setText("Contacting ML model...");
        predLabel.setTextFill(Color.web(TEXT_SOFT));

        new Thread(() -> {
            try {
                HttpURLConnection con =
                        (HttpURLConnection) new URL(PREDICT_URL).openConnection();
                con.setRequestMethod("GET");
                con.setConnectTimeout(6000);
                con.setReadTimeout(6000);
                con.connect();

                int code = con.getResponseCode();
                InputStream stream = (code == 200)
                        ? con.getInputStream() : con.getErrorStream();

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(stream))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                String response = sb.toString().trim();
                if (response.isEmpty()) response = "No response from backend.";

                String finalResponse = response;
                Platform.runLater(() -> {
                    predLabel.setText(finalResponse);
                    predLabel.setTextFill(Color.web(GREEN));
                    Alert a = new Alert(Alert.AlertType.INFORMATION);
                    a.setTitle("ML Prediction");
                    a.setHeaderText("Next Expense Prediction");
                    a.setContentText(finalResponse);
                    a.show();
                });

            } catch (Exception ex) {
                Platform.runLater(() -> {
                    predLabel.setText("Backend offline");
                    predLabel.setTextFill(Color.web(RED));
                    alert("Prediction Failed",
                            "Backend not reachable on port 8080.\n\n"
                                    + "Steps to fix:\n"
                                    + "1. Open equisplit-backend in IntelliJ\n"
                                    + "2. Run EquisplitBackendApplication.java\n"
                                    + "3. Wait for 'Started' in console\n"
                                    + "4. Click Predict again\n\n"
                                    + "Error: " + ex.getMessage(),
                            Alert.AlertType.ERROR);
                });
            }
        }).start();
    }

    private void pingBackend() {
        new Thread(() -> {
            boolean alive = false;
            try {
                HttpURLConnection con =
                        (HttpURLConnection) new URL(HEALTH_URL).openConnection();
                con.setConnectTimeout(3000);
                con.setReadTimeout(3000);
                alive = (con.getResponseCode() == 200);
            } catch (Exception ignored) {}
            boolean ok = alive;
            Platform.runLater(() -> {
                backendLabel.setText(ok ? "Backend: Online" : "Backend: Offline");
                backendLabel.setTextFill(ok ? Color.web(GREEN) : Color.web(RED));
            });
        }).start();
    }

    private Label lbl(String text, String hex, int size, boolean bold) {
        Label l = new Label(text);
        l.setFont(Font.font("Segoe UI", bold ? FontWeight.BOLD : FontWeight.NORMAL, size));
        l.setTextFill(Color.web(hex));
        return l;
    }

    private TextField field(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setStyle("-fx-background-color:#FFFFFF; -fx-text-fill:" + TEXT_DARK + ";"
                + "-fx-prompt-text-fill:" + TEXT_SOFT + "; -fx-font-size:13;"
                + "-fx-padding:7; -fx-background-radius:6;"
                + "-fx-border-color:" + BORDER + "; -fx-border-width:1; -fx-border-radius:6;");
        return tf;
    }

    private Button btn(String text, String bg, String fg) {
        Button b = new Button(text);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setStyle("-fx-background-color:" + bg + "; -fx-text-fill:" + fg + ";"
                + "-fx-font-size:13; -fx-padding:9; -fx-background-radius:6;"
                + "-fx-font-family:'Segoe UI'; -fx-cursor:hand;");
        return b;
    }

    @SuppressWarnings("unchecked")
    private <S, T> TableColumn<S, T> tcol(String title, String prop, double maxW) {
        TableColumn<S, T> c = new TableColumn<>(title);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        if (maxW > 0) c.setMaxWidth(maxW);
        return c;
    }

    private void alert(String title, String msg, Alert.AlertType type) {
        Alert a = new Alert(type);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    public static class ExpenseRow {
        private final int id, amount;
        private final String description, category, friend;

        public ExpenseRow(int id, int amount,
                    String description, String category, String friend) {
            this.id = id; this.amount = amount;
            this.description = description;
            this.category = category; this.friend = friend;
        }

        public int    getId()          { return id; }
        public int    getAmount()      { return amount; }
        public String getDescription() { return description; }
        public String getCategory()    { return category; }
        public String getFriend()      { return friend; }
    }
    private boolean showLoginDialog() {

    ChoiceDialog<String> choice = new ChoiceDialog<>("Login", "Login", "Register");
    choice.setTitle("EquiSplit");
    choice.setHeaderText("Select Option");

    Optional<String> option = choice.showAndWait();
    if (option.isEmpty()) return false;

    TextInputDialog userDialog = new TextInputDialog();
    userDialog.setTitle(option.get());
    userDialog.setHeaderText("Enter Username");
    Optional<String> username = userDialog.showAndWait();
    if (username.isEmpty()) return false;

    TextInputDialog passDialog = new TextInputDialog();
    passDialog.setTitle(option.get());
    passDialog.setHeaderText("Enter Password");
    Optional<String> password = passDialog.showAndWait();
    if (password.isEmpty()) return false;

    String type = option.get().equals("Register") ? "register" : "login";
    String res = sendAuthRequest(type, username.get(), password.get());

    System.out.println("RESPONSE = [" + res + "]");

    if (type.equals("login")) {
        if (res.trim().equalsIgnoreCase("SUCCESS")) {
            loggedInUser = username.get(); // 🔥 THIS IS KEY
            return true;
        } else {
            alert("Login Failed", res, Alert.AlertType.ERROR);
            return showLoginDialog();
        }
    } else {
        // register
        alert("Register", res, Alert.AlertType.INFORMATION);
        return showLoginDialog(); // go back to login
    }
}
    private String sendAuthRequest(String type, String user, String pass) {
    try {
        URL url = new URL("http://localhost:8080/api/auth/" + type);
        HttpURLConnection con = (HttpURLConnection) url.openConnection();

        con.setRequestMethod("POST");
        con.setRequestProperty("Content-Type", "application/json");
        con.setDoOutput(true);

        String json = String.format(
            "{\"username\":\"%s\",\"password\":\"%s\"}",
            user, pass
        );

        con.getOutputStream().write(json.getBytes());

        BufferedReader br = new BufferedReader(
                new InputStreamReader(con.getInputStream())
        );

        return br.readLine();

    } catch (Exception e) {
        return "Error: " + e.getMessage();
    }
}
}
