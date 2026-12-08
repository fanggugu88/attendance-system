package com.attendance.dto;

import jakarta.validation.constraints.NotBlank;

public record BindRequest(
        @NotBlank(message = "请输入学号") String account,
        @NotBlank(message = "请输入姓名") String name,
        @NotBlank(message = "缺少设备标识") String device) {
}
