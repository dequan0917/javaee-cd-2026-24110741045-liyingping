<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>教师端 · 成绩管理 - 班级学生成绩管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="topbar">
    <div class="brand">班级学生成绩管理系统 · 课程设计版</div>
    <nav>
        <a class="active" href="${ctx}/teacher/score">成绩管理</a>
        <a href="${ctx}/teacher/audit">修改记录</a>
        <span class="user">教师：<c:out value="${sessionScope.loginUser.realName}"/>（<c:out value="${sessionScope.loginUser.username}"/>）</span>
        <a class="logout" href="${ctx}/logout">退出登录</a>
    </nav>
</div>

<div class="container">

    <c:if test="${not empty flashMessage}">
        <div class="alert alert-success"><c:out value="${flashMessage}"/></div>
    </c:if>
    <c:if test="${not empty errorMessage}">
        <div class="alert alert-error"><c:out value="${errorMessage}"/></div>
    </c:if>

    <!-- 统计卡片：仅统计有效成绩，受科目筛选影响 -->
    <div class="stat-grid">
        <div class="stat-card">
            <div class="num">${statTotal}</div>
            <div class="label">有效成绩记录</div>
        </div>
        <div class="stat-card green">
            <div class="num">${statPass}</div>
            <div class="label">及格记录（≥60 分）</div>
        </div>
        <div class="stat-card red">
            <div class="num">${statFail}</div>
            <div class="label">不及格记录</div>
        </div>
        <div class="stat-card orange">
            <div class="num">${statSubjectCount}</div>
            <div class="label">统计科目数</div>
        </div>
    </div>

    <!-- 按科目统计 -->
    <div class="card">
        <h2>按科目统计 <span class="sub">只统计“有效”成绩，已作废成绩不计入；由 Java 循环计算，不使用 SQL 聚合函数</span></h2>
        <div class="table-wrap">
            <table class="table">
                <thead>
                <tr>
                    <th>科目代码</th>
                    <th>科目名称</th>
                    <th class="num">学分</th>
                    <th class="num">人数</th>
                    <th class="num">平均分</th>
                    <th class="num">及格人数</th>
                    <th class="num">及格率</th>
                    <th class="num">最高分</th>
                    <th class="num">最低分</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="st" items="${stats}">
                    <tr>
                        <td><c:out value="${st.subjectCode}"/></td>
                        <td><c:out value="${st.subjectName}"/></td>
                        <td class="num">${st.creditText}</td>
                        <td class="num">${st.count}</td>
                        <td class="num">${st.averageText}</td>
                        <td class="num">${st.passCount}</td>
                        <td class="num">${st.passRateText}%</td>
                        <td class="num">${st.maxScoreText}</td>
                        <td class="num">${st.minScoreText}</td>
                    </tr>
                </c:forEach>
                <c:if test="${empty stats}">
                    <tr><td colspan="9" class="empty">暂无统计结果</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </div>

    <!-- 学生排名 -->
    <div class="card">
        <h2>学生排名 <span class="sub">按学分加权平均分降序：Σ(成绩×学分) ÷ Σ学分，仅统计有效成绩</span></h2>
        <div class="table-wrap">
            <table class="table">
                <thead>
                <tr>
                    <th class="center">名次</th>
                    <th>学号</th>
                    <th>姓名</th>
                    <th>班级</th>
                    <th class="num">有效成绩数</th>
                    <th class="num">加权平均分</th>
                    <th class="num">及格率</th>
                    <th class="num">不及格数</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="r" items="${ranking}">
                    <tr>
                        <td class="center">${r.rank}</td>
                        <td><c:out value="${r.studentNo}"/></td>
                        <td><c:out value="${r.studentName}"/></td>
                        <td><c:out value="${r.className}"/></td>
                        <td class="num">${r.count}</td>
                        <td class="num"><b>${r.weightedAverageText}</b></td>
                        <td class="num">${r.passRateText}%</td>
                        <td class="num">${r.failCount}</td>
                    </tr>
                </c:forEach>
                <c:if test="${empty ranking}">
                    <tr><td colspan="8" class="empty">暂无排名数据</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </div>

    <!-- 成绩明细 -->
    <div class="card">
        <h2>成绩明细 <span class="sub">仅显示本人任教科目；列表受科目、状态、关键字筛选影响，分页每页 10 条</span></h2>

        <form class="filters" method="get" action="${ctx}/teacher/score">
            <label>科目
                <select name="subjectId">
                    <option value="">全部任教科目</option>
                    <c:forEach var="sub" items="${subjects}">
                        <option value="${sub.id}" ${filterSubjectId == sub.id ? 'selected' : ''}><c:out value="${sub.displayName}"/></option>
                    </c:forEach>
                </select>
            </label>
            <label>状态
                <select name="status">
                    <option value="" ${empty filterStatus ? 'selected' : ''}>全部状态</option>
                    <option value="NORMAL" ${filterStatus == 'NORMAL' ? 'selected' : ''}>有效</option>
                    <option value="VOID" ${filterStatus == 'VOID' ? 'selected' : ''}>已作废</option>
                </select>
            </label>
            <label>关键字
                <input type="text" name="keyword" maxlength="50" placeholder="学号 / 姓名 / 科目" value="<c:out value='${filterKeyword}'/>">
            </label>
            <button type="submit" class="btn btn-primary">查询</button>
            <a class="btn" href="${ctx}/teacher/score">重置</a>
            <c:url var="exportUrl" value="/teacher/score">
                <c:param name="action" value="export"/>
                <c:if test="${not empty filterSubjectId}"><c:param name="subjectId" value="${filterSubjectId}"/></c:if>
                <c:if test="${not empty filterKeyword}"><c:param name="keyword" value="${filterKeyword}"/></c:if>
                <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
            </c:url>
            <a class="btn" href="${exportUrl}">导出 CSV</a>
        </form>

        <div class="table-wrap">
            <table class="table">
                <thead>
                <tr>
                    <th>学号</th>
                    <th>姓名</th>
                    <th>班级</th>
                    <th>科目</th>
                    <th>考试日期</th>
                    <th class="num">成绩</th>
                    <th class="center">状态</th>
                    <th>操作</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="s" items="${scores}">
                    <tr>
                        <td><c:out value="${s.studentNo}"/></td>
                        <td><c:out value="${s.studentName}"/></td>
                        <td><c:out value="${s.className}"/></td>
                        <td><c:out value="${s.subjectName}"/></td>
                        <td class="nowrap"><c:out value="${s.examDateText}"/></td>
                        <td class="num">
                            <c:choose>
                                <c:when test="${s['void']}"><span class="badge badge-void">${s.scoreText}</span></c:when>
                                <c:when test="${s.passed}"><b>${s.scoreText}</b></c:when>
                                <c:otherwise><span class="badge badge-fail">${s.scoreText}</span></c:otherwise>
                            </c:choose>
                        </td>
                        <td class="center">
                            <span class="badge ${s.normal ? 'badge-normal' : 'badge-void'}">
                                <c:choose><c:when test="${s.normal}">有效</c:when><c:otherwise>已作废</c:otherwise></c:choose>
                            </span>
                        </td>
                        <td class="op-cell">
                            <c:choose>
                                <c:when test="${s.normal}">
                                    <a class="btn btn-sm" href="${ctx}/teacher/score?action=edit&id=${s.id}">编辑</a>
                                    <form class="inline-form" method="post" action="${ctx}/teacher/score">
                                        <input type="hidden" name="_csrf" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="void">
                                        <input type="hidden" name="id" value="${s.id}">
                                        <input type="text" name="reason" maxlength="200" placeholder="作废原因（必填）" required>
                                        <button type="submit" class="btn btn-danger btn-sm">作废</button>
                                    </form>
                                </c:when>
                                <c:otherwise>
                                    <form class="inline-form" method="post" action="${ctx}/teacher/score">
                                        <input type="hidden" name="_csrf" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="restore">
                                        <input type="hidden" name="id" value="${s.id}">
                                        <input type="text" name="reason" maxlength="200" placeholder="恢复原因（必填）" required>
                                        <button type="submit" class="btn btn-success btn-sm">恢复</button>
                                    </form>
                                </c:otherwise>
                            </c:choose>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty scores}">
                    <tr><td colspan="8" class="empty">没有符合条件的成绩记录</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>

        <div class="pagination">
            <span>共 ${page.total} 条记录，第 ${page.pageNo} / ${page.totalPages} 页</span>
            <span class="spacer"></span>
            <c:if test="${page.hasPrev}">
                <c:url var="prevUrl" value="/teacher/score">
                    <c:param name="page" value="${page.pageNo - 1}"/>
                    <c:if test="${not empty filterSubjectId}"><c:param name="subjectId" value="${filterSubjectId}"/></c:if>
                    <c:if test="${not empty filterKeyword}"><c:param name="keyword" value="${filterKeyword}"/></c:if>
                    <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
                </c:url>
                <a class="btn btn-sm" href="${prevUrl}">上一页</a>
            </c:if>
            <c:if test="${page.hasNext}">
                <c:url var="nextUrl" value="/teacher/score">
                    <c:param name="page" value="${page.pageNo + 1}"/>
                    <c:if test="${not empty filterSubjectId}"><c:param name="subjectId" value="${filterSubjectId}"/></c:if>
                    <c:if test="${not empty filterKeyword}"><c:param name="keyword" value="${filterKeyword}"/></c:if>
                    <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
                </c:url>
                <a class="btn btn-sm" href="${nextUrl}">下一页</a>
            </c:if>
        </div>
    </div>

    <!-- 新增 / 修改表单 -->
    <div class="card">
        <h2>
            <c:choose>
                <c:when test="${editingFlag}">
                    修改成绩 <span class="sub">成绩编号 #<c:out value="${formId}"/>；学生与科目不可改；修改原因必填（≤200 字），保存后写入审计记录</span>
                </c:when>
                <c:otherwise>
                    新增成绩 <span class="sub">只能选择本人任教的科目；同一学生同一科目同一考试日期只能有一条记录；考试日期不得晚于今天</span>
                </c:otherwise>
            </c:choose>
        </h2>

        <form method="post" action="${ctx}/teacher/score" class="form-grid">
            <input type="hidden" name="_csrf" value="${sessionScope.csrfToken}">
            <input type="hidden" name="action" value="save">
            <c:if test="${editingFlag}">
                <input type="hidden" name="id" value="<c:out value='${formId}'/>">
            </c:if>

            <div class="form-row">
                <c:choose>
                    <c:when test="${editingFlag}">
                        <label>学生（不可修改）</label>
                        <div class="form-readonly">
                            <c:choose>
                                <c:when test="${not empty formStudentName}"><c:out value="${formStudentName}"/></c:when>
                                <c:otherwise>保持原记录学生不变</c:otherwise>
                            </c:choose>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <label for="studentId">学生</label>
                        <select id="studentId" name="studentId" required>
                            <option value="">请选择学生</option>
                            <c:forEach var="stu" items="${students}">
                                <option value="${stu.id}" ${formStudentId == stu.id ? 'selected' : ''}>
                                    <c:out value="${stu.username}"/> <c:out value="${stu.realName}"/>
                                </option>
                            </c:forEach>
                        </select>
                    </c:otherwise>
                </c:choose>
            </div>

            <div class="form-row">
                <c:choose>
                    <c:when test="${editingFlag}">
                        <label>科目（不可修改）</label>
                        <div class="form-readonly">
                            <c:choose>
                                <c:when test="${not empty formSubjectName}"><c:out value="${formSubjectName}"/></c:when>
                                <c:otherwise>保持原记录科目不变</c:otherwise>
                            </c:choose>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <label for="subjectId">科目</label>
                        <select id="subjectId" name="subjectId" required>
                            <option value="">请选择科目</option>
                            <c:forEach var="sub" items="${subjects}">
                                <option value="${sub.id}" ${formSubjectId == sub.id ? 'selected' : ''}>
                                    <c:out value="${sub.displayName}"/>（<c:out value="${sub.creditText}"/> 学分）
                                </option>
                            </c:forEach>
                        </select>
                    </c:otherwise>
                </c:choose>
            </div>

            <div class="form-row">
                <label for="score">分数（0 ~ 100，最多两位小数）</label>
                <input id="score" type="text" name="score" maxlength="6" inputmode="decimal"
                       placeholder="例如 88 或 88.50" value="<c:out value='${formScore}'/>" required>
            </div>

            <div class="form-row">
                <label for="examDate">考试日期</label>
                <input id="examDate" type="date" name="examDate" value="<c:out value='${formExamDate}'/>" required>
            </div>

            <c:choose>
                <c:when test="${editingFlag}">
                    <div class="form-row">
                        <label for="reason">修改原因（必填，≤200 字）</label>
                        <input id="reason" type="text" name="reason" maxlength="200"
                               placeholder="例如：登分录入错误，核对试卷后更正"
                               value="<c:out value='${formReason}'/>" required>
                    </div>
                    <div class="actions">
                        <button type="submit" class="btn btn-primary">保存修改</button>
                        <a class="btn" href="${ctx}/teacher/score">取消编辑</a>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="actions">
                        <button type="submit" class="btn btn-primary">新增成绩</button>
                        <a class="btn" href="${ctx}/teacher/score">清空</a>
                    </div>
                </c:otherwise>
            </c:choose>
        </form>
    </div>

</div>
</body>
</html>