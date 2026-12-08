package com.attendance.service;

import com.attendance.auth.Session;
import com.attendance.common.ApiException;
import com.attendance.dto.TaskCreateRequest;
import com.attendance.entity.*;
import com.attendance.repo.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TaskService {

    public static final int STATUS_WAITING = 1;
    public static final int STATUS_RUNNING = 2;
    public static final int STATUS_FINISHED = 3;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AttendanceTaskRepository taskRepo;
    private final AttendanceRecordRepository recordRepo;
    private final UserRepository userRepo;
    private final CourseRepository courseRepo;
    private final ClassInfoRepository classRepo;
    private final CourseClassRepository courseClassRepo;
    private final LogService logService;

    public TaskService(AttendanceTaskRepository taskRepo, AttendanceRecordRepository recordRepo,
                       UserRepository userRepo, CourseRepository courseRepo,
                       ClassInfoRepository classRepo, CourseClassRepository courseClassRepo,
                       LogService logService) {
        this.taskRepo = taskRepo;
        this.recordRepo = recordRepo;
        this.userRepo = userRepo;
        this.courseRepo = courseRepo;
        this.classRepo = classRepo;
        this.courseClassRepo = courseClassRepo;
        this.logService = logService;
    }

    // ==================== 教师端 ====================

    @Transactional
    public Map<String, Object> create(Session session, TaskCreateRequest req) {
        Course course = courseRepo.findById(req.courseId())
                .orElseThrow(() -> new ApiException(404, "课程不存在"));
        if (!Objects.equals(course.getTeacherId(), session.userId())) {
            throw new ApiException(403, "只能为本人授课课程创建签到任务");
        }
        ClassInfo clazz = classRepo.findById(req.classId())
                .orElseThrow(() -> new ApiException(404, "班级不存在"));
        if (!courseClassRepo.existsByCourseIdAndClassId(course.getCourseId(), clazz.getClassId())) {
            throw new ApiException(400, "该班级未关联此课程，无法创建签到");
        }
        int type = req.type() == null ? 1 : req.type();
        if (type != 1 && type != 2) throw new ApiException(400, "签到类型不合法");

        LocalDateTime now = LocalDateTime.now();
        AttendanceTask task = new AttendanceTask();
        task.setCourseId(course.getCourseId());
        task.setClassId(clazz.getClassId());
        task.setTaskType(type);
        task.setDuration(req.duration());
        if (type == 1) {
            task.setStartTime(now);
            task.setTaskStatus(STATUS_RUNNING);
        } else {
            LocalDateTime start = parse(req.startTime());
            if (start == null) throw new ApiException(400, "请选择定时签到的开始时间");
            if (start.isBefore(now.minusMinutes(1))) throw new ApiException(400, "定时开始时间不能早于当前时间");
            task.setStartTime(start);
            task.setTaskStatus(STATUS_WAITING);
        }
        taskRepo.save(task);
        logService.record("创建任务", "创建" + (type == 1 ? "即时" : "定时") + "签到："
                + course.getCourseName() + " / " + clazz.getClassName() + "，时长" + req.duration() + "分钟");
        return detail(task.getTaskId(), session);
    }

    @Transactional
    public void cancel(Session session, Long taskId) {
        AttendanceTask task = taskRepo.findById(taskId)
                .orElseThrow(() -> new ApiException(404, "签到任务不存在"));
        requireTeacherOf(session, task);
        if (task.getTaskStatus() != STATUS_WAITING) {
            throw new ApiException(400, "只能取消未开始的定时任务");
        }
        taskRepo.delete(task);
        recordRepo.deleteByTaskId(taskId);
        logService.record("取消任务", "取消定时签到任务 #" + taskId);
    }

    public List<Map<String, Object>> listTasks(Session session, Long courseId, Long classId,
                                               Integer status, LocalDate from, LocalDate to) {
        List<Long> courseIds = null;
        if (session.role() == 2) {
            courseIds = courseRepo.findByTeacherIdOrderByCourseIdAsc(session.userId())
                    .stream().map(Course::getCourseId).toList();
            if (courseIds.isEmpty()) return List.of();
            if (courseId != null && !courseIds.contains(courseId)) throw new ApiException(403, "无权查看该课程");
        }
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.plusDays(1).atStartOfDay().minusSeconds(1);
        List<Map<String, Object>> result = new ArrayList<>();
        for (AttendanceTask t : taskRepo.findAllByOrderByStartTimeDesc()) {
            if (courseIds != null && !courseIds.contains(t.getCourseId())) continue;
            if (courseId != null && !Objects.equals(t.getCourseId(), courseId)) continue;
            if (classId != null && !Objects.equals(t.getClassId(), classId)) continue;
            if (status != null && !Objects.equals(t.getTaskStatus(), status)) continue;
            if (fromTime != null && t.getStartTime().isBefore(fromTime)) continue;
            if (toTime != null && t.getStartTime().isAfter(toTime)) continue;
            result.add(brief(t));
        }
        return result;
    }

    public Map<String, Object> detail(Long taskId, Session session) {
        AttendanceTask task = taskRepo.findById(taskId)
                .orElseThrow(() -> new ApiException(404, "签到任务不存在"));
        if (session.role() == 2) requireTeacherOf(session, task);
        if (session.role() != 1 && session.role() != 2 && session.role() != 3) {
            throw new ApiException(403, "无权查看");
        }
        Map<String, Object> map = brief(task);
        List<User> students = userRepo.findByUserTypeAndClassIdOrderByUserAccountAsc(1, task.getClassId());
        Map<Long, AttendanceRecord> recordMap = recordRepo.findByTaskId(taskId).stream()
                .collect(Collectors.toMap(AttendanceRecord::getStudentId, r -> r, (a, b) -> a));
        List<Map<String, Object>> signed = new ArrayList<>();
        List<Map<String, Object>> unsigned = new ArrayList<>();
        for (User u : students) {
            AttendanceRecord r = recordMap.get(u.getUserId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("studentId", u.getUserId());
            row.put("name", u.getUserName());
            row.put("account", u.getUserAccount());
            if (r != null && r.getSignStatus() == 1) {
                row.put("signTime", r.getSignTime() == null ? null : r.getSignTime().format(FMT));
                row.put("device", r.getDeviceInfo());
                signed.add(row);
            } else {
                unsigned.add(row);
            }
        }
        long total = students.size();
        long signedCount = signed.size();
        map.put("total", total);
        map.put("signedCount", signedCount);
        map.put("unsignedCount", total - signedCount);
        map.put("rate", total == 0 ? 0 : Math.round(signedCount * 1000.0 / total) / 10.0);
        map.put("signedList", signed);
        map.put("unsignedList", unsigned);
        map.put("remainingSeconds", remaining(task));
        return map;
    }

    // ==================== 学生端 ====================

    public List<Map<String, Object>> studentTasks(Long studentId, Long classId, Long courseId) {
        if (classId == null) throw new ApiException(400, "该学生尚未分配班级，请联系管理员");
        List<AttendanceTask> tasks = courseId == null
                ? taskRepo.findByClassIdOrderByStartTimeDesc(classId)
                : taskRepo.findByClassIdAndCourseIdOrderByStartTimeDesc(classId, courseId);
        List<Long> taskIds = tasks.stream().map(AttendanceTask::getTaskId).toList();
        Map<Long, AttendanceRecord> myRecords = new HashMap<>();
        if (!taskIds.isEmpty()) {
            for (AttendanceRecord r : recordRepo.findByStudentIdAndTaskIdIn(studentId, taskIds)) {
                myRecords.put(r.getTaskId(), r);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (AttendanceTask t : tasks) {
            Map<String, Object> map = brief(t);
            AttendanceRecord r = myRecords.get(t.getTaskId());
            boolean signed = r != null && r.getSignStatus() == 1;
            map.put("signed", signed);
            map.put("mySignTime", signed && r.getSignTime() != null ? r.getSignTime().format(FMT) : null);
            map.put("remainingSeconds", remaining(t));
            map.put("canSign", !signed && t.getTaskStatus() == STATUS_RUNNING && remaining(t) > 0);
            result.add(map);
        }
        return result;
    }

    public Map<String, Object> studentTaskDetail(Long taskId, Long studentId, Long classId) {
        AttendanceTask task = taskRepo.findById(taskId)
                .orElseThrow(() -> new ApiException(404, "签到任务不存在"));
        if (!Objects.equals(task.getClassId(), classId)) throw new ApiException(403, "该签到不属于你的班级");
        Map<String, Object> map = brief(task);
        AttendanceRecord r = recordRepo.findByTaskIdAndStudentId(taskId, studentId).orElse(null);
        boolean signed = r != null && r.getSignStatus() == 1;
        map.put("signed", signed);
        map.put("mySignTime", signed && r.getSignTime() != null ? r.getSignTime().format(FMT) : null);
        map.put("remainingSeconds", remaining(task));
        map.put("canSign", !signed && task.getTaskStatus() == STATUS_RUNNING && remaining(task) > 0);
        return map;
    }

    @Transactional
    public Map<String, Object> sign(Long studentId, Long classId, Long taskId, String device) {
        AttendanceTask task = taskRepo.findById(taskId)
                .orElseThrow(() -> new ApiException(404, "签到任务不存在"));
        if (classId == null || !Objects.equals(task.getClassId(), classId)) {
            throw new ApiException(403, "你不是该课程/班级关联学生，无法签到");
        }
        User student = userRepo.findById(studentId)
                .orElseThrow(() -> new ApiException(404, "学生不存在"));
        if (student.getBoundDevice() != null && device != null && !student.getBoundDevice().equals(device)) {
            throw new ApiException(409, "当前设备与绑定设备不一致，禁止代签");
        }
        if (task.getTaskStatus() == STATUS_WAITING) throw new ApiException(400, "签到尚未开始");
        if (task.getTaskStatus() == STATUS_FINISHED) throw new ApiException(400, "签到已结束");
        long remain = remaining(task);
        if (remain <= 0) {
            finish(task);
            throw new ApiException(400, "签到已超时，无法签到");
        }
        if (recordRepo.findByTaskIdAndStudentId(taskId, studentId).isPresent()) {
            throw new ApiException(409, "你已完成本次签到，请勿重复签到");
        }
        AttendanceRecord record = new AttendanceRecord();
        record.setTaskId(taskId);
        record.setStudentId(studentId);
        record.setSignTime(LocalDateTime.now());
        record.setSignStatus(1);
        record.setDeviceInfo(device);
        recordRepo.save(record);
        logService.record("学生签到", student.getUserName() + "(" + student.getUserAccount() + ") 签到："
                + courseName(task.getCourseId()) + " / " + className(task.getClassId()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("signTime", record.getSignTime().format(FMT));
        result.put("taskId", taskId);
        return result;
    }

    public List<Map<String, Object>> studentRecords(Long studentId, Long courseId, LocalDate from, LocalDate to) {
        List<AttendanceRecord> records = recordRepo.findByStudentIdOrderBySignTimeDesc(studentId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (AttendanceRecord r : records) {
            AttendanceTask t = taskRepo.findById(r.getTaskId()).orElse(null);
            if (t == null) continue;
            if (courseId != null && !Objects.equals(t.getCourseId(), courseId)) continue;
            if (from != null && t.getStartTime().toLocalDate().isBefore(from)) continue;
            if (to != null && t.getStartTime().toLocalDate().isAfter(to)) continue;
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("recordId", r.getRecordId());
            map.put("courseName", courseName(t.getCourseId()));
            map.put("className", className(t.getClassId()));
            map.put("teacherName", teacherName(t.getCourseId()));
            map.put("taskTime", t.getStartTime().format(FMT));
            map.put("signTime", r.getSignTime() == null ? null : r.getSignTime().format(FMT));
            map.put("status", r.getSignStatus() == 1 ? "已签到" : "未签到");
            map.put("statusCode", r.getSignStatus());
            result.add(map);
        }
        return result;
    }

    // ==================== 报表 ====================

    public Map<String, Object> report(Session session, String dim, LocalDate from, LocalDate to) {
        List<Long> courseIds = null;
        if (session.role() == 2) {
            courseIds = courseRepo.findByTeacherIdOrderByCourseIdAsc(session.userId())
                    .stream().map(Course::getCourseId).toList();
            if (courseIds.isEmpty()) return emptyReport();
        }
        LocalDateTime fromTime = from == null ? LocalDate.now().minusDays(30).atStartOfDay() : from.atStartOfDay();
        LocalDateTime toTime = to == null ? LocalDateTime.now() : to.plusDays(1).atStartOfDay().minusSeconds(1);
        List<AttendanceTask> tasks = new ArrayList<>();
        for (AttendanceTask t : taskRepo.findAllByOrderByStartTimeDesc()) {
            if (courseIds != null && !courseIds.contains(t.getCourseId())) continue;
            if (t.getStartTime().isBefore(fromTime) || t.getStartTime().isAfter(toTime)) continue;
            tasks.add(t);
        }

        Map<Long, Long> classStudentCount = new HashMap<>();
        Map<String, long[]> groups = new LinkedHashMap<>();
        Map<String, Long> groupIds = new LinkedHashMap<>();
        Map<String, long[]> trend = new TreeMap<>();
        long totalSigned = 0, totalSlots = 0;

        for (AttendanceTask t : tasks) {
            long students = classStudentCount.computeIfAbsent(t.getClassId(),
                    id -> userRepo.countByUserTypeAndClassId(1, id));
            long signed = recordRepo.countByTaskIdAndSignStatus(t.getTaskId(), 1);
            totalSigned += signed;
            totalSlots += students;

            long id;
            String name;
            if ("course".equals(dim)) {
                id = t.getCourseId();
                name = courseName(t.getCourseId());
            } else if ("day".equals(dim)) {
                id = t.getStartTime().toLocalDate().toEpochDay();
                name = t.getStartTime().toLocalDate().toString();
            } else {
                id = t.getClassId();
                name = className(t.getClassId());
            }
            String key = id + "|" + name;
            groupIds.put(key, id);
            long[] agg = groups.computeIfAbsent(key, k -> new long[3]);
            agg[0]++;
            agg[1] += signed;
            agg[2] += students;

            String day = t.getStartTime().toLocalDate().toString();
            long[] tr = trend.computeIfAbsent(day, k -> new long[2]);
            tr[0] += signed;
            tr[1] += students;
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, long[]> e : groups.entrySet()) {
            String[] parts = e.getKey().split("\\|", 2);
            long[] agg = e.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", groupIds.get(e.getKey()));
            row.put("name", parts.length > 1 ? parts[1] : parts[0]);
            row.put("taskCount", agg[0]);
            row.put("signed", agg[1]);
            row.put("total", agg[2]);
            row.put("rate", agg[2] == 0 ? 0 : Math.round(agg[1] * 1000.0 / agg[2]) / 10.0);
            rows.add(row);
        }
        rows.sort((a, b) -> Double.compare((double) b.get("rate"), (double) a.get("rate")));

        List<Map<String, Object>> trendRows = new ArrayList<>();
        for (Map.Entry<String, long[]> e : trend.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", e.getKey());
            row.put("signed", e.getValue()[0]);
            row.put("total", e.getValue()[1]);
            row.put("rate", e.getValue()[1] == 0 ? 0 : Math.round(e.getValue()[0] * 1000.0 / e.getValue()[1]) / 10.0);
            trendRows.add(row);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("taskCount", tasks.size());
        summary.put("signed", totalSigned);
        summary.put("total", totalSlots);
        summary.put("rate", totalSlots == 0 ? 0 : Math.round(totalSigned * 1000.0 / totalSlots) / 10.0);
        summary.put("absent", totalSlots - totalSigned);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("rows", rows);
        result.put("trend", trendRows);
        return result;
    }

    private Map<String, Object> emptyReport() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("taskCount", 0);
        summary.put("signed", 0);
        summary.put("total", 0);
        summary.put("rate", 0);
        summary.put("absent", 0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("rows", List.of());
        result.put("trend", List.of());
        return result;
    }

    public Map<String, Object> publicStats() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("students", userRepo.countByUserType(1));
        map.put("classes", classRepo.count());
        map.put("courses", courseRepo.count());
        map.put("tasks", taskRepo.count());
        map.put("todaySigned", recordRepo.countBySignStatusAndSignTimeBetween(1,
                LocalDate.now().atStartOfDay(), LocalDateTime.now()));
        return map;
    }

    // ==================== 调度 ====================
    @Transactional
    public void tick() {
        LocalDateTime now = LocalDateTime.now();
        for (AttendanceTask t : taskRepo.findByStartTimeLessThanEqualAndTaskStatus(now, STATUS_WAITING)) {
            t.setTaskStatus(STATUS_RUNNING);
            taskRepo.save(t);
        }
        for (AttendanceTask t : taskRepo.findByTaskStatus(STATUS_RUNNING)) {
            if (remaining(t) <= 0) finish(t);
        }
    }

    @Transactional
    public void finish(AttendanceTask task) {
        if (task.getTaskStatus() == STATUS_FINISHED) return;
        task.setTaskStatus(STATUS_FINISHED);
        taskRepo.save(task);
        Set<Long> signed = recordRepo.findByTaskId(task.getTaskId()).stream()
                .filter(r -> r.getSignStatus() == 1)
                .map(AttendanceRecord::getStudentId)
                .collect(Collectors.toSet());
        for (User u : userRepo.findByUserTypeAndClassIdOrderByUserAccountAsc(1, task.getClassId())) {
            if (signed.contains(u.getUserId())) continue;
            if (recordRepo.findByTaskIdAndStudentId(task.getTaskId(), u.getUserId()).isPresent()) continue;
            AttendanceRecord r = new AttendanceRecord();
            r.setTaskId(task.getTaskId());
            r.setStudentId(u.getUserId());
            r.setSignStatus(2);
            recordRepo.save(r);
        }
    }

    // ==================== 工具 ====================

    public Map<String, Object> brief(AttendanceTask t) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("taskId", t.getTaskId());
        map.put("courseId", t.getCourseId());
        map.put("courseName", courseName(t.getCourseId()));
        map.put("classId", t.getClassId());
        map.put("className", className(t.getClassId()));
        map.put("teacherName", teacherName(t.getCourseId()));
        map.put("taskType", t.getTaskType());
        map.put("typeText", t.getTaskType() == 1 ? "即时签到" : "定时签到");
        map.put("startTime", t.getStartTime().format(FMT));
        map.put("duration", t.getDuration());
        map.put("endTime", t.getStartTime().plusMinutes(t.getDuration()).format(FMT));
        map.put("taskStatus", t.getTaskStatus());
        map.put("statusText", switch (t.getTaskStatus()) {
            case STATUS_WAITING -> "待开始";
            case STATUS_RUNNING -> "进行中";
            default -> "已结束";
        });
        map.put("createTime", t.getCreateTime() == null ? null : t.getCreateTime().format(FMT));
        long students = userRepo.countByUserTypeAndClassId(1, t.getClassId());
        long signed = recordRepo.countByTaskIdAndSignStatus(t.getTaskId(), 1);
        map.put("signedCount", signed);
        map.put("totalCount", students);
        map.put("rate", students == 0 ? 0 : Math.round(signed * 1000.0 / students) / 10.0);
        return map;
    }

    public long remaining(AttendanceTask t) {
        LocalDateTime end = t.getStartTime().plusMinutes(t.getDuration());
        return Duration.between(LocalDateTime.now(), end).getSeconds();
    }

    public void requireTeacherOf(Session session, AttendanceTask task) {
        if (session.role() == 3) return;
        Course course = courseRepo.findById(task.getCourseId()).orElse(null);
        if (course == null || !Objects.equals(course.getTeacherId(), session.userId())) {
            throw new ApiException(403, "无权操作该课程数据");
        }
    }

    public String courseName(Long courseId) {
        return courseRepo.findById(courseId).map(Course::getCourseName).orElse("未知课程");
    }

    public String className(Long classId) {
        return classRepo.findById(classId).map(ClassInfo::getClassName).orElse("未知班级");
    }

    public String teacherName(Long courseId) {
        return courseRepo.findById(courseId)
                .flatMap(c -> userRepo.findById(c.getTeacherId()))
                .map(User::getUserName).orElse("未知教师");
    }

    private LocalDateTime parse(String text) {
        if (text == null || text.isBlank()) return null;
        String s = text.trim().replace('T', ' ');
        try {
            return LocalDateTime.parse(s, FMT);
        } catch (Exception ignore) {
        }
        try {
            return LocalDateTime.parse(s);
        } catch (Exception ignore) {
        }
        try {
            return LocalDate.parse(s).atStartOfDay();
        } catch (Exception ignore) {
            return null;
        }
    }
}
