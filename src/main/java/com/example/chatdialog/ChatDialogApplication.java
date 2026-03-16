package com.example.chatdialog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot应用程序主入口
 * 
 * 项目说明：
 * 本项目是一个基于TF-IDF算法的智能问答系统
 * 采用Spring Boot框架构建Web服务
 * 使用WebSocket实现实时通信
 * 
 * 主要特性：
 * 1. TF-IDF算法实现问答匹配
 * 2. WebSocket实时聊天
 * 3. 文档训练和知识库更新
 * 4. REST API接口
 * 
 * 技术栈：
 * - Spring Boot 3.2.0
 * - Spring WebSocket
 * - Spring MVC + Thymeleaf
 * - Maven
 * 
 * @author ChatDialog System
 * @version 1.0.0
 */
@SpringBootApplication
public class ChatDialogApplication {

    /**
     * 主方法
     * Spring Boot应用的入口点
     * 
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 启动Spring Boot应用
        SpringApplication.run(ChatDialogApplication.class, args);
    }
}
