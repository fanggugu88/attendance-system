package com.attendance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TaskCreateRequest(
        @NotNull(message = "请选择课程") Long courseId,
        @NotNull(message = "请选择班级") Long classId,
        @NotNull(message = "请选择签到类型") Integer type,
        String startTime,
        @NotNull(message = "请设置签到时长")
        @Min(value = 1, message = "签到时长至少 1 分钟")
        @Max(value = 180, message = "签到时长最多 180 分钟") Integer duration) {
}
