package com.attendance.repo;

import com.attendance.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUserAccount(String userAccount);

    boolean existsByUserAccount(String userAccount);

    List<User> findByUserTypeOrderByUserAccountAsc(Integer userType);

    List<User> findByUserTypeAndClassIdOrderByUserAccountAsc(Integer userType, Long classId);

    long countByUserTypeAndClassId(Integer userType, Long classId);

    long countByClassId(Long classId);

    long countByUserType(Integer userType);
}
