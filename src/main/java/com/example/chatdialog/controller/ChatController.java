package com.example.chatdialog.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 页面控制器
 * 负责返回前端页面
 *
 * 功能说明：
 * 处理根路径"/"的GET请求，返回聊天页面
 *
 * @author ChatDialog System
 */
@Controller
public class ChatController {

    @Value("${app.frontend-mode:static}")
    private String frontendMode;

    @GetMapping("/")
    public String index() {
        if ("vite".equals(frontendMode)) {
            return "redirect:http://localhost:3000";
        }
        return "chat";
    }
}
