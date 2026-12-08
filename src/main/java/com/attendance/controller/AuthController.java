package com.attendance.controller;

import com.attendance.auth.AuthContext;
import com.attendance.auth.AuthService;
import com.attendance.auth.Session;
import com.attendance.common.Result;
import com.attendance.dto.BindRequest;
import com.attendance.dto.LoginRequest;
import com.attendance.entity.ClassInfo;
import com.attendance.entity.User;
import com.attendance.repo.ClassInfoRepository;
import com.attendance.repo.UserRepository;
import com.attendance.service.LogService;
import com.attendance.security.CryptoUtil;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepo;
    private final ClassInfoRepository classRepo;
    private final LogService logService;
    private final CryptoUtil crypto;

    public AuthController(AuthService authService, UserRepository userRepo,
                          ClassInfoRepository classRepo, LogService logService, CryptoUtil crypto) {
        this.authService = authService;
        this.userRepo = userRepo;
        this.classRepo = classRepo;
        this.logService = logService;
        this.crypto = crypto;
    }

    @PostMapping("/login")
    public Result login(@Valid @RequestBody LoginRequest req) {
        AuthService.LoginResult result = authService.login(req.account(), req.password());
        logService.record("登录", result.name() + " 登录系统（" + roleName(result.userType()) + "）");
        return Result.ok(result);
    }

    @PostMapping("/bind")
    public Result bind(@Valid @RequestBody BindRequest req) {
        AuthService.LoginResult result = authService.bind(req.account(), req.name(), req.device());
        logService.record("身份绑定", result.name() + "（" + result.account() + "）完成微信小程序身份绑定");
        return Result.ok(result);
    }

    @PostMapping("/logout")
    public Result logout(@RequestHeader(value = "Authorization", required = false) String auth) {
        if (auth != null && auth.startsWith("Bearer ")) authService.logout(auth.substring(7));
        return Result.ok();
    }

    @GetMapping("/me")
    public Result me() {
        Session session = AuthContext.require();
        User user = userRepo.findById(session.userId()).orElseThrow();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", user.getUserId());
        map.put("name", user.getUserName());
        map.put("account", user.getUserAccount());
        map.put("userType", user.getUserType());
        map.put("roleName", roleName(user.getUserType()));
        map.put("classId", user.getClassId());
        if (user.getClassId() != null) {
            map.put("className", classRepo.findById(user.getClassId()).map(ClassInfo::getClassName).orElse(""));
        }
        map.put("phone", crypto.mask(user.getPhone()));
        map.put("bound", user.getBoundDevice() != null);
        map.put("bindTime", user.getBindTime());
        return Result.ok(map);
    }

    private String roleName(int type) {
        return switch (type) {
            case 1 -> "学生";
            case 2 -> "教师";
            default -> "管理员";
        };
    }
}
