package com.attendance.repo;

import com.attendance.entity.ClassInfo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClassInfoRepository extends JpaRepository<ClassInfo, Long> {
    List<ClassInfo> findAllByOrderByClassIdAsc();
}
