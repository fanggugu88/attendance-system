package com.attendance.repo;

import com.attendance.entity.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    List<AttendanceRecord> findByTaskId(Long taskId);

    Optional<AttendanceRecord> findByTaskIdAndStudentId(Long taskId, Long studentId);

    long countByTaskIdAndSignStatus(Long taskId, Integer signStatus);

    List<AttendanceRecord> findByStudentIdOrderBySignTimeDesc(Long studentId);

    List<AttendanceRecord> findByStudentIdAndTaskIdIn(Long studentId, List<Long> taskIds);

    void deleteByTaskId(Long taskId);

    boolean existsByStudentId(Long studentId);

    long countBySignStatusAndSignTimeBetween(Integer signStatus, java.time.LocalDateTime from, java.time.LocalDateTime to);
}
