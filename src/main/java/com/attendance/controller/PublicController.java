package com.attendance.controller;

import com.attendance.common.Result;
import com.attendance.service.TaskService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final TaskService taskService;

    public PublicController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping("/health")
    public Result health() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("status", "UP");
        map.put("time", LocalDateTime.now().toString());
        map.put("app", "考勤签到系统");
        return Result.ok(map);
    }

    @GetMapping("/stats")
    public Result stats() {
        return Result.ok(taskService.publicStats());
    }
}
