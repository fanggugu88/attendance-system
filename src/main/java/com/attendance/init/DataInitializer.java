package com.attendance.init;

import com.attendance.entity.*;
import com.attendance.repo.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepo;
    private final ClassInfoRepository classRepo;
    private final CourseRepository courseRepo;
    private final CourseClassRepository courseClassRepo;
    private final AttendanceTaskRepository taskRepo;
    private final AttendanceRecordRepository recordRepo;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public DataInitializer(UserRepository userRepo, ClassInfoRepository classRepo, CourseRepository courseRepo,
                           CourseClassRepository courseClassRepo, AttendanceTaskRepository taskRepo,
                           AttendanceRecordRepository recordRepo) {
        this.userRepo = userRepo;
        this.classRepo = classRepo;
        this.courseRepo = courseRepo;
        this.courseClassRepo = courseClassRepo;
        this.taskRepo = taskRepo;
        this.recordRepo = recordRepo;
    }

    @Override
    public void run(String... args) {
        if (userRepo.count() > 0) {
            log.info("已存在业务数据，跳过初始化");
            return;
        }
        log.info("首次启动，初始化演示数据...");

        User admin = user("系统管理员", "admin", 3, "Admin@123456", null, null);
        userRepo.save(admin);
        User t1 = userRepo.save(user("张伟", "T001", 2, "123456", null, null));
        User t2 = userRepo.save(user("李娜", "T002", 2, "123456", null, null));

        ClassInfo c1 = new ClassInfo();
        c1.setClassName("计算机2301班");
        c1.setGrade("2023级");
        c1.setMajor("计算机科学与技术");
        c1 = classRepo.save(c1);

        ClassInfo c2 = new ClassInfo();
        c2.setClassName("软件工程2302班");
        c2.setGrade("2023级");
        c2.setMajor("软件工程");
        c2 = classRepo.save(c2);

        String[][] names1 = {
                {"2023001", "陈晨"}, {"2023002", "刘洋"}, {"2023003", "赵敏"}, {"2023004", "孙浩"},
                {"2023005", "周婷"}, {"2023006", "吴磊"}, {"2023007", "郑爽"}, {"2023008", "冯静"}};
        String[][] names2 = {
                {"2023009", "何强"}, {"2023010", "许娜"}, {"2023011", "邓超"}, {"2023012", "曹颖"}};
        List<User> class1Students = new ArrayList<>();
        for (String[] n : names1) {
            class1Students.add(userRepo.save(user(n[1], n[0], 1, "123456", c1.getClassId(), null)));
        }
        for (String[] n : names2) {
            userRepo.save(user(n[1], n[0], 1, "123456", c2.getClassId(), null));
        }

        Course course1 = course("数据结构", t1.getUserId(), "计算机专业核心课程", c1, c2);
        Course course2 = course("计算机网络", t1.getUserId(), "网络原理与协议", c1);
        Course course3 = course("数据库原理", t2.getUserId(), "关系数据库与SQL", c2);

        AttendanceTask task1 = task(course1, c1, 3, 10);
        AttendanceTask task2 = task(course2, c1, 1, 15);
        AttendanceTask task3 = task(course1, c2, 1, 10);

        // 历史签到记录（已签到 6/8 等）
        sign(task1, class1Students.subList(0, 6));
        sign(task2, class1Students.subList(0, 7));
        List<User> class2Students = userRepo.findByUserTypeAndClassIdOrderByUserAccountAsc(1, c2.getClassId());
        sign(task3, class2Students.subList(0, 3));

        log.info("初始化完成：管理员 admin/Admin@123456，教师 T001、T002/123456，学生 2023001~2023012/123456");
    }

    private User user(String name, String account, int type, String password, Long classId, String device) {
        User u = new User();
        u.setUserName(name);
        u.setUserAccount(account);
        u.setUserType(type);
        u.setPassword(encoder.encode(password));
        u.setClassId(classId);
        u.setBoundDevice(device);
        return u;
    }

    private Course course(String name, Long teacherId, String desc, ClassInfo... classes) {
        Course course = new Course();
        course.setCourseName(name);
        course.setTeacherId(teacherId);
        course.setCourseDesc(desc);
        course = courseRepo.save(course);
        for (ClassInfo clazz : classes) {
            CourseClass cc = new CourseClass();
            cc.setCourseId(course.getCourseId());
            cc.setClassId(clazz.getClassId());
            courseClassRepo.save(cc);
        }
        return course;
    }

    private AttendanceTask task(Course course, ClassInfo clazz, int daysAgo, int duration) {
        AttendanceTask t = new AttendanceTask();
        t.setCourseId(course.getCourseId());
        t.setClassId(clazz.getClassId());
        t.setTaskType(1);
        t.setStartTime(LocalDateTime.now().minusDays(daysAgo).withHour(10).withMinute(0).withSecond(0).withNano(0));
        t.setDuration(duration);
        t.setTaskStatus(3);
        t = taskRepo.save(t);
        return t;
    }

    private void sign(AttendanceTask task, List<User> students) {
        int i = 0;
        for (User s : students) {
            AttendanceRecord r = new AttendanceRecord();
            r.setTaskId(task.getTaskId());
            r.setStudentId(s.getUserId());
            r.setSignTime(task.getStartTime().plusMinutes(1 + i++));
            r.setSignStatus(1);
            r.setDeviceInfo("seed-device");
            recordRepo.save(r);
        }
        for (User s : userRepo.findByUserTypeAndClassIdOrderByUserAccountAsc(1, task.getClassId())) {
            if (students.stream().anyMatch(x -> x.getUserId().equals(s.getUserId()))) continue;
            AttendanceRecord r = new AttendanceRecord();
            r.setTaskId(task.getTaskId());
            r.setStudentId(s.getUserId());
            r.setSignStatus(2);
            recordRepo.save(r);
        }
    }
}
