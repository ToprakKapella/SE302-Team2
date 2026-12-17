package com.team2.examscheduler.gui;

import com.team2.examscheduler.constraints.ConstraintChecker;
import com.team2.examscheduler.io.CsvImporter;
import com.team2.examscheduler.io.ImportException;
import com.team2.examscheduler.model.*;
import com.team2.examscheduler.scheduler.ExamScheduler;
import com.team2.examscheduler.views.ScheduleViews;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.web.WebView;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Main window of the Exam Scheduler (JavaFX). */
public final class MainFrame extends Application {
    private final DataStore store = new DataStore();
    private Schedule schedule;
    private Stage stage;

    private final Spinner<Integer> days = new Spinner<>(1, 60, 10);
    private final Spinner<Integer> slots = new Spinner<>(1, 20, 4);
    private final ComboBox<ExamScheduler.Goal> goal = new ComboBox<>(FXCollections.observableArrayList(ExamScheduler.Goal.values()));
    private final TextArea status = new TextArea();
    private final ComboBox<String> viewKind = new ComboBox<>(FXCollections.observableArrayList(
            "By classroom", "By student", "By course", "By day"));
    private final ComboBox<String> viewKey = new ComboBox<>();
    /** All items of the item box; the box shows them through a filter (the student view filters while typing). */
    private final ObservableList<String> viewKeySource = FXCollections.observableArrayList();
    private final FilteredList<String> viewKeyFiltered = new FilteredList<>(viewKeySource, k -> true);
    /** True while refreshViewKeys() changes the item box, so that this change is not taken as typing. */
    private boolean updatingViewKeys;
    /** Generate, the import menu items and every control that changes the data: disabled while generating. */
    private final List<Button> dataButtons = new ArrayList<>();
    private final List<MenuItem> importItems = new ArrayList<>();
    /** Classrooms and Courses tabs (editing the data). */
    private final DataPanels dataPanels = new DataPanels(store, this::changed, dataButtons);
    private final TableView<String[]> viewTable = new TableView<>();

    /** Opens the window (called by Main when no command-line arguments are given). */
    public static void launch() { Application.launch(MainFrame.class); }

    @Override
    public void start(Stage primary) {
        stage = primary;
        TabPane tabs = new TabPane(
                tab("Classrooms", dataPanels.roomsPanel()), tab("Courses", dataPanels.coursesPanel()),
                tab("Schedule", schedulePanel()), tab("Views", viewsPanel()));
        tabs.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> refreshViewKeys());
        BorderPane root = new BorderPane(tabs);
        root.setTop(menu());
        stage.setTitle("Exam Scheduler - Team 2");
        stage.setScene(new Scene(root, 900, 600));
        stage.show();
    }

    private static Tab tab(String title, javafx.scene.Node n) { Tab t = new Tab(title, n); t.setClosable(false); return t; }

    private static void setColumns(TableView<String[]> t, String... cols) {
        t.getColumns().clear();
        for (int i = 0; i < cols.length; i++) {
            final int idx = i;
            TableColumn<String[], String> c = new TableColumn<>(cols[i]);
            c.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue()[idx]));
            c.setSortable(false);
            // share the width evenly; set directly instead of CONSTRAINED_RESIZE_POLICY, which gives wrong widths
            // in JavaFX 20+ when the columns are replaced (Views tab, bundled JavaFX 21)
            c.prefWidthProperty().bind(t.widthProperty().subtract(20).divide(cols.length));
            t.getColumns().add(c);
        }
    }

    // ---------- menu ----------
    private MenuBar menu() {
        Menu file = new Menu("File");
        importItems.add(item("Import classrooms...", () -> importFile(0)));
        importItems.add(item("Import registrations...", () -> importFile(1)));
        importItems.add(item("Import student list...", () -> importFile(2)));
        file.getItems().addAll(importItems);
        file.getItems().addAll(new SeparatorMenuItem(), item("Exit", Platform::exit));
        Menu help = new Menu("Help");
        help.getItems().add(item("Help contents", this::showHelp));
        return new MenuBar(file, help);
    }

    private static MenuItem item(String text, Runnable r) { MenuItem i = new MenuItem(text); i.setOnAction(e -> r.run()); return i; }

    private void showHelp() {
        String html;
        try (InputStream in = MainFrame.class.getResourceAsStream("/help.html")) {
            html = in == null ? "<html>Help file not found.</html>" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            html = "<html>Help file could not be read.</html>";
        }
        WebView w = new WebView();
        w.getEngine().loadContent(helpText(html));
        Stage s = new Stage();
        s.setTitle("Help");
        s.setScene(new Scene(w, 600, 420));
        s.show();
    }

    /**
     * Prepares help.html for the WebView: removes CR (the jar built on Windows has CR LF line ends) and turns the line
     * ends outside {@code <pre>} into spaces, because the WebView on Windows showed a box at line ends inside a paragraph.
     */
    static String helpText(String html) {
        String s = html.replace("\r", "");
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            int start = s.indexOf("<pre>", i);
            if (start < 0) { out.append(s.substring(i).replace('\n', ' ')); break; }
            int end = s.indexOf("</pre>", start);
            end = end < 0 ? s.length() : end + "</pre>".length();
            out.append(s.substring(i, start).replace('\n', ' ')).append(s, start, end);
            i = end;
        }
        return out.toString();
    }

    // ---------- import ----------
    private void importFile(int kind) {
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv", "*.txt"));
        File f = fc.showOpenDialog(stage);
        if (f == null) return;
        try {
            if (kind == 0) store.replaceClassrooms(CsvImporter.readClassrooms(f.toPath()));
            else if (kind == 1) store.replaceCourses(CsvImporter.readRegistrations(f.toPath()));
            else store.replaceStudentList(CsvImporter.readStudentList(f.toPath()));
            schedule = null;
            refreshTables();
            String msg = "Imported " + f.getName() + ".";
            String warning = null;
            if (kind != 0 && store.hasStudentList() && !store.getCourses().isEmpty()) {
                List<String> unknown = store.unknownStudents();
                if (!unknown.isEmpty()) {
                    warning = "Warning: " + unknown.size() + " registered student(s) are not in the student list, e.g. "
                            + unknown.get(0) + ".";
                    msg += " " + warning;
                }
            }
            status.setText(msg);
            // the user may be on any tab, so the warning is also shown in an information dialog (Section 3.1)
            if (warning != null) new Alert(Alert.AlertType.INFORMATION, msg).showAndWait();
        } catch (ImportException ex) {
            error("Import failed (nothing was changed):\n" + ex.getMessage());
        } catch (RuntimeException ex) {
            error("Import failed: " + ex.getMessage());
        }
    }

    private void error(String m) { new Alert(Alert.AlertType.ERROR, m).showAndWait(); }

    // ---------- schedule ----------
    private BorderPane schedulePanel() {
        days.setEditable(true); slots.setEditable(true);
        days.setPrefWidth(80); slots.setPrefWidth(80);
        goal.getSelectionModel().selectFirst();
        Button gen = new Button("Generate");
        gen.setOnAction(e -> generate());
        dataButtons.add(gen);
        HBox top = new HBox(8, new Label("Days:"), days, new Label("Slots per day:"), slots, new Label("Goal:"), goal, gen);
        top.setPadding(new Insets(8));
        status.setEditable(false);
        status.setWrapText(true);
        status.setText("Import data, choose the exam period and press Generate.");
        BorderPane p = new BorderPane(status);
        p.setTop(top);
        return p;
    }

    private void generate() {
        List<Course> courses = store.getCourses();
        List<Classroom> rooms = store.getClassrooms();
        if (courses.isEmpty() || rooms.isEmpty()) { error("Please load classrooms and registrations first."); return; }
        days.increment(0); slots.increment(0); // commit typed values
        ExamPeriod period = new ExamPeriod(days.getValue(), slots.getValue());
        ExamScheduler.Goal g = goal.getValue();
        status.setText("Generating...");
        setGenerating(true);
        Task<ExamScheduler.Result> task = new Task<ExamScheduler.Result>() {
            @Override protected ExamScheduler.Result call() {
                return new ExamScheduler().generate(courses, rooms, period, g, 20_000);
            }
        };
        task.setOnSucceeded(e -> {
            ExamScheduler.Result r = task.getValue();
            if (r.isSuccess()) {
                List<String> v = ConstraintChecker.check(r.getSchedule(), courses, rooms);
                if (v.isEmpty()) { schedule = r.getSchedule(); status.setText(r.getMessage() + " Open the Views tab to see it."); }
                else { schedule = null; status.setText("Internal error, schedule rejected: " + v.get(0)); }
            } else {
                schedule = null; // no valid schedule: back to DataReady, the old schedule is not shown any more (Section 3)
                status.setText(r.getMessage());
            }
            setGenerating(false);
            refreshViewKeys();
        });
        task.setOnFailed(e -> {
            schedule = null;
            setGenerating(false);
            status.setText("Generation failed: " + task.getException().getMessage());
            refreshViewKeys();
        });
        Thread t = new Thread(task, "scheduler");
        t.setDaemon(true);
        t.start();
    }

    /** While the search runs, Generate and the data-changing controls are disabled (Section 4.2). */
    private void setGenerating(boolean on) {
        for (Button b : dataButtons) b.setDisable(on);
        for (MenuItem i : importItems) i.setDisable(on);
        days.setDisable(on);
        slots.setDisable(on);
        goal.setDisable(on);
    }

    // ---------- views ----------
    private BorderPane viewsPanel() {
        viewKind.getSelectionModel().selectFirst();
        viewKind.setOnAction(e -> refreshViewKeys());
        viewKey.setItems(viewKeyFiltered);
        viewKey.setPrefWidth(180);
        viewKey.setOnAction(e -> refreshView());
        // student view: typing filters the list to the IDs that contain the typed text (Section 3.4)
        viewKey.getEditor().textProperty().addListener((o, oldText, text) -> {
            if (updatingViewKeys || !viewKey.isEditable() || text == null) return;
            Platform.runLater(() -> {
                if (updatingViewKeys || !text.equals(viewKey.getEditor().getText())) return;   // already changed again
                if (text.equals(viewKey.getSelectionModel().getSelectedItem())) return;       // an entry was chosen
                String t = text.trim();
                TextField editor = viewKey.getEditor();
                int caret = editor.getCaretPosition();
                updatingViewKeys = true;   // filtering may drop the selected entry; keep what the user typed
                try {
                    viewKeyFiltered.setPredicate(k -> t.isEmpty() || k.contains(t));
                    if (!text.equals(editor.getText())) {
                        editor.setText(text);
                        editor.positionCaret(Math.min(caret, text.length()));
                    }
                } finally {
                    updatingViewKeys = false;
                }
                if (viewKey.isFocused() && !viewKeyFiltered.isEmpty()) viewKey.show();
            });
        });
        viewTable.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY); // widths are set in setColumns
        Label viewLabel = new Label("View"), itemLabel = new Label("Item");
        HBox top = new HBox(8, viewLabel, viewKind, itemLabel, viewKey);
        top.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        top.setPadding(new Insets(8));
        BorderPane p = new BorderPane(viewTable);
        p.setTop(top);
        return p;
    }

    private void refreshViewKeys() {
        updatingViewKeys = true;
        try {
            fillViewKeys();
        } finally {
            updatingViewKeys = false;
        }
        refreshView();
    }

    /** Fills the item box for the chosen view type and selects its first item (Section 3.4). */
    private void fillViewKeys() {
        int kind = viewKind.getSelectionModel().getSelectedIndex();
        viewKey.setEditable(kind == 1);          // only the student box is editable
        viewKey.setDisable(kind == 2);           // the course view has no item
        viewKeyFiltered.setPredicate(k -> true);
        List<String> keys = new ArrayList<>();
        viewTable.setPlaceholder(null);
        if (schedule == null) {
            viewKeySource.clear();
            viewKey.setValue(null);
            setColumns(viewTable, "No schedule generated yet");
            viewTable.getItems().clear();
            return;
        }
        if (kind == 0) for (Classroom c : store.getClassrooms()) keys.add(c.getName());
        else if (kind == 1) keys.addAll(new TreeSet<>(store.registeredStudents()));
        else if (kind == 3) for (int d = 1; d <= schedule.getPeriod().getDays(); d++) keys.add("Day " + d);
        viewKeySource.setAll(keys);
        if (keys.isEmpty()) viewKey.setValue(null);
        else viewKey.getSelectionModel().selectFirst();
    }

    private void refreshView() {
        if (schedule == null) return;
        int kind = viewKind.getSelectionModel().getSelectedIndex();
        String key = viewKey.getValue();
        String[] cols; List<String[]> rows = new ArrayList<>();
        if (kind == 0) { cols = ScheduleViews.CLASSROOM_COLUMNS; if (key != null) rows = ScheduleViews.forClassroom(schedule, key); }
        else if (kind == 1) {
            cols = ScheduleViews.STUDENT_COLUMNS;
            if (key != null) key = key.trim();
            if (key != null && !key.isEmpty()) {
                rows = ScheduleViews.forStudent(schedule, store.getCourses(), key);
                // a typed ID that is not registered to any course gives an empty table with this text (Section 3.4)
                viewTable.setPlaceholder(rows.isEmpty()
                        ? new Label("Student " + key + " is not registered to any course.") : null);
            }
        }
        else if (kind == 2) { cols = ScheduleViews.COURSE_COLUMNS; rows = ScheduleViews.forCourses(schedule); }
        else { cols = ScheduleViews.DAY_COLUMNS; if (key != null && key.matches("Day \\d+")) rows = ScheduleViews.forDay(schedule, Integer.parseInt(key.substring(4))); }
        setColumns(viewTable, cols);
        viewTable.setItems(FXCollections.observableArrayList(rows));
    }

    // ---------- helpers ----------
    private void changed() { schedule = null; refreshTables(); status.setText("Data changed - generate the schedule again."); }

    private void refreshTables() {
        dataPanels.refresh();
        refreshViewKeys();
    }

}
