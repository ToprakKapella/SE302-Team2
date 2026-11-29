package com.team2.examscheduler.model;

/** A classroom with a name and a seat capacity. */
public final class Classroom {
    private String name;
    private int capacity;

    public Classroom(String name, int capacity) {
        setName(name);
        setCapacity(capacity);
    }

    public String getName() { return name; }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Classroom name must not be empty.");
        }
        this.name = name.trim();
    }

    public int getCapacity() { return capacity; }

    public void setCapacity(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity of a classroom must be positive.");
        }
        this.capacity = capacity;
    }

    @Override
    public String toString() { return name + " (" + capacity + ")"; }
}
