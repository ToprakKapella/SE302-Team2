package com.team2.examscheduler.io;

/** Thrown when an imported file is malformed or inconsistent. The message describes the problem. */
public class ImportException extends Exception {
    private static final long serialVersionUID = 1L;

    public ImportException(String message) { super(message); }

    public ImportException(String message, Throwable cause) { super(message, cause); }
}
