package com.example.chatdialog.config;

import org.springframework.lang.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import com.example.chatdialog.handler.ChatWebSocketHandler;

/**
 * WebSocket配置类
 * 配置WebSocket端点和处理器
 *
 * 功能说明：
 * 1. 启用WebSocket支持
 * 2. 注册WebSocket处理器
 * 3. 配置处理器路径映射
 *
 * @author ChatDialog System
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    /**
     * 注册WebSocket处理器
     * 将ChatWebSocketHandler注册到/ws/chat路径
     *
     * @param registry WebSocket处理器注册表
     */
    @Override
    public void registerWebSocketHandlers(@NonNull WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler(), "/ws/chat").setAllowedOrigins("*");
    }

    /**
     * 创建ChatWebSocketHandler Bean
     *
     * @return ChatWebSocketHandler实例
     */
    @Bean
    @NonNull
    public ChatWebSocketHandler chatWebSocketHandler() {
        return new ChatWebSocketHandler();
    }
}
