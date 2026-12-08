package com.attendance.controller;

import com.attendance.auth.AuthContext;
import com.attendance.common.ApiException;
import com.attendance.common.Result;
import com.attendance.dto.ClassSaveRequest;
import com.attendance.dto.CourseSaveRequest;
import com.attendance.dto.RestoreRequest;
import com.attendance.dto.UserSaveRequest;
import com.attendance.entity.*;
import com.attendance.repo.*;
import com.attendance.service.BackupService;
import com.attendance.service.LogService;
import com.attendance.service.TaskService;
import com.attendance.security.CryptoUtil;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserRepository userRepo;
    private final ClassInfoRepository classRepo;
    private final CourseRepository courseRepo;
    private final CourseClassRepository courseClassRepo;
    private final AttendanceTaskRepository taskRepo;
    private final AttendanceRecordRepository recordRepo;
    private final SysLogRepository logRepo;
    private final TaskService taskService;
    private final BackupService backupService;
    private final LogService logService;
    private final CryptoUtil crypto;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AdminController(UserRepository userRepo, ClassInfoRepository classRepo, CourseRepository courseRepo,
                           CourseClassRepository courseClassRepo, AttendanceTaskRepository taskRepo,
                           AttendanceRecordRepository recordRepo, SysLogRepository logRepo,
                           TaskService taskService, BackupService backupService, LogService logService,
                           CryptoUtil crypto) {
        this.userRepo = userRepo;
        this.classRepo = classRepo;
        this.courseRepo = courseRepo;
        this.courseClassRepo = courseClassRepo;
        this.taskRepo = taskRepo;
        this.recordRepo = recordRepo;
        this.logRepo = logRepo;
        this.taskService = taskService;
        this.backupService = backupService;
        this.logService = logService;
        this.crypto = crypto;
    }

    // ==================== 概览 ====================

    @GetMapping("/stats")
    public Result stats() {
        AuthContext.requireRole(3);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("students", userRepo.countByUserType(1));
        map.put("teachers", userRepo.countByUserType(2));
        map.put("classes", classRepo.count());
        map.put("courses", courseRepo.count());
        map.put("tasks", taskRepo.count());
        map.put("runningTasks", taskRepo.countByTaskStatus(TaskService.STATUS_RUNNING));
        map.put("todaySigned", recordRepo.countBySignStatusAndSignTimeBetween(1,
                LocalDate.now().atStartOfDay(), LocalDateTime.now()));
        return Result.ok(map);
    }

    // ==================== 用户管理 ====================

    @GetMapping("/users")
    public Result users(@RequestParam(required = false) Integer type,
                        @RequestParam(required = false) String keyword) {
        AuthContext.requireRole(3);
        List<User> users = type == null ? userRepo.findAll() : userRepo.findByUserTypeOrderByUserAccountAsc(type);
        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : users) {
            if (keyword != null && !keyword.isBlank()
                    && !u.getUserName().contains(keyword) && !u.getUserAccount().contains(keyword)) {
                continue;
            }
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("userId", u.getUserId());
            map.put("userName", u.getUserName());
            map.put("userAccount", u.getUserAccount());
            map.put("userType", u.getUserType());
            map.put("typeText", roleName(u.getUserType()));
            map.put("phone", crypto.decrypt(u.getPhone()));
            map.put("classId", u.getClassId());
            map.put("className", u.getClassId() == null ? "" :
                    classRepo.findById(u.getClassId()).map(ClassInfo::getClassName).orElse(""));
            map.put("bound", u.getBoundDevice() != null);
            map.put("bindTime", u.getBindTime() == null ? null : u.getBindTime().toString());
            result.add(map);
        }
        result.sort((a, b) -> ((String) a.get("userAccount")).compareTo((String) b.get("userAccount")));
        return Result.ok(result);
    }

    @PostMapping("/users")
    public Result createUser(@Valid @RequestBody UserSaveRequest req) {
        AuthContext.requireRole(3);
        if (userRepo.existsByUserAccount(req.userAccount())) {
            throw new ApiException(400, "学号/工号已存在");
        }
        if (req.userType() == 1 && req.classId() == null) {
            throw new ApiException(400, "学生必须指定班级");
        }
        User user = new User();
        user.setUserName(req.userName());
        user.setUserAccount(req.userAccount());
        user.setUserType(req.userType());
        user.setPhone(crypto.encrypt(req.phone()));
        user.setClassId(req.userType() == 1 ? req.classId() : null);
        user.setPassword(encoder.encode(req.password() == null || req.password().isBlank()
                ? "123456" : req.password()));
        userRepo.save(user);
        logService.record("用户管理", "新增" + roleName(req.userType()) + "：" + req.userName() + "（" + req.userAccount() + "）");
        return Result.ok(user.getUserId());
    }

    @PutMapping("/users/{id}")
    public Result updateUser(@PathVariable Long id, @Valid @RequestBody UserSaveRequest req) {
        AuthContext.requireRole(3);
        User user = userRepo.findById(id).orElseThrow(() -> new ApiException(404, "用户不存在"));
        userRepo.findByUserAccount(req.userAccount())
                .filter(u -> !u.getUserId().equals(id))
                .ifPresent(u -> {
                    throw new ApiException(400, "学号/工号已存在");
                });
        user.setUserName(req.userName());
        user.setUserAccount(req.userAccount());
        user.setUserType(req.userType());
        user.setPhone(crypto.encrypt(req.phone()));
        user.setClassId(req.userType() == 1 ? req.classId() : null);
        if (req.password() != null && !req.password().isBlank()) {
            user.setPassword(encoder.encode(req.password()));
        }
        userRepo.save(user);
        logService.record("用户管理", "修改" + roleName(req.userType()) + "：" + req.userName() + "（" + req.userAccount() + "）");
        return Result.ok();
    }

    @DeleteMapping("/users/{id}")
    public Result deleteUser(@PathVariable Long id) {
        AuthContext.requireRole(3);
        if (AuthContext.require().userId().equals(id)) throw new ApiException(400, "不能删除当前登录账号");
        User user = userRepo.findById(id).orElseThrow(() -> new ApiException(404, "用户不存在"));
        if (user.getUserType() == 1 && recordRepo.existsByStudentId(id)) {
            throw new ApiException(400, "该学生已有签到记录，不能删除");
        }
        if (user.getUserType() == 2 && courseRepo.countByTeacherId(id) > 0) {
            throw new ApiException(400, "该教师仍有授课课程，不能删除");
        }
        userRepo.delete(user);
        logService.record("用户管理", "删除用户：" + user.getUserName() + "（" + user.getUserAccount() + "）");
        return Result.ok();
    }

    @PostMapping("/users/{id}/unbind")
    public Result unbind(@PathVariable Long id) {
        AuthContext.requireRole(3);
        User user = userRepo.findById(id).orElseThrow(() -> new ApiException(404, "用户不存在"));
        user.setBoundDevice(null);
        user.setBindTime(null);
        user.setOpenId(null);
        userRepo.save(user);
        logService.record("设备解绑", "解除学生设备绑定：" + user.getUserName() + "（" + user.getUserAccount() + "）");
        return Result.ok();
    }

    // ==================== 班级管理 ====================

    @GetMapping("/classes")
    public Result classes() {
        AuthContext.requireRole(3);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ClassInfo c : classRepo.findAllByOrderByClassIdAsc()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("classId", c.getClassId());
            map.put("className", c.getClassName());
            map.put("grade", c.getGrade());
            map.put("major", c.getMajor());
            map.put("studentCount", userRepo.countByUserTypeAndClassId(1, c.getClassId()));
            result.add(map);
        }
        return Result.ok(result);
    }

    @PostMapping("/classes")
    public Result createClass(@Valid @RequestBody ClassSaveRequest req) {
        AuthContext.requireRole(3);
        ClassInfo c = new ClassInfo();
        c.setClassName(req.className());
        c.setGrade(req.grade());
        c.setMajor(req.major());
        classRepo.save(c);
        logService.record("班级管理", "新增班级：" + req.className());
        return Result.ok(c.getClassId());
    }

    @PutMapping("/classes/{id}")
    public Result updateClass(@PathVariable Long id, @Valid @RequestBody ClassSaveRequest req) {
        AuthContext.requireRole(3);
        ClassInfo c = classRepo.findById(id).orElseThrow(() -> new ApiException(404, "班级不存在"));
        c.setClassName(req.className());
        c.setGrade(req.grade());
        c.setMajor(req.major());
        classRepo.save(c);
        logService.record("班级管理", "修改班级：" + req.className());
        return Result.ok();
    }

    @DeleteMapping("/classes/{id}")
    public Result deleteClass(@PathVariable Long id) {
        AuthContext.requireRole(3);
        if (userRepo.countByClassId(id) > 0) throw new ApiException(400, "该班级仍有学生，不能删除");
        if (taskRepo.countByClassId(id) > 0) throw new ApiException(400, "该班级已有签到任务，不能删除");
        ClassInfo c = classRepo.findById(id).orElseThrow(() -> new ApiException(404, "班级不存在"));
        classRepo.delete(c);
        logService.record("班级管理", "删除班级：" + c.getClassName());
        return Result.ok();
    }

    // ==================== 课程管理 ====================

    @GetMapping("/courses")
    public Result courses() {
        AuthContext.requireRole(3);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Course c : courseRepo.findAllByOrderByCourseIdAsc()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("courseId", c.getCourseId());
            map.put("courseName", c.getCourseName());
            map.put("teacherId", c.getTeacherId());
            map.put("teacherName", taskService.teacherName(c.getCourseId()));
            map.put("courseDesc", c.getCourseDesc());
            List<Map<String, Object>> classes = new ArrayList<>();
            for (CourseClass cc : courseClassRepo.findByCourseId(c.getCourseId())) {
                classRepo.findById(cc.getClassId()).ifPresent(clazz -> {
                    Map<String, Object> cm = new LinkedHashMap<>();
                    cm.put("classId", clazz.getClassId());
                    cm.put("className", clazz.getClassName());
                    classes.add(cm);
                });
            }
            map.put("classes", classes);
            map.put("classIds", classes.stream().map(m -> m.get("classId")).toList());
            map.put("taskCount", taskRepo.countByCourseId(c.getCourseId()));
            result.add(map);
        }
        return Result.ok(result);
    }

    @GetMapping("/teachers")
    public Result teachers() {
        AuthContext.requireRole(3);
        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : userRepo.findByUserTypeOrderByUserAccountAsc(2)) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("userId", u.getUserId());
            map.put("name", u.getUserName());
            map.put("account", u.getUserAccount());
            result.add(map);
        }
        return Result.ok(result);
    }

    @PostMapping("/courses")
    public Result createCourse(@Valid @RequestBody CourseSaveRequest req) {
        AuthContext.requireRole(3);
        User teacher = userRepo.findById(req.teacherId())
                .orElseThrow(() -> new ApiException(404, "授课教师不存在"));
        if (teacher.getUserType() != 2) throw new ApiException(400, "所选用户不是教师");
        Course c = new Course();
        c.setCourseName(req.courseName());
        c.setTeacherId(req.teacherId());
        c.setCourseDesc(req.courseDesc());
        courseRepo.save(c);
        saveMappings(c.getCourseId(), req.classIds());
        logService.record("课程管理", "新增课程：" + req.courseName());
        return Result.ok(c.getCourseId());
    }

    @PutMapping("/courses/{id}")
    @Transactional
    public Result updateCourse(@PathVariable Long id, @Valid @RequestBody CourseSaveRequest req) {
        AuthContext.requireRole(3);
        Course c = courseRepo.findById(id).orElseThrow(() -> new ApiException(404, "课程不存在"));
        c.setCourseName(req.courseName());
        c.setTeacherId(req.teacherId());
        c.setCourseDesc(req.courseDesc());
        courseRepo.save(c);
        courseClassRepo.deleteByCourseId(id);
        saveMappings(id, req.classIds());
        logService.record("课程管理", "修改课程：" + req.courseName());
        return Result.ok();
    }

    @DeleteMapping("/courses/{id}")
    @Transactional
    public Result deleteCourse(@PathVariable Long id) {
        AuthContext.requireRole(3);
        if (taskRepo.countByCourseId(id) > 0) throw new ApiException(400, "该课程已有签到任务，不能删除");
        Course c = courseRepo.findById(id).orElseThrow(() -> new ApiException(404, "课程不存在"));
        courseClassRepo.deleteByCourseId(id);
        courseRepo.delete(c);
        logService.record("课程管理", "删除课程：" + c.getCourseName());
        return Result.ok();
    }

    private void saveMappings(Long courseId, List<Long> classIds) {
        if (classIds == null) return;
        for (Long classId : classIds) {
            if (!classRepo.existsById(classId)) continue;
            CourseClass cc = new CourseClass();
            cc.setCourseId(courseId);
            cc.setClassId(classId);
            courseClassRepo.save(cc);
        }
    }

    // ==================== 日志 ====================

    @GetMapping("/logs")
    public Result logs(@RequestParam(required = false) String operation,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "20") int size) {
        AuthContext.requireRole(3);
        List<SysLog> filtered = new ArrayList<>();
        for (SysLog l : logRepo.findAll(Sort.by(Sort.Direction.DESC, "logId"))) {
            if (operation != null && !operation.isBlank() && !operation.equals(l.getOperation())) continue;
            if (keyword != null && !keyword.isBlank()
                    && (l.getContent() == null || !l.getContent().contains(keyword))
                    && (l.getUserName() == null || !l.getUserName().contains(keyword))) continue;
            filtered.add(l);
        }
        int pageSize = Math.min(Math.max(size, 1), 100);
        int from = Math.min(page * pageSize, filtered.size());
        int to = Math.min(from + pageSize, filtered.size());
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SysLog l : filtered.subList(from, to)) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("logId", l.getLogId());
            map.put("userName", l.getUserName());
            map.put("operation", l.getOperation());
            map.put("content", l.getContent());
            map.put("ip", l.getIp());
            map.put("createTime", l.getCreateTime() == null ? null : l.getCreateTime().toString());
            rows.add(map);
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("total", filtered.size());
        map.put("rows", rows);
        return Result.ok(map);
    }

    // ==================== 备份恢复 ====================

    @GetMapping("/backups")
    public Result backups() {
        AuthContext.requireRole(3);
        return Result.ok(backupService.list());
    }

    @PostMapping("/backups")
    public Result createBackup() {
        AuthContext.requireRole(3);
        return Result.ok(backupService.create());
    }

    @PostMapping("/backups/restore")
    public Result restore(@RequestBody RestoreRequest req) {
        AuthContext.requireRole(3);
        backupService.restore(req.file());
        return Result.ok();
    }

    @DeleteMapping("/backups/{name}")
    public Result deleteBackup(@PathVariable String name) {
        AuthContext.requireRole(3);
        backupService.delete(name);
        return Result.ok();
    }

    private String roleName(int type) {
        return switch (type) {
            case 1 -> "学生";
            case 2 -> "教师";
            default -> "管理员";
        };
    }
}
