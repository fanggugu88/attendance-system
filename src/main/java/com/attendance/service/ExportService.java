package com.attendance.service;

import com.attendance.auth.Session;
import com.attendance.common.ApiException;
import com.attendance.entity.AttendanceRecord;
import com.attendance.entity.AttendanceTask;
import com.attendance.entity.ClassInfo;
import com.attendance.entity.Course;
import com.attendance.entity.User;
import com.attendance.repo.AttendanceRecordRepository;
import com.attendance.repo.AttendanceTaskRepository;
import com.attendance.repo.ClassInfoRepository;
import com.attendance.repo.CourseRepository;
import com.attendance.repo.UserRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ExportService {

    private final AttendanceTaskRepository taskRepo;
    private final AttendanceRecordRepository recordRepo;
    private final UserRepository userRepo;
    private final CourseRepository courseRepo;
    private final ClassInfoRepository classRepo;
    private final TaskService taskService;

    public ExportService(AttendanceTaskRepository taskRepo, AttendanceRecordRepository recordRepo,
                         UserRepository userRepo, CourseRepository courseRepo,
                         ClassInfoRepository classRepo, TaskService taskService) {
        this.taskRepo = taskRepo;
        this.recordRepo = recordRepo;
        this.userRepo = userRepo;
        this.courseRepo = courseRepo;
        this.classRepo = classRepo;
        this.taskService = taskService;
    }

    public byte[] taskExcel(Long taskId, Session session) {
        AttendanceTask task = taskRepo.findById(taskId)
                .orElseThrow(() -> new ApiException(404, "签到任务不存在"));
        if (session.role() == 2) taskService.requireTeacherOf(session, task);
        Course course = courseRepo.findById(task.getCourseId()).orElseThrow();
        ClassInfo clazz = classRepo.findById(task.getClassId()).orElseThrow();
        List<User> students = userRepo.findByUserTypeAndClassIdOrderByUserAccountAsc(1, task.getClassId());
        Map<Long, AttendanceRecord> records = recordRepo.findByTaskId(taskId).stream()
                .collect(java.util.stream.Collectors.toMap(AttendanceRecord::getStudentId, r -> r, (a, b) -> a));

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("签到明细");
            String[] headers = {"序号", "学生姓名", "学号", "班级", "课程", "签到时间", "签到状态", "设备信息"};
            CellStyle headStyle = headStyle(wb);
            Row head = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell c = head.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(headStyle);
                sheet.setColumnWidth(i, i == 7 ? 40 * 256 : 18 * 256);
            }
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            int rowIndex = 1;
            for (User u : students) {
                AttendanceRecord r = records.get(u.getUserId());
                Row row = sheet.createRow(rowIndex);
                row.createCell(0).setCellValue(rowIndex);
                row.createCell(1).setCellValue(u.getUserName());
                row.createCell(2).setCellValue(u.getUserAccount());
                row.createCell(3).setCellValue(clazz.getClassName());
                row.createCell(4).setCellValue(course.getCourseName());
                row.createCell(5).setCellValue(r != null && r.getSignTime() != null ? r.getSignTime().format(fmt) : "");
                boolean signed = r != null && r.getSignStatus() == 1;
                row.createCell(6).setCellValue(signed ? "已签到" : "未签到");
                row.createCell(7).setCellValue(r == null || r.getDeviceInfo() == null ? "" : r.getDeviceInfo());
                rowIndex++;
            }
            Row foot = sheet.createRow(rowIndex + 1);
            foot.createCell(0).setCellValue("统计：应到 " + students.size() + " 人，实到 "
                    + records.values().stream().filter(r -> r.getSignStatus() == 1).count()
                    + " 人；课程：" + course.getCourseName() + "；班级：" + clazz.getClassName()
                    + "；签到时间：" + task.getStartTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApiException(500, "导出失败：" + e.getMessage());
        }
    }

    public byte[] reportExcel(Session session, String dim, java.time.LocalDate from, java.time.LocalDate to) {
        Map<String, Object> report = taskService.report(session, dim, from, to);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) report.get("rows");
        @SuppressWarnings("unchecked")
        Map<String, Object> summary = (Map<String, Object>) report.get("summary");
        String dimName = switch (dim == null ? "class" : dim) {
            case "course" -> "课程";
            case "day" -> "日期";
            default -> "班级";
        };
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("考勤统计报表");
            CellStyle headStyle = headStyle(wb);
            Row title = sheet.createRow(0);
            Cell titleCell = title.createCell(0);
            titleCell.setCellValue("考勤统计报表（按" + dimName + "） 生成时间：" + LocalDateTime.now().format(
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            Row head = sheet.createRow(2);
            String[] headers = {dimName, "签到任务数", "应到人次", "实到人次", "签到率(%)"};
            for (int i = 0; i < headers.length; i++) {
                Cell c = head.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(headStyle);
                sheet.setColumnWidth(i, 20 * 256);
            }
            int rowIndex = 3;
            for (Map<String, Object> r : rows) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(String.valueOf(r.get("name")));
                row.createCell(1).setCellValue(((Number) r.get("taskCount")).doubleValue());
                row.createCell(2).setCellValue(((Number) r.get("total")).doubleValue());
                row.createCell(3).setCellValue(((Number) r.get("signed")).doubleValue());
                row.createCell(4).setCellValue(((Number) r.get("rate")).doubleValue());
            }
            Row sum = sheet.createRow(rowIndex + 1);
            sum.createCell(0).setCellValue("合计");
            sum.createCell(1).setCellValue(((Number) summary.get("taskCount")).doubleValue());
            sum.createCell(2).setCellValue(((Number) summary.get("total")).doubleValue());
            sum.createCell(3).setCellValue(((Number) summary.get("signed")).doubleValue());
            sum.createCell(4).setCellValue(((Number) summary.get("rate")).doubleValue());
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApiException(500, "导出失败：" + e.getMessage());
        }
    }

    private CellStyle headStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }
}
