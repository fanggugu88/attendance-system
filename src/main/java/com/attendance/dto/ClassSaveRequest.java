package com.attendance.dto;

import jakarta.validation.constraints.NotBlank;

public record ClassSaveRequest(
        @NotBlank(message = "请输入班级名称") String className,
        @NotBlank(message = "请输入年级") String grade,
        String major) {
}
