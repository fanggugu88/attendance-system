package com.attendance.controller;

import com.attendance.auth.AuthContext;
import com.attendance.auth.Session;
import com.attendance.common.ApiException;
import com.attendance.common.Result;
import com.attendance.dto.SignRequest;
import com.attendance.entity.ClassInfo;
import com.attendance.entity.Course;
import com.attendance.entity.User;
import com.attendance.repo.ClassInfoRepository;
import com.attendance.repo.CourseClassRepository;
import com.attendance.repo.CourseRepository;
import com.attendance.repo.UserRepository;
import com.attendance.service.TaskService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final UserRepository userRepo;
    private final ClassInfoRepository classRepo;
    private final CourseRepository courseRepo;
    private final CourseClassRepository courseClassRepo;
    private final TaskService taskService;

    public StudentController(UserRepository userRepo, ClassInfoRepository classRepo, CourseRepository courseRepo,
                             CourseClassRepository courseClassRepo, TaskService taskService) {
        this.userRepo = userRepo;
        this.classRepo = classRepo;
        this.courseRepo = courseRepo;
        this.courseClassRepo = courseClassRepo;
        this.taskService = taskService;
    }

    @GetMapping("/profile")
    public Result profile() {
        AuthContext.requireRole(1);
        Session s = AuthContext.require();
        User user = userRepo.findById(s.userId()).orElseThrow(() -> new ApiException(404, "学生不存在"));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", user.getUserId());
        map.put("name", user.getUserName());
        map.put("account", user.getUserAccount());
        map.put("classId", user.getClassId());
        map.put("className", className(user.getClassId()));
        map.put("bound", user.getBoundDevice() != null);
        map.put("bindTime", user.getBindTime());
        return Result.ok(map);
    }

    @GetMapping("/courses")
    public Result courses() {
        AuthContext.requireRole(1);
        Session s = AuthContext.require();
        User user = userRepo.findById(s.userId()).orElseThrow();
        if (user.getClassId() == null) return Result.ok(List.of());
        List<Map<String, Object>> result = new ArrayList<>();
        for (var cc : courseClassRepo.findByClassId(user.getClassId())) {
            Course course = courseRepo.findById(cc.getCourseId()).orElse(null);
            if (course == null) continue;
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("courseId", course.getCourseId());
            map.put("courseName", course.getCourseName());
            map.put("teacherName", taskService.teacherName(course.getCourseId()));
            map.put("courseDesc", course.getCourseDesc());
            result.add(map);
        }
        return Result.ok(result);
    }

    @GetMapping("/tasks")
    public Result tasks(@RequestParam(required = false) Long courseId) {
        AuthContext.requireRole(1);
        Session s = AuthContext.require();
        User user = userRepo.findById(s.userId()).orElseThrow();
        return Result.ok(taskService.studentTasks(user.getUserId(), user.getClassId(), courseId));
    }

    @GetMapping("/tasks/{id}")
    public Result task(@PathVariable Long id) {
        AuthContext.requireRole(1);
        Session s = AuthContext.require();
        User user = userRepo.findById(s.userId()).orElseThrow();
        return Result.ok(taskService.studentTaskDetail(id, user.getUserId(), user.getClassId()));
    }

    @PostMapping("/tasks/{id}/sign")
    public Result sign(@PathVariable Long id, @RequestBody(required = false) SignRequest req) {
        AuthContext.requireRole(1);
        Session s = AuthContext.require();
        User user = userRepo.findById(s.userId()).orElseThrow();
        String device = req == null ? null : req.device();
        return Result.ok(taskService.sign(user.getUserId(), user.getClassId(), id, device));
    }

    @GetMapping("/records")
    public Result records(@RequestParam(required = false) Long courseId,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        AuthContext.requireRole(1);
        Session s = AuthContext.require();
        return Result.ok(taskService.studentRecords(s.userId(), courseId, from, to));
    }

    private String className(Long classId) {
        return classId == null ? "" : classRepo.findById(classId).map(ClassInfo::getClassName).orElse("");
    }
}
