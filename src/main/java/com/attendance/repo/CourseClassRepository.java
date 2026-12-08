package com.attendance.repo;

import com.attendance.entity.CourseClass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseClassRepository extends JpaRepository<CourseClass, Long> {
    List<CourseClass> findByCourseId(Long courseId);

    List<CourseClass> findByClassId(Long classId);

    List<CourseClass> findByCourseIdIn(List<Long> courseIds);

    boolean existsByCourseIdAndClassId(Long courseId, Long classId);

    void deleteByCourseId(Long courseId);
}
