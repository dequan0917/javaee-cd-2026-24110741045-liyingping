# 班级学生成绩管理系统（Java EE 课程设计版）

> Java EE 及高级开发课程设计 · 昆明学院 · 李应平（24110741045，24软工一班）

| 项 | 内容 |
| --- | --- |
| 题目 | 班级学生成绩管理系统（课程设计版） |
| 抽题编号 | 课程统一选题“班级学生成绩管理系统”（未另发抽签号，以课程登记为准） |
| 仓库 | `https://github.com/dequan0917/javaee-cd-2026-24110741045-liyingping` |
| 版本 | v1.0（答辩版） |

## 功能简介

- **教师端**：登录后仅能管理**本人任教科目**的成绩——按科目/状态/关键字筛选分页、新增、修改（原因必填）、作废/恢复（原因必填，状态机）、按科目统计（人数/平均分/及格人数/及格率/最高最低分）、学生学分加权排名、导出 CSV、查看成绩修改记录（审计）。
- **学生端**：仅查看本人有效成绩明细与个人汇总（算术平均分、学分加权平均分、及格率、已获学分）。
- **安全与一致性**：PBKDF2-HMAC-SHA256 口令摘要、连续 5 次失败锁定 10 分钟、防会话固定、全站 POST CSRF 校验、角色 + 数据范围双层鉴权、成绩变更与审计同事务、唯一约束 + 条件更新 + PRG 防重复提交、统一 403/404/500 错误页。

## 技术栈

| 类别 | 选型 |
| --- | --- |
| 语言 / 运行环境 | Java 8（JDK 1.8.0_261） |
| Web | Servlet 3.1、JSP 2.3、JSTL 1.2、Filter、EL 3.0 |
| 持久层 | 原生 JDBC + DAO 模式（`mysql-connector-j 8.0.33`），手写事务模板 |
| 数据库 | MySQL 8.0（InnoDB / utf8mb4），库名 `score_management_cd` |
| 视图 | JSP（`WEB-INF/views` 下不可直连）+ 原生 CSS |
| 构建 | Maven（`maven-compiler-plugin 3.13.0`、`maven-war-plugin 3.3.2`、`maven-surefire-plugin 3.2.5`） |
| 测试 | JUnit 5（`junit-jupiter 5.10.2`）+ PowerShell 自动化验收脚本 |
| 部署 | Apache Tomcat 8.5.0（WAR `score-management-cd.war`，上下文 `/score-management-cd`） |

## 运行步骤（快速开始）

更完整的说明（含独立 Tomcat 实例与常见问题）见 [`docs/部署说明.md`](docs/部署说明.md)。

### 1. 初始化数据库（MySQL 8）

```bash
mysql -uroot -p --default-character-set=utf8mb4 < db/score_management_cd.sql
```

创建 `score_management_cd` 库与 4 张表，并写入演示数据（脚本幂等，可重复执行）。

### 2. 配置数据库连接

复制 `src/main/resources/db.properties.example` 为同目录 `db.properties` 并填写本机账号口令（`db.properties` 已 gitignore，不会提交）；也可用环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 覆盖。

### 3. 构建（自动执行 45 个单元测试）

```bash
mvn clean package
```

产物：`target/score-management-cd.war`。

### 4. 部署与启动

将 WAR 拷贝到 Tomcat 的 `webapps/`（或按部署说明使用独立 `CATALINA_BASE` 与独立端口），启动后访问：

| 地址 | 作用 |
| --- | --- |
| `http://localhost:8080/score-management-cd/`（实测独立实例为 `:18081`） | 自动进入登录页 |
| `/score-management-cd/hello?name=同学` | 编码与容器信息验证 |
| `/score-management-cd/health` | 数据库连通性检查（UP/DOWN） |

### 5. 演示账号（密码均为 `123456`）

| 角色 | 账号 | 姓名 | 说明 |
| --- | --- | --- | --- |
| 教师 | teacher1 | 张伟 | 任教 Java程序设计（CS101，4.0 学分）、数据库原理（CS102，3.5 学分） |
| 教师 | teacher2 | 李娜 | 任教 数据结构（CS201，4.0）、高等数学（MA101，4.0） |
| 学生 | 20230001 / 20230002 / 20230003 / 20230004 | 李小明 / 王小华 / 赵小雨 / 陈小满 | 24软工一班 |

## 目录说明

```text
score-management-cd/
├── README.md                     本文件
├── AI_LOG.md                     AI 协作记录（时间/目的/提示要点/产出/采纳与修改）
├── pom.xml                       Maven 构建（war 包名 score-management-cd）
├── .gitignore                    排除 target、IDE、db.properties、本地部署目录等
├── db/
│   └── score_management_cd.sql   建库、建表、索引与演示数据（幂等）
├── docs/
│   ├── 需求/需求规格说明书.md      v0.1→v0.2→v1.0，用例图/用例描述/FR/NFR/验收标准/追踪矩阵
│   ├── 设计/架构设计说明书.md      分层图/模块图/部署图/关键设计/ADR-001~006
│   ├── 设计/数据库设计说明书.md    E-R 图、表结构、索引与查询匹配、扩展说明
│   ├── 设计/接口清单.md           Servlet 端点、参数规则、错误码与业务规则
│   ├── 测试/测试用例集.md          UT-01~45、T01~T56、人工补测
│   ├── 测试/测试报告.md           45 单元 + 58 集成检查点结果与关键数值
│   ├── 测试/评审意见整改说明.md   按接口清单补 Service 单测、事务回滚单测的整改记录
│   ├── 测试/缺陷登记与回归记录.md  BUG-001~006 与 R1~R3 回归
│   ├── 部署说明.md               环境、建库、配置、构建、独立 Tomcat、验证、FAQ
│   ├── 工程总结报告.md            落地对照、质量数据、不足与改进
│   └── 答辩/                     答辩提纲、演示脚本、AI 使用说明、答辩演示 PPTX
├── src/
│   ├── main/java/com/score/
│   │   ├── filter/               EncodingFilter、CsrfFilter、AuthFilter
│   │   ├── servlet/              Login/Logout/Status/StudentScore/TeacherScore/TeacherAudit
│   │   ├── service/              AuthService（登录锁定）、ScoreService（业务/事务/统计/导出）
│   │   ├── dao/                  UserDao、SubjectDao、ScoreDao、ScoreAuditDao
│   │   ├── entity/               User、Subject、Score、ScoreAudit、SubjectStat、StudentRank、StudentSummary
│   │   ├── exception/            BusinessException、ForbiddenException
│   │   └── util/                 DBUtil、PasswordUtil、TextUtil、CsvUtil
│   ├── main/resources/           db.properties.example（模板）
│   ├── main/webapp/
│   │   ├── WEB-INF/web.xml       过滤器顺序、Servlet 映射、错误页、会话超时
│   │   ├── WEB-INF/views/        login.jsp、error.jsp、teacher/(index,audit).jsp、student/index.jsp
│   │   └── css/style.css
│   └── test/java/com/score/      ScoreServiceTest、AuthServiceTest、ScoreServiceEndpointTest、ScoreServiceTransactionTest、PasswordUtilTest、CsvUtilTest
```

## 分支模型、提交规范与里程碑

- 分支：`main`（稳定）← `dev`（集成）← `feature/*`（功能）；功能分支经 Pull Request 合并，里程碑经 PR 由 `dev` 合并到 `main`。
- 提交信息：`类型(范围): 说明`，类型：`feat / fix / refactor / docs / test / chore`。
- 标签：`v0.1` 需求冻结、`v0.2` 架构评审、`v0.5` 中期可运行、`v1.0` 答辩版。
- 文档迭代：需求规格说明书 v0.1→v0.2→v1.0；架构设计说明书在中期补充 ADR 与索引对照；测试报告按 R1→R3 更新。

## 测试

```bash
mvn clean test        # 45 个 JUnit 用例（ScoreServiceTest 13、AuthServiceTest 7、ScoreServiceEndpointTest 12、ScoreServiceTransactionTest 6、PasswordUtilTest 4、CsvUtilTest 3）
```

集成验收：在已部署环境运行验收脚本（58 个检查点，覆盖认证锁定、越权、CSRF、增改作废恢复与审计、事务回滚、统计排名数值、CSV、分页筛选、错误页），最近一次结果 `TOTAL PASS=58 FAIL=0`，详见 `docs/测试/测试报告.md`。

## AI 工具使用声明

本课程设计使用对话式 AI 助手（豆包）辅助完成需求梳理、代码骨架与自查、单元测试与验收脚本编写、文档初稿整理；所有 AI 产出均经本人审阅、修改并通过编译、单元测试与集成验收验证。详细记录（含未采纳的 AI 建议及原因）见根目录 [`AI_LOG.md`](AI_LOG.md) 与 [`docs/答辩/AI使用说明.md`](docs/答辩/AI使用说明.md)。

## 文档索引

- 需求：[docs/需求/需求规格说明书.md](docs/需求/需求规格说明书.md)
- 架构：[docs/设计/架构设计说明书.md](docs/设计/架构设计说明书.md)
- 数据库：[docs/设计/数据库设计说明书.md](docs/设计/数据库设计说明书.md)
- 接口：[docs/设计/接口清单.md](docs/设计/接口清单.md)
- 测试：[测试用例集](docs/测试/测试用例集.md) · [测试报告](docs/测试/测试报告.md) · [缺陷与回归](docs/测试/缺陷登记与回归记录.md)
- 部署：[docs/部署说明.md](docs/部署说明.md)
- 总结：[docs/工程总结报告.md](docs/工程总结报告.md)
- 答辩：[答辩提纲](docs/答辩/答辩提纲.md) · [演示脚本](docs/答辩/演示脚本.md) · [AI 使用说明](docs/答辩/AI使用说明.md) · [答辩演示 PPTX](docs/答辩/班级学生成绩管理系统-课程设计答辩-李应平.pptx)