# 智能问答系统

## 一、项目概述

### 1.1 项目简介

本项目是一个基于 **TF-IDF（词频-逆文档频率）算法** 的智能问答系统，采用前后端分离架构：

- **后端**: Spring Boot 3.2.0 + WebSocket
- **前端**: React + Vite
- **对话模型**: Python TF-IDF + 余弦相似度

### 1.2 核心功能

| 功能 | 说明 |
|------|------|
| 智能问答 | 基于TF-IDF算法匹配知识库，返回最相关的答案 |
| 文档训练 | 添加新的训练数据，支持PDF/TXT文件切片 |
| 实时通信 | WebSocket支持实时问答 |
| 爬虫工具 | 内置菜鸟教程爬虫，可批量获取训练数据 |
| REST API | 提供HTTP接口供第三方调用 |

### 1.3 技术架构

| 层级 | 技术 |
|------|------|
| 前端 | React 18 + Vite |
| 后端 | Spring Boot 3.2.0 |
| 对话服务 | Python Flask + TF-IDF |
| 通信协议 | WebSocket + HTTP |
| 构建工具 | Maven (后端) + npm (前端) |

---

## 二、环境要求

### 2.1 运行环境

- **Java**: JDK 17+
- **Maven**: 3.6+
- **Python**: 3.8+
- **Node.js**: 16+
- **浏览器**: Chrome、Edge、Firefox等

### 2.2 端口占用

| 端口 | 用途 |
|------|------|
| 8080 | Spring Boot 后端服务 |
| 5000 | Python 对话模型服务 |
| 5173 | 前端开发服务器 |

---

## 三、快速开始

### 3.1 启动所有服务（推荐）

```batch
start_all.bat
```

### 3.2 分别启动

#### 后端服务
```batch
start.bat
```

#### 前端开发
```bash
cd frontend
npm install
npm run dev
```

#### Python对话服务
```bash
cd python
python dialogue_server.py
```

### 3.3 访问系统

- 前端页面: http://localhost:5173
- 后端API: http://localhost:8080

---

## 四、项目文件详解

### 4.1 Java后端文件

#### 4.1.1 ChatDialogApplication.java
```
src/main/java/com/example/chatdialog/ChatDialogApplication.java
```
**作用**: Spring Boot应用主入口类

**主要功能**:
- `@SpringBootApplication` 注解标记为Spring Boot应用
- `main()` 方法启动Spring Boot应用

**关键代码**:
```java
@SpringBootApplication
public class ChatDialogApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChatDialogApplication.class, args);
    }
}
```

---

#### 4.1.2 WebSocketConfig.java
```
src/main/java/com/example/chatdialog/config/WebSocketConfig.java
```
**作用**: WebSocket配置类

**主要功能**:
- 启用WebSocket支持
- 注册WebSocket处理器
- 配置处理器路径映射 (`/ws/chat`)

**关键代码**:
```java
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler(), "/ws/chat").setAllowedOrigins("*");
    }
}
```

---

#### 4.1.3 ChatWebSocketHandler.java
```
src/main/java/com/example/chatdialog/handler/ChatWebSocketHandler.java
```
**作用**: WebSocket消息处理器，处理客户端的实时通信

**主要功能**:
| 方法 | 说明 |
|------|------|
| `afterConnectionEstablished()` | 客户端连接建立时发送欢迎消息 |
| `handleTextMessage()` | 处理问答、训练、状态查询等消息 |
| `afterConnectionClosed()` | 连接关闭时移除会话 |
| `callPythonApi()` | 内部方法，调用Python服务API |
| `broadcastToAll()` | 广播消息给所有连接客户端 |

**消息类型**:
- `question`: 问答请求
- `train`: 训练文档请求
- `status`: 获取模型状态

---

#### 4.1.4 ChatController.java
```
src/main/java/com/example/chatdialog/controller/ChatController.java
```
**作用**: 页面控制器，返回前端页面

**主要功能**:
- 处理根路径 `/` 的GET请求
- 支持两种模式：静态页面(Thymeleaf) 或 跳转前端开发服务器

**关键代码**:
```java
@Controller
public class ChatController {
    @GetMapping("/")
    public String index() {
        if ("vite".equals(frontendMode)) {
            return "redirect:http://localhost:3000";
        }
        return "chat";
    }
}
```

---

#### 4.1.5 DialogueController.java
```
src/main/java/com/example/chatdialog/controller/DialogueController.java
```
**作用**: REST API控制器，提供HTTP接口供前端调用

**API接口列表**:

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/status` | 获取模型状态（是否训练、文档数量） |
| POST | `/api/answer` | 问答接口 |
| POST | `/api/train` | 训练文档接口 |
| POST | `/api/reload` | 重新加载模型 |
| GET | `/api/documents` | 获取文档数量 |

**核心方法**:
- `getStatus()`: 获取模型连接状态和文档数量
- `answer()`: 接收问题，调用Python服务获取答案
- `train()`: 添加新文档到训练库
- `reload()`: 重新加载训练数据
- `callPythonApi()`: 内部方法，HTTP调用Python服务

---

### 4.2 Python对话模型文件

#### 4.2.1 dialogue_model.py
```
python/dialogue_model.py
```
**作用**: TF-IDF对话模型核心实现

**主要类和方法**:

| 类/方法 | 说明 |
|---------|------|
| `DialogueModel` | 对话模型主类 |
| `__init__()` | 初始化，加载训练数据 |
| `tokenize()` | 分词方法，支持中英文 |
| `load_training_data()` | 从JSONL文件加载训练数据 |
| `build_tfidf_index()` | 构建TF-IDF索引 |
| `compute_similarity()` | 计算余弦相似度 |
| `find_answer()` | 查找最相关的答案 |
| `add_document()` | 添加新文档 |
| `save_document()` | 保存文档到JSONL文件 |

**TF-IDF算法原理**:
1. **TF (词频)**: 词在文档中出现的次数
2. **IDF (逆文档频率)**: log(总文档数 / 包含该词的文档数)
3. **TF-IDF = TF × IDF**

---

#### 4.2.2 dialogue_server.py
```
python/dialogue_server.py
```
**作用**: Flask/HTTP服务器，提供REST API接口

**主要功能**:
- 启动HTTP服务器（端口5000）
- 提供REST API接口
- 加载和管理对话模型

**API接口列表**:

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/status` | 获取模型状态 |
| GET | `/health` | 健康检查 |
| POST | `/answer` | 问答接口 |
| POST | `/train` | 训练/添加文档 |
| POST | `/reload` | 重新加载模型 |
| GET | `/documents` | 获取文档数量 |

---

#### 4.2.3 process_training_data.py
```
python/process_training_data.py
```
**作用**: PDF/TXT文件处理脚本，将文档转换为训练数据

**主要类和方法**:

| 类/方法 | 说明 |
|--------|------|
| `PDFProcessor` | PDF处理器类 |
| `__init__()` | 初始化输入输出目录 |
| `extract_text_from_pdf()` | 从PDF提取文本 |
| `clean_text()` | 文本清洗（去除多余空格、换行） |
| `chunk_text()` | 将长文本切片（默认300字符一块） |
| `process()` | 主处理流程 |

**使用方法**:
```bash
python process_training_data.py
```

**输入**: `data/` 目录下的PDF/TXT文件
**输出**: `training_data/training_data.jsonl`

---

#### 4.2.4 crawl_runoob.py
```
python/crawl_runoob.py
```
**作用**: 菜鸟教程爬虫，批量获取训练数据

**主要功能**:
- 爬取菜鸟教程网站内容
- 支持多个教程分类

**支持的教程分类**:

| 分类 | 说明 |
|------|------|
| linux | Linux教程 |
| ds | 数据结构与算法 |
| mysql | MySQL教程 |
| http | HTTP协议教程 |

**使用方法**:
```bash
python crawl_runoob.py
```

**输出**: `training_data/runoob_*.jsonl`

---

#### 4.2.5 train_model.py
```
python/train_model.py
```
**作用**: 简单的模型训练脚本

**主要功能**:
- 初始化对话模型
- 加载训练数据

**使用方法**:
```bash
python train_model.py
```

---

#### 4.2.6 test_api.py
```
python/test_api.py
```
**作用**: API测试脚本

**主要功能**:
- 测试问答API接口
- 发送测试问题并打印响应

**使用方法**:
```bash
python test_api.py
```

---

### 4.3 前端文件

#### 4.3.1 App.jsx
```
frontend/src/App.jsx
```
**作用**: React主组件，包含所有UI和业务逻辑

**主要状态变量**:

| 状态变量 | 说明 |
|---------|------|
| `isConnected` | WebSocket连接状态 |
| `currentMode` | 当前模式 (qa/train) |
| `messages` | 消息列表 |
| `chatInput` | 输入框内容 |
| `trainText` | 训练文本内容 |
| `trainSource` | 训练来源标识 |
| `docCount` | 文档数量 |
| `sidebarOpen` | 侧边栏展开状态 |

**主要功能**:
1. WebSocket连接管理
2. 问答模式UI和逻辑
3. 训练模式UI和逻辑
4. 消息展示和滚动
5. 发送消息处理
6. 模型状态查询

---

#### 4.3.2 main.jsx
```
frontend/src/main.jsx
```
**作用**: React应用入口

**主要功能**:
- 渲染React应用到DOM
- 引入全局样式

---

#### 4.3.3 index.css
```
frontend/src/index.css
```
**作用**: 全局CSS样式文件

**主要样式**:
- 布局样式
- 颜色主题
- 响应式设计
- 动画效果

---

### 4.4 配置文件

#### 4.4.1 pom.xml
```
pom.xml
```
**作用**: Maven项目配置文件

**主要配置**:
- 项目依赖 (Spring Boot, WebSocket等)
- 编译插件
- 项目信息

---

#### 4.4.2 start.bat
```
start.bat
```
**作用**: 启动Spring Boot后端服务

**功能**:
- 编译Java项目
- 启动Spring Boot应用

---

#### 4.4.3 start_all.bat
```
start_all.bat
```
**作用**: 一键启动所有服务

**启动的服务**:
1. Python对话服务 (端口5000)
2. Spring Boot后端 (端口8080)
3. 前端开发服务器 (端口5173)

---

### 4.5 资源文件

#### 4.5.1 chat.html
```
src/main/resources/templates/chat.html
```
**作用**: Thymeleaf模板页面（备用前端）

---

#### 4.5.2 application.properties
```
src/main/resources/application.properties
```
**作用**: Spring Boot配置文件

---

## 五、使用指南

### 5.1 智能问答

1. 在输入框中输入问题
2. 按Enter键或点击发送按钮
3. 系统会自动从知识库中搜索相关内容
4. 返回最匹配的答案及相关来源

### 5.2 添加训练数据

#### 方式一：界面添加
- 打开Web界面 → 训练文档 → 输入内容 → 添加

#### 方式二：文件批量导入

将文件放入 `data/` 目录，运行切片脚本：

```bash
cd python
python process_training_data.py
```

**支持格式**:
- PDF文件 (.pdf)
- 文本文件 (.txt)

#### 方式三：爬取菜鸟教程

```bash
cd python
python crawl_runoob.py
```

### 5.3 API调用

```bash
# 问答
curl -X POST http://localhost:5000/api/answer \
  -H "Content-Type: application/json" \
  -d '{"question": "什么是Linux？"}'

# 训练
curl -X POST http://localhost:5000/api/train \
  -H "Content-Type: application/json" \
  -d '{"text": "训练内容", "source": "来源"}'

# 重新加载
curl -X POST http://localhost:5000/api/reload
```

---

## 六、项目结构

```
d:\奋斗\qy\
├── src/                          # Spring Boot 后端
│   └── main/
│       ├── java/com/example/chatdialog/
│       │   ├── ChatDialogApplication.java       # 主入口
│       │   ├── config/WebSocketConfig.java      # WebSocket配置
│       │   ├── controller/
│       │   │   ├── ChatController.java          # 页面控制器
│       │   │   └── DialogueController.java       # REST API控制器
│       │   └── handler/ChatWebSocketHandler.java # WebSocket处理器
│       └── resources/
│           ├── templates/chat.html               # 页面模板
│           └── application.properties            # 配置文件
│
├── python/                       # Python 对话模型
│   ├── dialogue_model.py        # TF-IDF对话模型核心
│   ├── dialogue_server.py       # Flask HTTP服务器
│   ├── process_training_data.py # PDF/TXT切片脚本
│   ├── crawl_runoob.py          # 菜鸟教程爬虫
│   ├── train_model.py           # 训练脚本
│   └── test_api.py              # API测试
│
├── frontend/                     # React 前端
│   ├── src/
│   │   ├── App.jsx              # 主组件
│   │   ├── main.jsx             # 入口文件
│   │   └── index.css            # 样式文件
│   ├── package.json
│   └── vite.config.js
│
├── data/                        # 训练数据源
│   └── *.pdf, *.txt
│
├── training_data/               # 训练数据输出
│   └── training_data.jsonl
│
├── pom.xml                     # Maven配置
├── start.bat                   # 后端启动脚本
├── start_all.bat               # 全部启动脚本
└── README.md
```

---

## 七、训练数据格式

### 7.1 数据文件

训练数据存储在 `training_data/training_data.jsonl`。

### 7.2 数据格式

JSONL格式（每行一个JSON对象）：

```json
{"text": "Linux是一种自由和开放源码的操作系统", "source": "runoob_linux"}
{"text": "TF-IDF是信息检索常用算法", "source": "algorithm"}
```

### 7.3 字段说明

| 字段 | 说明 |
|------|------|
| text | 文本内容 |
| source | 来源标识 |

---

## 八、常见问题

### 8.1 启动失败

**端口被占用**
```bash
netstat -ano | findstr 8080
taskkill /PID <PID> /F
```

### 8.2 问答无响应

1. 确认Python服务已启动 (端口5000)
2. 检查训练数据文件是否存在
3. 调用 `/api/reload` 重新加载

### 8.3 前端无法连接

1. 检查后端服务8080是否启动
2. 检查Python服务5000是否启动
3. 查看浏览器控制台错误信息

---

## 九、API参考

### 后端API (端口8080)

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/status | 获取状态 |
| GET | / | 首页 |

### 对话API (端口5000)

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/answer | 问答接口 |
| POST | /api/train | 训练接口 |
| POST | /api/reload | 重新加载 |
| GET | /api/documents | 文档数量 |

---

## 十、扩展开发

### 10.1 添加新功能

1. **修改前端**: 在 `frontend/src/App.jsx` 中添加
2. **修改后端**: 在 `src/main/java/` 中添加
3. **修改模型**: 在 `python/dialogue_model.py` 中优化算法

### 10.2 算法优化

当前使用基础TF-IDF，可考虑：
- 使用Embedding (Word2Vec、BERT)
- 添加同义词处理
- 实现向量化检索

---

## 十一、版本信息

**版本**: 1.0.0
**更新日期**: 2026-03-16
