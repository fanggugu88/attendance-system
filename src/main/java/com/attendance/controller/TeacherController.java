package com.attendance.controller;

import com.attendance.auth.AuthContext;
import com.attendance.auth.Session;
import com.attendance.common.Result;
import com.attendance.dto.TaskCreateRequest;
import com.attendance.entity.ClassInfo;
import com.attendance.entity.Course;
import com.attendance.entity.CourseClass;
import com.attendance.repo.ClassInfoRepository;
import com.attendance.repo.CourseClassRepository;
import com.attendance.repo.CourseRepository;
import com.attendance.repo.UserRepository;
import com.attendance.service.ExportService;
import com.attendance.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teacher")
public class TeacherController {

    private final CourseRepository courseRepo;
    private final CourseClassRepository courseClassRepo;
    private final ClassInfoRepository classRepo;
    private final UserRepository userRepo;
    private final TaskService taskService;
    private final ExportService exportService;

    public TeacherController(CourseRepository courseRepo, CourseClassRepository courseClassRepo,
                             ClassInfoRepository classRepo, UserRepository userRepo,
                             TaskService taskService, ExportService exportService) {
        this.courseRepo = courseRepo;
        this.courseClassRepo = courseClassRepo;
        this.classRepo = classRepo;
        this.userRepo = userRepo;
        this.taskService = taskService;
        this.exportService = exportService;
    }

    @GetMapping("/courses")
    public Result courses() {
        AuthContext.requireRole(2);
        Session s = AuthContext.require();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Course c : courseRepo.findByTeacherIdOrderByCourseIdAsc(s.userId())) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("courseId", c.getCourseId());
            map.put("courseName", c.getCourseName());
            map.put("courseDesc", c.getCourseDesc());
            List<CourseClass> mappings = courseClassRepo.findByCourseId(c.getCourseId());
            List<Map<String, Object>> classes = new ArrayList<>();
            for (CourseClass cc : mappings) {
                classRepo.findById(cc.getClassId()).ifPresent(clazz -> {
                    Map<String, Object> cm = new LinkedHashMap<>();
                    cm.put("classId", clazz.getClassId());
                    cm.put("className", clazz.getClassName());
                    cm.put("studentCount", userRepo.countByUserTypeAndClassId(1, clazz.getClassId()));
                    classes.add(cm);
                });
            }
            map.put("classes", classes);
            map.put("classIds", classes.stream().map(m -> m.get("classId")).toList());
            result.add(map);
        }
        return Result.ok(result);
    }

    @GetMapping("/classes")
    public Result classes() {
        AuthContext.requireRole(2);
        Session s = AuthContext.require();
        List<Long> classIds = new ArrayList<>();
        for (Course c : courseRepo.findByTeacherIdOrderByCourseIdAsc(s.userId())) {
            for (CourseClass cc : courseClassRepo.findByCourseId(c.getCourseId())) {
                if (!classIds.contains(cc.getClassId())) classIds.add(cc.getClassId());
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Long id : classIds) {
            classRepo.findById(id).ifPresent(clazz -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("classId", clazz.getClassId());
                map.put("className", clazz.getClassName());
                map.put("grade", clazz.getGrade());
                map.put("studentCount", userRepo.countByUserTypeAndClassId(1, clazz.getClassId()));
                result.add(map);
            });
        }
        return Result.ok(result);
    }

    @GetMapping("/tasks")
    public Result tasks(@RequestParam(required = false) Long courseId,
                        @RequestParam(required = false) Long classId,
                        @RequestParam(required = false) Integer status,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        AuthContext.requireRole(2);
        return Result.ok(taskService.listTasks(AuthContext.require(), courseId, classId, status, from, to));
    }

    @PostMapping("/tasks")
    public Result create(@Valid @RequestBody TaskCreateRequest req) {
        AuthContext.requireRole(2);
        return Result.ok(taskService.create(AuthContext.require(), req));
    }

    @DeleteMapping("/tasks/{id}")
    public Result cancel(@PathVariable Long id) {
        AuthContext.requireRole(2);
        taskService.cancel(AuthContext.require(), id);
        return Result.ok();
    }

    @GetMapping("/tasks/{id}")
    public Result detail(@PathVariable Long id) {
        AuthContext.requireRole(2);
        return Result.ok(taskService.detail(id, AuthContext.require()));
    }

    @GetMapping("/tasks/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        AuthContext.requireRole(2);
        byte[] bytes = exportService.taskExcel(id, AuthContext.require());
        String name = "签到明细_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(name, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }

    @GetMapping("/report")
    public Result report(@RequestParam(defaultValue = "class") String dim,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        AuthContext.requireRole(2);
        return Result.ok(taskService.report(AuthContext.require(), dim, from, to));
    }

    @GetMapping("/report/export")
    public ResponseEntity<byte[]> reportExport(@RequestParam(defaultValue = "class") String dim,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        AuthContext.requireRole(2);
        byte[] bytes = exportService.reportExcel(AuthContext.require(), dim, from, to);
        String name = "考勤统计报表_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(name, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }
}
