package com.attendance.repo;

import com.attendance.entity.AttendanceTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AttendanceTaskRepository extends JpaRepository<AttendanceTask, Long> {

    List<AttendanceTask> findByStartTimeLessThanEqualAndTaskStatus(LocalDateTime time, Integer status);

    List<AttendanceTask> findByTaskStatus(Integer status);

    List<AttendanceTask> findAllByOrderByStartTimeDesc();

    List<AttendanceTask> findByClassIdOrderByStartTimeDesc(Long classId);

    List<AttendanceTask> findByClassIdAndCourseIdOrderByStartTimeDesc(Long classId, Long courseId);

    long countByTaskStatus(Integer taskStatus);

    long countByCourseId(Long courseId);

    long countByClassId(Long classId);
}
