package com.attendance.service;

import com.attendance.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BackupService {

    private final String mysqlBin;
    private final String backupDir;
    private final String username;
    private final String password;
    private final String database;
    private final LogService logService;

    public BackupService(@Value("${app.mysql-bin}") String mysqlBin,
                         @Value("${app.backup-dir}") String backupDir,
                         @Value("${spring.datasource.username}") String username,
                         @Value("${spring.datasource.password}") String password,
                         @Value("${spring.datasource.url}") String url,
                         LogService logService) {
        this.mysqlBin = mysqlBin;
        this.backupDir = backupDir;
        this.username = username;
        this.password = password;
        this.logService = logService;
        String db = "attendance_system";
        int slash = url.indexOf('/', url.indexOf("//") + 2);
        if (slash > 0) {
            String rest = url.substring(slash + 1);
            int q = rest.indexOf('?');
            db = q > 0 ? rest.substring(0, q) : rest;
        }
        this.database = db;
    }

    public Path dir() {
        Path p = Paths.get(backupDir);
        try {
            Files.createDirectories(p);
        } catch (Exception e) {
            throw new ApiException(500, "无法创建备份目录：" + backupDir);
        }
        return p;
    }

    public Map<String, Object> create() {
        Path dir = dir();
        String name = "attendance_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".sql";
        Path file = dir.resolve(name);
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    Paths.get(mysqlBin, "mysqldump.exe").toString(),
                    "-u" + username, "-p" + password,
                    "--single-transaction", "--default-character-set=utf8mb4",
                    "--databases", database,
                    "--result-file=" + file.toAbsolutePath());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int code = process.waitFor();
            if (code != 0 || !Files.exists(file)) {
                throw new ApiException(500, "备份失败：" + output);
            }
            logService.record("数据备份", "备份数据库到 " + name + "（" + Files.size(file) / 1024 + " KB）");
            return fileInfo(file);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(500, "备份失败：" + e.getMessage());
        }
    }

    public List<Map<String, Object>> list() {
        Path dir = dir();
        List<Map<String, Object>> result = new ArrayList<>();
        File[] files = dir.toFile().listFiles((d, n) -> n.toLowerCase().endsWith(".sql"));
        if (files == null) return result;
        for (File f : files) {
            result.add(fileInfo(f.toPath()));
        }
        result.sort(Comparator.comparing((Map<String, Object> m) -> (String) m.get("createTime")).reversed());
        return result;
    }

    public void restore(String name) {
        Path dir = dir();
        Path file = safeFile(dir, name);
        if (!Files.exists(file)) throw new ApiException(404, "备份文件不存在");
        try {
            // 用 ProcessBuilder 直接把备份文件作为标准输入，避免 cmd.exe 处理含空格路径的转义问题
            ProcessBuilder pb = new ProcessBuilder(
                    Paths.get(mysqlBin, "mysql.exe").toString(),
                    "-u" + username, "-p" + password,
                    "--default-character-set=utf8mb4",
                    database);
            pb.redirectInput(file.toFile());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int code = process.waitFor();
            if (code != 0) throw new ApiException(500, "恢复失败：" + output);
            logService.record("数据恢复", "从备份文件 " + name + " 恢复数据库");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(500, "恢复失败：" + e.getMessage());
        }
    }

    public void delete(String name) {
        Path file = safeFile(dir(), name);
        try {
            Files.deleteIfExists(file);
            logService.record("删除备份", "删除备份文件 " + name);
        } catch (Exception e) {
            throw new ApiException(500, "删除失败：" + e.getMessage());
        }
    }

    private Path safeFile(Path dir, String name) {
        if (name == null || name.isBlank() || name.contains("..") || name.contains("/") || name.contains("\\")) {
            throw new ApiException(400, "备份文件名不合法");
        }
        if (!name.toLowerCase().endsWith(".sql")) throw new ApiException(400, "备份文件名不合法");
        return dir.resolve(name).normalize();
    }

    private Map<String, Object> fileInfo(Path file) {
        Map<String, Object> map = new LinkedHashMap<>();
        try {
            map.put("name", file.getFileName().toString());
            map.put("size", Files.size(file));
            map.put("sizeText", String.format("%.1f KB", Files.size(file) / 1024.0));
            map.put("createTime", LocalDateTime.ofInstant(Files.getLastModifiedTime(file).toInstant(),
                    java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        } catch (Exception ignore) {
        }
        return map;
    }
}
