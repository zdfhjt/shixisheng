# 实习僧数据分析系统

基于 Spring Boot 3 + Vue 3 + MongoDB 的实习职位数据分析平台

## 技术栈

### 后端
- **Spring Boot 3.2.0** - 主框架
- **Spring Data MongoDB** - NoSQL 数据库访问
- **WebFlux** - 响应式爬虫
- **Jsoup** - HTML 解析
- **Lombok** - 代码简化

### 前端
- **Vue 3** - 前端框架
- **Vite** - 构建工具
- **Element Plus** - UI 组件库
- **ECharts** - 数据可视化
- **Axios** - HTTP 客户端
- **Pinia** - 状态管理

### 数据库
- **MongoDB** - NoSQL 文档数据库

## 项目结构

```
shixiseng-analyzer/
├── src/main/java/com/example/shixiseng/
│   ├── config/          # 配置类
│   ├── controller/      # REST API 控制器
│   ├── entity/          # MongoDB 实体类
│   ├── repository/      # 数据访问层
│   └── service/         # 业务逻辑层
├── src/main/resources/
│   └── application.yml  # 配置文件
├── shixiseng-web/       # Vue3 前端项目
│   ├── src/
│   │   ├── api/         # API 接口
│   │   ├── views/       # 页面组件
│   │   ├── router/      # 路由配置
│   │   └── stores/      # Pinia 状态管理
│   └── package.json
└── pom.xml
```

## 功能特性

1. **数据爬取**
   - 从实习僧网站爬取实习职位数据
   - 支持公司详情爬取
   - 模拟数据生成（用于测试）

2. **数据分析**
   - 城市分布统计
   - 薪资分析
   - 公司规模分析
   - 行业分布分析
   - 热门标签分析
   - 工作天数/实习时长分析

3. **数据可视化**
   - 多种图表展示（柱状图、饼图、折线图）
   - 实时数据更新
   - 交互式数据探索

4. **职位搜索**
   - 关键词搜索
   - 城市/分类筛选
   - 分页展示

## 快速开始

### 1. 启动 MongoDB

确保 MongoDB 已安装并运行在默认端口 27017：

```bash
# Windows
mongod --dbpath E:\mongodb\data

# 或使用 MongoDB Compass 连接
```

### 2. 启动后端服务

```bash
cd shixiseng-analyzer
mvn spring-boot:run
```

后端服务将运行在 http://localhost:8080

### 3. 生成模拟数据（可选）

```bash
curl -X POST http://localhost:8080/api/mock/generate?count=200
```

### 4. 启动前端

```bash
cd shixiseng-web
npm install
npm run dev
```

前端将运行在 http://localhost:3000

## API 接口

### 数据分析
- `GET /api/analysis/overview` - 概览统计
- `GET /api/analysis/city-distribution` - 城市分布
- `GET /api/analysis/salary` - 薪资分析
- `GET /api/analysis/company-scale` - 公司规模
- `GET /api/analysis/industry` - 行业分布
- `GET /api/analysis/hot-tags` - 热门标签

### 数据爬取
- `POST /api/spider/start` - 启动爬虫
- `POST /api/spider/company/{companyId}` - 爬取公司详情

### 职位管理
- `GET /api/internships` - 获取职位列表
- `GET /api/internships/{id}` - 获取职位详情
- `DELETE /api/internships/{id}` - 删除职位

## 页面说明

1. **数据概览** - 展示总体统计数据和关键指标
2. **城市分析** - 城市分布地图和排名
3. **薪资分析** - 薪资区间和对比分析
4. **公司分析** - 公司规模和行业分布
5. **职位搜索** - 搜索和筛选职位
6. **数据管理** - 数据爬取和管理操作

## 注意事项

1. 实际爬取功能需要实习僧网站可访问
2. 爬虫配置了延迟，避免对目标网站造成压力
3. 建议使用模拟数据进行功能测试
4. MongoDB 需要预先安装并启动

## 许可证

MIT License
