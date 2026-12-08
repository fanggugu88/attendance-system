package com.attendance.service;

import com.attendance.auth.AuthContext;
import com.attendance.auth.Session;
import com.attendance.entity.SysLog;
import com.attendance.repo.SysLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class LogService {

    private final SysLogRepository logRepository;

    public LogService(SysLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    public void record(String operation, String content) {
        SysLog log = new SysLog();
        log.setOperation(operation);
        log.setContent(content);
        Session session = AuthContext.get();
        if (session != null) {
            log.setUserId(session.userId());
            log.setUserName(session.name());
        } else {
            log.setUserName("匿名");
        }
        log.setIp(clientIp());
        logRepository.save(log);
    }

    public static String clientIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return "";
            HttpServletRequest request = attrs.getRequest();
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
            String real = request.getHeader("X-Real-IP");
            if (real != null && !real.isBlank()) return real;
            return request.getRemoteAddr();
        } catch (Exception e) {
            return "";
        }
    }
}
