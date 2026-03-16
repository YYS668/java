package com.example.chatdialog.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 对话REST API控制器
 * 提供HTTP接口供前端调用
 * 底层调用Python TF-IDF对话模型服务
 *
 * 接口说明：
 * 1. GET  /api/status     - 获取模型状态
 * 2. POST /api/answer    - 问答接口
 * 3. POST /api/train    - 训练文档接口
 * 4. POST /api/reload   - 重新加载模型
 * 5. GET  /api/documents - 获取文档数量
 *
 * @author ChatDialog System
 */
@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class DialogueController {

    /** Python服务器基础URL */
    private static final String PYTHON_SERVER_URL = "http://localhost:5000";

    /**
     * 获取模型状态
     * 返回模型是否已训练、文档数量等信息
     *
     * @return 包含连接状态和模型状态的JSON响应
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        Map<String, Object> result = new HashMap<>();

        Map<String, Object> status = callPythonApi("/status", "GET", null);

        if (status != null) {
            result.put("connected", status.get("is_trained"));
            result.put("modelStatus", status);
        } else {
            result.put("connected", false);
            result.put("modelStatus", Map.of("is_trained", false, "document_count", 0));
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 问答接口
     * 接收问题，返回基于训练数据的答案
     *
     * @param request 包含问题的JSON请求体
     * @return 答案JSON响应
     */
    @PostMapping("/answer")
    public ResponseEntity<Map<String, Object>> answer(@RequestBody Map<String, String> request) {
        String question = request.get("question");

        if (question == null || question.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "问题不能为空"));
        }

        String jsonBody = "{\"question\":\"" + escapeJson(question) + "\"}";
        Map<String, Object> answer = callPythonApi("/answer", "POST", jsonBody);

        if (answer != null) {
            return ResponseEntity.ok(answer);
        } else {
            return ResponseEntity.ok(Map.of(
                "answer", "服务暂时不可用，请确保Python服务器正在运行",
                "sources", new ArrayList<>(),
                "status", "error"
            ));
        }
    }

    /**
     * 训练文档接口
     * 添加新的训练文档到知识库
     *
     * @param request 包含文本和来源的JSON请求体
     * @return 训练结果JSON响应
     */
    @PostMapping("/train")
    public ResponseEntity<Map<String, Object>> train(@RequestBody Map<String, String> request) {
        String text = request.get("text");
        String source = request.getOrDefault("source", "user_input");

        if (text == null || text.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "训练文本不能为空"));
        }

        String jsonBody = "{\"text\":\"" + escapeJson(text) + "\",\"source\":\"" + escapeJson(source) + "\"}";
        Map<String, Object> result = callPythonApi("/train", "POST", jsonBody);

        if (result != null && "success".equals(result.get("status"))) {
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "文档添加成功"
            ));
        } else {
            return ResponseEntity.ok(Map.of(
                "status", "error",
                "error", "训练失败"
            ));
        }
    }

    /**
     * 重新加载模型
     * 从文件重新加载训练数据
     *
     * @return 重新加载结果JSON响应
     */
    @PostMapping("/reload")
    public ResponseEntity<Map<String, Object>> reload() {
        Map<String, Object> result = callPythonApi("/reload", "POST", null);

        if (result != null && "success".equals(result.get("status"))) {
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "模型重新加载成功",
                "document_count", result.getOrDefault("document_count", 0)
            ));
        } else {
            return ResponseEntity.ok(Map.of(
                "status", "error",
                "message", "模型重新加载失败"
            ));
        }
    }

    /**
     * 获取文档信息
     * 返回当前加载的文档数量
     *
     * @return 文档信息JSON响应
     */
    @GetMapping("/documents")
    public ResponseEntity<Map<String, Object>> getDocuments() {
        Map<String, Object> status = callPythonApi("/status", "GET", null);

        Map<String, Object> result = new HashMap<>();
        if (status != null) {
            result.put("documentCount", status.getOrDefault("document_count", 0));
        } else {
            result.put("documentCount", 0);
        }
        result.put("info", "当前加载的文档数量");

        return ResponseEntity.ok(result);
    }

    /**
     * 调用Python服务器API
     *
     * @param endpoint API端点
     * @param method HTTP方法
     * @param body 请求体（POST时使用）
     * @return 响应Map
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> callPythonApi(String endpoint, String method, String body) {
        try {
            URL url = new URL(PYTHON_SERVER_URL + endpoint);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();

            conn.setRequestMethod(method);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(10000);

            if (body != null && "POST".equals(method)) {
                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = body.getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }
            }

            int responseCode = conn.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_OK) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) {
                        response.append(line);
                    }

                    com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                    return mapper.readValue(response.toString(), Map.class);
                }
            } else {
                System.err.println("Python API调用失败: " + responseCode);
            }

            conn.disconnect();
        } catch (Exception e) {
            System.err.println("调用Python API异常: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }

    /**
     * JSON字符串转义
     *
     * @param str 原始字符串
     * @return 转义后的字符串
     */
    private String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
}
