package com.attendance.auth;

import com.attendance.common.ApiException;
import com.attendance.entity.User;
import com.attendance.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final long tokenMillis;

    public AuthService(UserRepository userRepository, @Value("${app.token-hours:12}") long tokenHours) {
        this.userRepository = userRepository;
        this.tokenMillis = tokenHours * 3600_000L;
    }

    public PasswordEncoder encoder() {
        return encoder;
    }

    public record LoginResult(String token, Long userId, String name, String account, Integer userType, Long classId) {
    }

    public LoginResult login(String account, String password) {
        User user = userRepository.findByUserAccount(account)
                .orElseThrow(() -> new ApiException(401, "账号或密码错误"));
        if (!encoder.matches(password, user.getPassword())) {
            throw new ApiException(401, "账号或密码错误");
        }
        Session session = createSession(user);
        return new LoginResult(session.token(), user.getUserId(), user.getUserName(),
                user.getUserAccount(), user.getUserType(), user.getClassId());
    }

    @Transactional
    public LoginResult bind(String account, String name, String device) {
        User user = userRepository.findByUserAccount(account)
                .orElseThrow(() -> new ApiException(404, "学号不存在，请联系管理员"));
        if (user.getUserType() != 1) {
            throw new ApiException(400, "该账号不是学生账号");
        }
        if (!user.getUserName().equals(name)) {
            throw new ApiException(400, "学号与姓名不匹配，请核对后重试");
        }
        if (device == null || device.isBlank()) {
            throw new ApiException(400, "无法识别设备，请更换浏览器或小程序重试");
        }
        if (user.getBoundDevice() != null && !user.getBoundDevice().equals(device)) {
            throw new ApiException(409, "该学号已绑定其他设备，禁止多设备代签；如更换手机请联系管理员解绑");
        }
        if (user.getBoundDevice() == null) {
            user.setBoundDevice(device);
            user.setBindTime(LocalDateTime.now());
            user.setOpenId("wx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
            userRepository.save(user);
        }
        Session session = createSession(user);
        return new LoginResult(session.token(), user.getUserId(), user.getUserName(),
                user.getUserAccount(), user.getUserType(), user.getClassId());
    }

    private Session createSession(User user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        Session session = new Session(token, user.getUserId(), user.getUserType(),
                user.getUserName(), user.getUserAccount(), System.currentTimeMillis() + tokenMillis);
        sessions.put(token, session);
        return session;
    }

    public Session resolve(String token) {
        if (token == null || token.isBlank()) return null;
        Session session = sessions.get(token);
        if (session == null) return null;
        if (session.expiresAt() < System.currentTimeMillis()) {
            sessions.remove(token);
            return null;
        }
        Session renewed = new Session(session.token(), session.userId(), session.role(),
                session.name(), session.account(), System.currentTimeMillis() + tokenMillis);
        sessions.put(token, renewed);
        return renewed;
    }

    public void logout(String token) {
        if (token != null) sessions.remove(token);
    }

    public Optional<User> user(Long id) {
        return userRepository.findById(id);
    }
}
