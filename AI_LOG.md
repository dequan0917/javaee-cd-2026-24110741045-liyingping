# AI_LOG · AI 协作记录

| 项 | 内容 |
| --- | --- |
| 项目 | 班级学生成绩管理系统（Java EE 课程设计版） |
| 作者 | 李应平（24110741045，24软工一班，昆明学院） |
| AI 工具 | 豆包（对话式 AI 编程助手） |
| 记录日期 | 2026-12-24（2026-12-27 补充评审意见整改记录 #12） |
| 说明 | 每条记录包含时间、工具、目的、提示要点、产出摘要、采纳与修改情况；未采纳建议单独列出并说明原因。所有提交时间均为真实时间，未回填历史日期。 |

## 一、协作记录

| # | 时间 | 工具 | 目的 | 提示要点 | 产出摘要 | 采纳与修改情况 | 对应提交/分支 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 2026-12-24 上午 | 豆包 | 研读课程设计三份文档，确定范围与命名 | 阅读《设计方案》《考核内容及评分要点》《考核大纲》，提取必交材料、分支/PR/标签要求、A 档评分点；题目沿用“班级学生成绩管理系统”，仓库加 `-cd` 后缀，旧仓库不动 | 需求要点清单、交付物清单、仓库命名方案 | 采纳范围与命名；人工确认不引入管理员界面等超范围功能 | 需求分析（对应 docs v0.1） |
| 2 | 2026-12-24 上午 | 豆包 | 需求规格说明书起草 | 按用例图、用例描述、FR/NFR、验收标准、追踪矩阵组织 | 需求规格说明书 v0.1 初稿 | 采纳并修订为 v0.2（补充数据范围、锁定、CSRF 约束）与 v1.0（对齐测试结果） | `docs(需求): 需求规格说明书 v0.1` / v0.2 / v1.0 |
| 3 | 2026-12-24 上午 | 豆包 | 架构与数据库设计 | 三层架构、过滤器链顺序、事务边界、4 张表与索引；要求给出备选方案对比（ADR） | 架构设计说明书（分层/模块/部署图 + ADR-001~006）、数据库设计说明书、接口清单 | 采纳主体；人工调整索引为组合索引 `idx_score_subject_status`、`idx_score_student_status`、`idx_audit_operator_time` 并同步线上库（BUG-004） | `feature/architecture`、`feature/db-schema` 相关提交 |
| 4 | 2026-12-24 上午 | 豆包 | 数据库脚本与演示数据 | 幂等脚本；PBKDF2 摘要而非明文；固定 id 的演示账号/科目/16 条成绩 | `db/score_management_cd.sql`（含 Python 生成的 PBKDF2 摘要） | 采纳；登录实测确认 Python 摘要与 Java `PBEKeySpec` 结果一致 | `feat(db): 初始化脚本` |
| 5 | 2026-12-24 上午 | 豆包 | 后端代码骨架（util/entity/dao/service/filter/servlet） | 分层职责、PreparedStatement、事务模板、PBKDF2、CSRF、统一异常 | 28 个 Java 源文件 + web.xml + 5 个 JSP + CSS | 采纳并逐文件自查；修复编译错误（BUG-003）与自查发现的问题（`handleEdit` 返回值语义 BUG-002、EL 保留字 `${s.void}` BUG-001） | `feature/auth-security`、`feature/score-core`、`feature/stat-export` 等提交 |
| 6 | 2026-12-24 上午 | 豆包 | JUnit 单元测试 | 覆盖统计/排名/汇总/校验/分页/CSV/口令摘要；给出期望值计算 | `ScoreServiceTest`(13)、`PasswordUtilTest`(4)、`CsvUtilTest`(3) | 采纳；首轮 3 个失败经核对为测试数据与断言错误（样本分数写错、原因动作参数写错），人工修正测试而非放宽断言 | `test(unit): 20 个单元测试` 提交 |
| 7 | 2026-12-24 上午 | 豆包 | Maven 构建与离线依赖处理 | JDK8 + IDEA 自带 Maven；离线缺 surefire-junit-platform 时联网补齐 | `mvn clean package` BUILD SUCCESS，`target/score-management-cd.war` | 采纳；人工配置 `JAVA_HOME` 指向 JDK 8 后执行 | `chore(build): pom 与构建配置` |
| 8 | 2026-12-24 上午 | 豆包 | 独立 Tomcat 实例部署 | 复制 conf 到 `deploy-local/`，改端口 18081/18005/18009，不触碰本机 8080 服务 | 部署脚本流程与启动命令 | 采纳；部署成功，`/health` 显示数据库 UP | 部署验证（见部署说明） |
| 9 | 2026-12-24 上午 | 豆包 | 集成验收脚本 | 58 个检查点覆盖认证、锁定、RBAC、数据范围、CRUD+审计、事务回滚、统计数值、CSV、分页、错误页 | PowerShell 脚本 `smoke_cd.ps1`（本地测试资产，不入库） | 采纳；脚本首轮暴露 BUG-001/BUG-002 并推动修复；脚本自身缺陷（BUG-005 误改 id=1、BUG-006 缓存旧令牌）如实登记并修复；最终 `PASS=58 FAIL=0` | 测试资产（测试报告/缺陷记录） |
| 10 | 2026-12-24 中午 | 豆包 | 文档体系与答辩材料整理 | 按考核要点补齐测试用例集、测试报告、缺陷回归、部署说明、工程总结、答辩提纲/演示脚本/AI 使用说明、README、AI_LOG | 11 份 Markdown 文档 + README + AI_LOG | 采纳；人工核对所有数值与实测一致，删除未验证的结论性表述 | `docs/*` 系列提交 |
| 11 | 2026-12-24 中午 | 豆包 | GitHub 仓库创建、分支/PR/标签流程执行 | 通过 GitHub REST API 创建公开仓库，按 dev/feature 模型提交并合并 PR，打 v0.1/v0.2/v0.5/v1.0 标签 | 仓库 `dequan0917/javaee-cd-2026-24110741045-liyingping`（课程设计主仓库，前期实验仓库已更名为 `...-liyingpingl`）与提交历史 | 采纳；人工确认未回填历史时间，提交信息遵循 `类型(范围): 说明` | 全部提交与标签 |
| 12 | 2026-12-27 上午 | 豆包 | 按教师评审意见整改单元测试 | 按《接口清单.md》端点定义补充 Service 层单元测试；数据库操作类增加事务回滚测试，验证审计记录与成绩更新在异常下的原子性 | `AuthServiceTest`(7)、`ScoreServiceEndpointTest`(12)、`ScoreServiceTransactionTest`(6) 与内存连接/DAO 替身；Service/AuthService 增加包内构造注入 | 采纳；`mvn -o -B test` 实跑 45/45 通过；生产默认构造仍走 DBUtil，行为不变；同步测试用例集、测试报告、README 等文档 | `test(service): 按接口清单补充 Service 单元测试与事务回滚测试` |

## 二、未采纳的 AI 建议及原因

| 建议内容 | 提出场景 | 不采纳原因 |
| --- | --- | --- |
| 引入 Spring Boot + Spring Security + MyBatis 快速搭建 | 架构讨论 | 课程考核 Servlet/Filter/JDBC 原生能力与事务边界，框架会遮蔽考核点；ADR-001/ADR-005 记录对比与取舍 |
| 口令用 MD5 或明文存储便于演示 | 认证设计 | 违背评分要点“密码加密存储”与安全底线，改为 PBKDF2-HMAC-SHA256（120000 次迭代 + 随机盐） |
| 统计与排名直接用 SQL `AVG/COUNT/GROUP BY` | 统计设计 | 口径分散、难单元测试；教学规模下改由 Java 循环计算并用 JUnit 固化口径（ADR-004） |
| 成绩直接物理 DELETE | 成绩管理 | 丢失审计关联与误删恢复能力；改为 `status=VOID` 逻辑作废 + 恢复（ADR-003） |
| 增加管理员后台、选课、补考、成绩单打印等模块 | 需求评审 | 超出本次课程设计范围，分散数据范围权限与审计留痕的考核重点 |
| 用脚本把提交时间改到过去几周以“体现迭代” | 仓库运营 | 考核大纲禁止伪造提交时序；坚持真实时间提交，在工程总结中如实说明 |
| 跳过失败用例或放宽断言让构建变绿 | 单元测试首轮失败 | 逐项核对发现是测试样本/断言写错，修正测试数据与断言后 20/20 通过，不降低覆盖标准 |

## 三、AI 产出与提交匹配情况

| 提交批次（分支/PR） | 主要文件 | 是否有对应 AI_LOG 记录 |
| --- | --- | --- |
| 初始化（main） | `.gitignore`、`pom.xml`、`README.md`、`db.properties.example` | 是（#7、#10） |
| `feature/req-docs` | `docs/需求/需求规格说明书.md` v0.1 / v0.2 | 是（#2） |
| `feature/architecture` | `docs/设计/架构设计说明书.md`、`docs/设计/接口清单.md` | 是（#3） |
| `feature/db-schema` | `db/score_management_cd.sql`、`docs/设计/数据库设计说明书.md` | 是（#3、#4） |
| `feature/auth-security` | util、exception、User、UserDao、AuthService、filter、Login/Logout/StatusServlet、web.xml、login/error.jsp、style.css | 是（#5） |
| `feature/score-core` | Subject、Score、SubjectStat、StudentRank、StudentSummary、ScoreAudit、SubjectDao、ScoreDao、ScoreAuditDao、ScoreService、TeacherScoreServlet、TeacherAuditServlet、StudentScoreServlet、teacher/index.jsp、teacher/audit.jsp、student/index.jsp | 是（#5） |
| `feature/tests` | 3 个测试类 | 是（#6） |
| `feature/docs-final` | 测试用例集、测试报告、缺陷回归、部署说明、工程总结、答辩材料、README v1.0、AI_LOG | 是（#1、#8、#9、#10、#11） |

> 统计：上述全部提交批次均可在本表与“协作记录”中找到对应条目，匹配率 100%（≥80% 要求）。

## 四、真实性声明

本记录如实反映 AI 参与环节与人工把关过程；AI 生成的代码与文档均经本人审阅并通过编译、单元测试（45/45）与集成验收（58/58）验证；缺陷 BUG-001~BUG-006 均真实发生并闭环，未伪造运行结果或提交历史。