# EquiSplit Run TODO

## 1. [PENDING] Setup MySQL DB
 - Open MySQL Workbench (connected)
 - File → Open SQL Script → `EquiSplit 2/database_setup.sql`
 - Lightning ⚡ button to run
 - Verify: `Database ready!` total_rows: 20

## 2. [IN PROGRESS] Run Backend
 - Terminal: `cd /d "c:\Users\HP\Desktop\javaproject\EquiSplit 2\equisplit-backend" ^& java -jar target\equisplitbackend-0.0.1-SNAPSHOT.jar`
 - Wait for `EquiSplit Backend running on http://localhost:8080`
 - Test: browser `http://localhost:8080/api/expenses/health` → "UP"

## 3. [PENDING] Run Frontend (EquiSplitFX)
 - `cd /d EquiSplitFX ^& mvn clean javafx:run`
 - Or VSCode/IntelliJ run MainApp.java with JavaFX VM options

## 4. [DONE] Test Full App
