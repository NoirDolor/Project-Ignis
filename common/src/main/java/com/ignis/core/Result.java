package com.ignis.core;

/** Outcome of an Ignis operation: ok = it worked, message = what to tell the player. */
public record Result(boolean ok, String message) {

    public static Result success(String message) {
        return new Result(true, message);
    }

    public static Result failure(String message) {
        return new Result(false, message);
    }
}
