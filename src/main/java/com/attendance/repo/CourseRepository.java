package com.attendance.repo;

import com.attendance.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {
    List<Course> findByTeacherIdOrderByCourseIdAsc(Long teacherId);

    long countByTeacherId(Long teacherId);

    List<Course> findAllByOrderByCourseIdAsc();
}
