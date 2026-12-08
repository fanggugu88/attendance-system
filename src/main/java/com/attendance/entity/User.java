package com.attendance.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "sys_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_name", nullable = false)
    private String userName;

    @Column(name = "user_account", nullable = false, unique = true)
    private String userAccount;

    /** 1-学生 2-教师 3-管理员 */
    @Column(name = "user_type", nullable = false)
    private Integer userType;

    @Column(nullable = false)
    private String password;

    private String phone;

    /** 学生所属班级；教师/管理员为空 */
    @Column(name = "class_id")
    private Long classId;

    @Column(name = "open_id")
    private String openId;

    @Column(name = "bound_device")
    private String boundDevice;

    @Column(name = "bind_time")
    private LocalDateTime bindTime;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @PrePersist
    void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
