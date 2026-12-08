package com.attendance.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "attendance_task")
public class AttendanceTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "task_id")
    private Long taskId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "class_id", nullable = false)
    private Long classId;

    /** 1-即时 2-定时 */
    @Column(name = "task_type", nullable = false)
    private Integer taskType;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    /** 有效时长（分钟） */
    @Column(nullable = false)
    private Integer duration;

    /** 1-待开始 2-进行中 3-已结束 */
    @Column(name = "task_status", nullable = false)
    private Integer taskStatus;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @PrePersist
    void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
