package com.example.chatdialog.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/cleaner")
@CrossOrigin(origins = "*")
public class SystemCleanerController {
    
    private static final List<String> DEFAULT_SCAN_PATHS = Arrays.asList(
        "temp", "tmp", "logs", "cache", "node_modules", 
        "__pycache__", ".vscode", ".idea", "target", "dist", "build"
    );
    
    private static final List<String> JUNK_EXTENSIONS = Arrays.asList(
        ".tmp", ".temp", ".log", ".cache", ".bak", ".old",
        ".swp", ".swo", ".dmp", ".crash", ".err", ".out"
    );
    
    private static final int DEFAULT_UNUSED_THRESHOLD_DAYS = 30;
    
    @PostMapping("/scan")
    public ResponseEntity<ScanResult> scanSystem(
            @RequestBody ScanRequest request) {
        
        try {
            List<String> scanPaths = new ArrayList<>(DEFAULT_SCAN_PATHS);
            if (request.getCustomPaths() != null) {
                scanPaths.addAll(request.getCustomPaths());
            }
            
            int thresholdDays = request.getThresholdDays() != null ? 
                request.getThresholdDays() : DEFAULT_UNUSED_THRESHOLD_DAYS;
            
            List<FileInfo> files = scanFiles(scanPaths, thresholdDays);
            
            ScanResult result = new ScanResult();
            result.setFiles(files);
            result.setTotalFiles(files.size());
            result.setTotalSize(files.stream().mapToLong(FileInfo::getSize).sum());
            result.setScanTime(LocalDateTime.now());
            
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @PostMapping("/clean")
    public ResponseEntity<CleanResult> cleanFiles(@RequestBody CleanRequest request) {
        try {
            List<String> filesToDelete = request.getFilesToDelete();
            List<String> deletedFiles = new ArrayList<>();
            List<String> failedFiles = new ArrayList<>();
            long freedSpace = 0;
            
            for (String filePath : filesToDelete) {
                try {
                    File file = new File(filePath);
                    if (file.exists()) {
                        long fileSize = file.length();
                        if (deleteFile(file)) {
                            deletedFiles.add(filePath);
                            freedSpace += fileSize;
                        } else {
                            failedFiles.add(filePath);
                        }
                    }
                } catch (Exception e) {
                    failedFiles.add(filePath);
                }
            }
            
            CleanResult result = new CleanResult();
            result.setDeletedFiles(deletedFiles);
            result.setFailedFiles(failedFiles);
            result.setFreedSpace(freedSpace);
            result.setCleanTime(LocalDateTime.now());
            
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @GetMapping("/quick-scan")
    public ResponseEntity<ScanResult> quickScan() {
        try {
            List<FileInfo> files = scanFiles(DEFAULT_SCAN_PATHS, 7); // 7天阈值
            
            ScanResult result = new ScanResult();
            result.setFiles(files);
            result.setTotalFiles(files.size());
            result.setTotalSize(files.stream().mapToLong(FileInfo::getSize).sum());
            result.setScanTime(LocalDateTime.now());
            
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    private List<FileInfo> scanFiles(List<String> scanPaths, int thresholdDays) throws IOException {
        List<FileInfo> files = new ArrayList<>();
        Path currentDir = Paths.get(".").toAbsolutePath().normalize();
        
        for (String pathPattern : scanPaths) {
            List<Path> matchingPaths = findMatchingPaths(currentDir, pathPattern);
            
            for (Path path : matchingPaths) {
                if (Files.exists(path)) {
                    Files.walkFileTree(path, new SimpleFileVisitor<Path>() {
                        @Override
                        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                            try {
                                if (isUnusedFile(file, thresholdDays)) {
                                    FileInfo fileInfo = getFileInfo(file);
                                    if (fileInfo != null) {
                                        files.add(fileInfo);
                                    }
                                }
                            } catch (Exception e) {
                                // 忽略无法访问的文件
                            }
                            return FileVisitResult.CONTINUE;
                        }
                        
                        @Override
                        public FileVisitResult visitFileFailed(Path file, IOException exc) {
                            return FileVisitResult.CONTINUE;
                        }
                    });
                }
            }
        }
        
        // 按未使用天数排序
        files.sort((f1, f2) -> Long.compare(f2.getDaysUnused(), f1.getDaysUnused()));
        
        return files;
    }
    
    private List<Path> findMatchingPaths(Path baseDir, String pattern) throws IOException {
        List<Path> matchingPaths = new ArrayList<>();
        
        // 检查当前目录
        Path targetPath = baseDir.resolve(pattern);
        if (Files.exists(targetPath)) {
            matchingPaths.add(targetPath);
        }
        
        // 在子目录中查找
        Files.walkFileTree(baseDir, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (dir.getFileName().toString().equals(pattern)) {
                    matchingPaths.add(dir);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        
        return matchingPaths;
    }
    
    private boolean isUnusedFile(Path file, int thresholdDays) {
        try {
            BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class);
            LocalDateTime lastAccessTime = LocalDateTime.ofInstant(
                attrs.lastAccessTime().toInstant(), ZoneId.systemDefault());
            
            long daysUnused = java.time.Duration.between(lastAccessTime, LocalDateTime.now()).toDays();
            
            String fileName = file.getFileName().toString().toLowerCase();
            boolean isJunkExtension = JUNK_EXTENSIONS.stream()
                .anyMatch(ext -> fileName.endsWith(ext.toLowerCase()));
            
            return daysUnused > thresholdDays || isJunkExtension;
            
        } catch (Exception e) {
            return false;
        }
    }
    
    private FileInfo getFileInfo(Path file) {
        try {
            BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class);
            
            FileInfo info = new FileInfo();
            info.setPath(file.toAbsolutePath().toString());
            info.setSize(attrs.size());
            info.setLastAccessed(LocalDateTime.ofInstant(
                attrs.lastAccessTime().toInstant(), ZoneId.systemDefault()));
            info.setLastModified(LocalDateTime.ofInstant(
                attrs.lastModifiedTime().toInstant(), ZoneId.systemDefault()));
            
            long daysUnused = java.time.Duration.between(info.getLastAccessed(), LocalDateTime.now()).toDays();
            info.setDaysUnused(daysUnused);
            
            return info;
            
        } catch (Exception e) {
            return null;
        }
    }
    
    private boolean deleteFile(File file) {
        if (file.isDirectory()) {
            return deleteDirectory(file);
        } else {
            return file.delete();
        }
    }
    
    private boolean deleteDirectory(File directory) {
        File[] files = directory.listFiles();
        if (files != null) {
            for (File file : files) {
                deleteFile(file);
            }
        }
        return directory.delete();
    }
    
    // 请求和响应类
    public static class ScanRequest {
        private List<String> customPaths;
        private Integer thresholdDays;
        
        public List<String> getCustomPaths() { return customPaths; }
        public void setCustomPaths(List<String> customPaths) { this.customPaths = customPaths; }
        
        public Integer getThresholdDays() { return thresholdDays; }
        public void setThresholdDays(Integer thresholdDays) { this.thresholdDays = thresholdDays; }
    }
    
    public static class CleanRequest {
        private List<String> filesToDelete;
        
        public List<String> getFilesToDelete() { return filesToDelete; }
        public void setFilesToDelete(List<String> filesToDelete) { this.filesToDelete = filesToDelete; }
    }
    
    public static class ScanResult {
        private List<FileInfo> files;
        private int totalFiles;
        private long totalSize;
        private LocalDateTime scanTime;
        
        public List<FileInfo> getFiles() { return files; }
        public void setFiles(List<FileInfo> files) { this.files = files; }
        
        public int getTotalFiles() { return totalFiles; }
        public void setTotalFiles(int totalFiles) { this.totalFiles = totalFiles; }
        
        public long getTotalSize() { return totalSize; }
        public void setTotalSize(long totalSize) { this.totalSize = totalSize; }
        
        public LocalDateTime getScanTime() { return scanTime; }
        public void setScanTime(LocalDateTime scanTime) { this.scanTime = scanTime; }
    }
    
    public static class CleanResult {
        private List<String> deletedFiles;
        private List<String> failedFiles;
        private long freedSpace;
        private LocalDateTime cleanTime;
        
        public List<String> getDeletedFiles() { return deletedFiles; }
        public void setDeletedFiles(List<String> deletedFiles) { this.deletedFiles = deletedFiles; }
        
        public List<String> getFailedFiles() { return failedFiles; }
        public void setFailedFiles(List<String> failedFiles) { this.failedFiles = failedFiles; }
        
        public long getFreedSpace() { return freedSpace; }
        public void setFreedSpace(long freedSpace) { this.freedSpace = freedSpace; }
        
        public LocalDateTime getCleanTime() { return cleanTime; }
        public void setCleanTime(LocalDateTime cleanTime) { this.cleanTime = cleanTime; }
    }
    
    public static class FileInfo {
        private String path;
        private long size;
        private LocalDateTime lastAccessed;
        private LocalDateTime lastModified;
        private long daysUnused;
        
        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
        
        public long getSize() { return size; }
        public void setSize(long size) { this.size = size; }
        
        public LocalDateTime getLastAccessed() { return lastAccessed; }
        public void setLastAccessed(LocalDateTime lastAccessed) { this.lastAccessed = lastAccessed; }
        
        public LocalDateTime getLastModified() { return lastModified; }
        public void setLastModified(LocalDateTime lastModified) { this.lastModified = lastModified; }
        
        public long getDaysUnused() { return daysUnused; }
        public void setDaysUnused(long daysUnused) { this.daysUnused = daysUnused; }
    }
}