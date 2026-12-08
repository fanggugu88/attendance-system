package com.attendance.scheduler;

import com.attendance.service.BackupService;
import com.attendance.service.TaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AttendanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(AttendanceScheduler.class);

    private final TaskService taskService;
    private final BackupService backupService;

    public AttendanceScheduler(TaskService taskService, BackupService backupService) {
        this.taskService = taskService;
        this.backupService = backupService;
    }

    /** æ¯ 5 ç§’æ‰«æï¼šæ¿€æ´»åˆ°ç‚¹çš„å®šæ—¶ä»»åŠ¡ã€ç»“æŸè¶…æ—¶ä»»åŠ¡ */
    @Scheduled(fixedDelay = 5000, initialDelay = 3000)
    public void tick() {
        try {
            taskService.tick();
        } catch (Exception e) {
            log.error("ç­¾åˆ°ä»»åŠ¡è°ƒåº¦å¤±è´¥", e);
        }
    }

    /** æ¯å¤©å‡Œæ™¨ 2 ç‚¹è‡ªåŠ¨å¤‡ä»½æ•°æ®åº“ */
    @Scheduled(cron = "0 0 2 * * ?")
    public void autoBackup() {
        try {
            backupService.create();
            log.info("æ¯æ—¥è‡ªåŠ¨å¤‡ä»½å®Œæˆ");
        } catch (Exception e) {
            log.error("æ¯æ—¥è‡ªåŠ¨å¤‡ä»½å¤±è´¥", e);
        }
    }
}

