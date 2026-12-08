package com.attendance.common;

public record Result(int code, String message, Object data) {
    public static Result ok(Object data) {
        return new Result(0, "ok", data);
    }

    public static Result ok() {
        return new Result(0, "ok", null);
    }

    public static Result fail(String message) {
        return new Result(1, message, null);
    }
}
