package com.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UserSaveRequest(
        @NotBlank(message = "请输入姓名") String userName,
        @NotBlank(message = "请输入学号/工号") String userAccount,
        @NotNull(message = "请选择身份") Integer userType,
        String password,
        String phone,
        Long classId) {
}
