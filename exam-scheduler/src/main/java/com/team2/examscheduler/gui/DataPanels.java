package com.team2.examscheduler.gui;

import com.team2.examscheduler.model.Classroom;
import com.team2.examscheduler.model.Course;
import com.team2.examscheduler.model.DataStore;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.control.SplitPane;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * The Classrooms and Courses tabs of the main window: tables of the data and the buttons that add, edit and remove
 * classrooms, courses and registrations (Functional Requirements 4-6, Section 3.1 "Editing" and Section 4.1).
 * Every change calls one method of DataStore or Course; on success onChange runs (MainFrame discards the schedule and
 * refreshes), on failure the message is shown in an error dialog and nothing is changed.
 */
final class DataPanels {
    private final DataStore store;
    private final Runnable onChange;
    private final List<Button> dataButtons;

    private final TableView<String[]> roomTable = table("Classroom", "Capacity");
    private final TableView<String[]> courseTable = table("Course", "Students");
    private final ListView<String> studentList = new ListView<>();

    /**
     * @param store       the data of the application
     * @param onChange    called after every successful change
     * @param dataButtons every button created here is added to this list, so MainFrame can disable them while generating
     */
    DataPanels(DataStore store, Runnable onChange, List<Button> dataButtons) {
        this.store = store;
        this.onChange = onChange;
        this.dataButtons = dataButtons;
    }

    private static TableView<String[]> table(String... cols) {
        TableView<String[]> t = new TableView<>();
        for (int i = 0; i < cols.length; i++) {
            final int idx = i;
            TableColumn<String[], String> c = new TableColumn<>(cols[i]);
            c.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue()[idx]));
            c.setSortable(false);
            t.getColumns().add(c);
        }
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return t;
    }

    private static void error(String m) { new Alert(Alert.AlertType.ERROR, m).showAndWait(); }

    // ---------- classrooms ----------
    /** Content of the Classrooms tab (Section 4.1). */
    BorderPane roomsPanel() {
        Button add = new Button("Add"), edit = new Button("Edit"), rem = new Button("Remove");
        add.setOnAction(e -> ask("Add classroom", new String[]{"Name:", "Capacity:"}, new String[]{"", ""}, v -> {
            store.addClassroom(new Classroom(v[0].trim(), Integer.parseInt(v[1].trim())));
            onChange.run();
        }));
        edit.setOnAction(e -> {
            String[] r = roomTable.getSelectionModel().getSelectedItem();
            if (r == null) { error("Select a classroom first."); return; }
            ask("Edit classroom", new String[]{"Name:", "Capacity:"}, new String[]{r[0], r[1]}, v -> {
                store.renameClassroom(r[0], v[0].trim(), Integer.parseInt(v[1].trim()));
                onChange.run();
            });
        });
        rem.setOnAction(e -> {
            String[] r = roomTable.getSelectionModel().getSelectedItem();
            if (r == null) { error("Select a classroom first."); return; }
            store.removeClassroom(r[0]);
            onChange.run();
        });
        dataButtons.addAll(Arrays.asList(add, edit, rem));
        return panel(roomTable, new HBox(8, add, edit, rem));
    }

    // ---------- courses ----------
    /** Content of the Courses tab (Section 4.1). */
    BorderPane coursesPanel() {
        courseTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> refreshStudents());
        Button add = new Button("Add"), ren = new Button("Rename"), rem = new Button("Remove");
        add.setOnAction(e -> ask("Add course", new String[]{"Code:"}, new String[]{""}, v -> {
            store.addCourse(new Course(v[0].trim()));
            onChange.run();
        }));
        ren.setOnAction(e -> {
            String code = selectedCourse();
            if (code == null) return;
            ask("Rename course", new String[]{"Code:"}, new String[]{code}, v -> {
                String newCode = v[0].trim();
                store.renameCourse(code, newCode);
                reselect = newCode;
                onChange.run();
            });
        });
        rem.setOnAction(e -> {
            String code = selectedCourse();
            if (code == null) return;
            store.removeCourse(code);
            onChange.run();
        });
        Button addS = new Button("Add student"), remS = new Button("Remove student");
        addS.setOnAction(e -> {
            String code = selectedCourse();
            if (code == null) return;
            ask("Add student", new String[]{"Student ID:"}, new String[]{""}, v -> {
                String id = v[0].trim();
                if (id.isEmpty()) throw new IllegalArgumentException("Student ID cannot be empty.");
                if (!store.getCourse(code).addStudent(id)) throw new IllegalArgumentException("Student already registered.");
                onChange.run();
            });
        });
        remS.setOnAction(e -> {
            String code = selectedCourse();
            String s = studentList.getSelectionModel().getSelectedItem();
            if (code == null || s == null) { error("Select a course and a student."); return; }
            store.getCourse(code).removeStudent(s);
            onChange.run();
        });
        dataButtons.addAll(Arrays.asList(add, ren, rem, addS, remS));
        BorderPane left = panel(courseTable, new HBox(8, add, ren, rem));
        BorderPane right = panel(studentList, new HBox(8, addS, remS));
        right.setTop(new Label("Students of the selected course"));
        SplitPane sp = new SplitPane(left, right);
        return new BorderPane(sp);
    }

    private String selectedCourse() {
        String[] r = courseTable.getSelectionModel().getSelectedItem();
        if (r == null) { error("Select a course first."); return null; }
        return r[0];
    }

    private static BorderPane panel(javafx.scene.Node center, HBox buttons) {
        BorderPane p = new BorderPane(center);
        buttons.setPadding(new Insets(8));
        p.setBottom(buttons);
        return p;
    }

    /** Course code to select after the next refresh (set by Rename, because the old code no longer exists). */
    private String reselect;

    /** Fills the two tables and the student list again from the DataStore; the selected course stays selected. */
    void refresh() {
        String[] sel = courseTable.getSelectionModel().getSelectedItem();
        String keep = reselect != null ? reselect : (sel == null ? null : sel[0]);
        reselect = null;
        roomTable.getItems().clear();
        for (Classroom c : store.getClassrooms()) roomTable.getItems().add(new String[]{c.getName(), String.valueOf(c.getCapacity())});
        courseTable.getItems().clear();
        for (Course c : store.getCourses()) courseTable.getItems().add(new String[]{c.getCode(), String.valueOf(c.size())});
        if (keep != null) {
            for (String[] r : courseTable.getItems()) {
                if (r[0].equals(keep)) { courseTable.getSelectionModel().select(r); break; }
            }
        }
        refreshStudents();
    }

    private void refreshStudents() {
        studentList.getItems().clear();
        String[] r = courseTable.getSelectionModel().getSelectedItem();
        if (r == null) return;
        Course c = store.getCourse(r[0]);
        if (c != null) studentList.getItems().addAll(new TreeSet<>(c.getStudents()));
    }

    /** Shows a small form dialog; the action runs on OK and its errors are shown to the user. */
    private static void ask(String title, String[] labels, String[] initial, java.util.function.Consumer<String[]> action) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle(title);
        GridPane g = new GridPane();
        g.setHgap(8); g.setVgap(8); g.setPadding(new Insets(12));
        TextField[] fields = new TextField[labels.length];
        for (int i = 0; i < labels.length; i++) {
            fields[i] = new TextField(initial[i]);
            g.addRow(i, new Label(labels[i]), fields[i]);
        }
        d.getDialogPane().setContent(g);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Optional<ButtonType> res = d.showAndWait();
        if (!res.isPresent() || res.get() != ButtonType.OK) return;
        String[] v = new String[labels.length];
        for (int i = 0; i < v.length; i++) v[i] = fields[i].getText();
        try { action.accept(v); }
        catch (NumberFormatException ex) { error("Please enter a whole number for the capacity."); }
        catch (RuntimeException ex) { error(ex.getMessage()); }
    }
}
