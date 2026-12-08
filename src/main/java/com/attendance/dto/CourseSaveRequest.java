package com.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record CourseSaveRequest(
        @NotBlank(message = "请输入课程名称") String courseName,
        @NotNull(message = "请选择授课教师") Long teacherId,
        String courseDesc,
        List<Long> classIds) {
}
