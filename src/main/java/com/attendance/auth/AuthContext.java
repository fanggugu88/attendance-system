package com.attendance.auth;

import com.attendance.common.ApiException;

public final class AuthContext {

    private static final ThreadLocal<Session> HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(Session session) {
        HOLDER.set(session);
    }

    public static Session get() {
        return HOLDER.get();
    }

    public static Session require() {
        Session s = HOLDER.get();
        if (s == null) throw new ApiException(401, "未登录或登录已过期");
        return s;
    }

    public static void requireRole(int... roles) {
        Session s = require();
        for (int r : roles) {
            if (s.role() == r) return;
        }
        throw new ApiException(403, "无权执行该操作");
    }

    public static void clear() {
        HOLDER.remove();
    }
}
