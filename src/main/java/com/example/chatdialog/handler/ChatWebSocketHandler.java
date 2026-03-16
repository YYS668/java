package com.example.chatdialog.handler;

import org.springframework.lang.NonNull;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * WebSocket消息处理器
 * 处理客户端的WebSocket连接、消息接收和断开
 * 底层调用Python TF-IDF对话模型服务
 *
 * 功能说明：
 * 1. 管理所有活跃的WebSocket连接会话
 * 2. 处理客户端发来的问答请求（调用Python API）
 * 3. 处理文档训练请求（调用Python API）
 * 4. 实现消息广播（一人发送，所有人可见）
 *
 * @author ChatDialog System
 */
public class ChatWebSocketHandler extends TextWebSocketHandler {

    /** 存储所有活跃的WebSocket会话 */
    private static final List<WebSocketSession> sessions = new ArrayList<>();

    /** Python服务器基础URL */
    private static final String PYTHON_SERVER_URL = "http://localhost:5000";

    /**
     * 客户端连接建立时调用
     * 发送欢迎消息，显示当前训练的文档数量
     *
     * @param session WebSocket会话对象
     * @throws Exception 处理异常
     */
    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) throws Exception {
        sessions.add(session);

        System.out.println("新的连接: " + session.getId());

        Map<String, Object> status = callPythonApi("/status", "GET", null);
        int docCount = 0;
        if (status != null && status.get("document_count") != null) {
            docCount = ((Number) status.get("document_count")).intValue();
        }

        String content = "欢迎使用智能问答系统！当前有 " + docCount + " 个文档。";
        TextMessage welcomeMessage = new TextMessage("{\"type\":\"system\",\"content\":\"" + escapeJson(content) + "\",\"status\":\"connected\"}");
        session.sendMessage(welcomeMessage);
    }

    /**
     * 处理接收到的文本消息
     * 根据消息类型执行不同操作：
     * - question: 问答（调用Python API）
     * - train: 训练文档（调用Python API）
     * - status: 获取模型状态（调用Python API）
     *
     * @param session 发送消息的会话
     * @param message 接收到的消息
     * @throws Exception 处理异常
     */
    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) throws Exception {
        String payload = message.getPayload();

        System.out.println("收到消息: " + payload);

        try {
            Map<String, Object> request = parseJson(payload);

            String type = (String) request.get("type");

            if ("question".equals(type)) {
                String question = (String) request.get("content");
                System.out.println("WebSocket收到问题: " + question);

                Map<String, Object> answer = callPythonApi("/answer", "POST",
                    "{\"question\":\"" + escapeJson(question) + "\"}");
                System.out.println("Python返回答案");

                String responseJson = buildResponseJson(answer);
                session.sendMessage(new TextMessage(responseJson));
                System.out.println("已发送答案");

            } else if ("train".equals(type)) {
                String text = (String) request.get("content");
                String source = (String) request.getOrDefault("source", "user_input");

                Map<String, Object> result = callPythonApi("/train", "POST",
                    "{\"text\":\"" + escapeJson(text) + "\",\"source\":\"" + escapeJson(source) + "\"}");

                boolean success = result != null && "success".equals(result.get("status"));

                String responseJson = "{\"type\":\"system\",\"content\":\"" +
                    (success ? "训练成功！" : "训练失败") + "\",\"status\":\"" +
                    (success ? "success" : "error") + "\"}";
                session.sendMessage(new TextMessage(responseJson));

            } else if ("status".equals(type)) {
                Map<String, Object> status = callPythonApi("/status", "GET", null);
                String responseJson = "{\"type\":\"system\",\"content\":\"模型状态: " +
                    (status != null ? status.get("document_count") : 0) + " 个文档\",\"status\":\"success\",\"modelStatus\":" +
                    buildJsonFromMap(status) + "}";
                session.sendMessage(new TextMessage(responseJson));

            } else {
                Map<String, Object> answer = callPythonApi("/answer", "POST",
                    "{\"question\":\"" + escapeJson(payload) + "\"}");
                String responseJson = buildResponseJson(answer);
                session.sendMessage(new TextMessage(responseJson));
            }

        } catch (Exception e) {
            e.printStackTrace();

            String errorJson = "{\"type\":\"error\",\"content\":\"处理消息失败: " +
                escapeJson(e.getMessage()) + "\",\"status\":\"error\"}";
            session.sendMessage(new TextMessage(errorJson));
        }
    }

    /**
     * 连接关闭时调用
     * 移除会话并记录日志
     *
     * @param session 关闭的会话
     * @param status 关闭状态
     * @throws Exception 处理异常
     */
    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull org.springframework.web.socket.CloseStatus status) throws Exception {
        sessions.remove(session);

        System.out.println("连接关闭: " + session.getId());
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
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);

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
     * 广播消息给所有连接的客户端
     *
     * @param message 要广播的消息
     */
    @SuppressWarnings("unused")
    private void broadcastToAll(@NonNull TextMessage message) {
        for (WebSocketSession s : sessions) {
            try {
                if (s.isOpen()) {
                    s.sendMessage(message);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 解析JSON字符串为Map
     *
     * @param json JSON格式字符串
     * @return 解析后的Map对象
     */
    private Map<String, Object> parseJson(@NonNull String json) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of("content", json, "type", "question");
        }
    }

    /**
     * 构建问答响应JSON
     *
     * @param answer 答案Map对象
     * @return JSON字符串
     */
    @SuppressWarnings("unchecked")
    private String buildResponseJson(Map<String, Object> answer) {
        if (answer == null) {
            answer = Map.of("answer", "服务暂时不可用", "sources", java.util.Collections.emptyList(), "status", "error");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("{\"type\":\"answer\",\"content\":\"");
        sb.append(escapeJson((String) answer.getOrDefault("answer", "")));
        sb.append("\",\"sources\":");
        
        Object sourcesObj = answer.get("sources");
        if (sourcesObj instanceof Iterable) {
            sb.append("[");
            boolean first = true;
            for (Object item : (Iterable<?>) sourcesObj) {
                if (!first) sb.append(",");
                first = false;
                sb.append("\"").append(escapeJson(String.valueOf(item))).append("\"");
            }
            sb.append("]");
        } else {
            sb.append("[]");
        }
        
        sb.append(",\"status\":\"");
        sb.append(answer.getOrDefault("status", "success"));
        sb.append("\"}");
        return sb.toString();
    }

    /**
     * 将Map对象转换为JSON字符串
     *
     * @param map 要转换的Map
     * @return JSON字符串
     */
    private String buildJsonFromMap(Map<String, Object> map) {
        if (map == null) return "{}";
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        boolean first = true;

        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (!first) sb.append(",");
            first = false;

            sb.append("\"").append(entry.getKey()).append("\":");

            if (entry.getValue() instanceof Number) {
                sb.append(entry.getValue());
            } else {
                sb.append("\"").append(escapeJson(String.valueOf(entry.getValue()))).append("\"");
            }
        }

        sb.append("}");
        return sb.toString();
    }

    /**
     * JSON字符串转义
     *
     * @param str 原始字符串
     * @return 转义后的字符串
     */
    private String escapeJson(@NonNull String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
}
