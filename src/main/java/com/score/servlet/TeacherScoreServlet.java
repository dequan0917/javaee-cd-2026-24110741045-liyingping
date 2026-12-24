package com.score.servlet;

import com.score.entity.Score;
import com.score.entity.StudentRank;
import com.score.entity.Subject;
import com.score.entity.SubjectStat;
import com.score.entity.User;
import com.score.exception.BusinessException;
import com.score.exception.ForbiddenException;
import com.score.filter.AuthFilter;
import com.score.service.ScoreService;
import com.score.util.TextUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.sql.SQLException;
import java.util.List;

/**
 * 教师端成绩管理 Servlet，映射 /teacher/score。
 * <p>
 * 一个 Servlet 通过 action 参数承载教师的全部写操作与查询：
 * </p>
 * <table border="1">
 *   <tr><th>action</th><th>方法</th><th>作用</th></tr>
 *   <tr><td>list（默认）</td><td>GET</td><td>按筛选条件分页查询成绩 + 按科目统计 + 学生排名</td></tr>
 *   <tr><td>edit</td><td>GET</td><td>查出本人任教范围内的某条成绩，回填编辑表单</td></tr>
 *   <tr><td>export</td><td>GET</td><td>按当前筛选条件导出 CSV（UTF-8 带 BOM）</td></tr>
 *   <tr><td>save</td><td>POST</td><td>无 id 新增；有 id 修改（修改原因必填）</td></tr>
 *   <tr><td>void</td><td>POST</td><td>作废成绩（须填原因）</td></tr>
 *   <tr><td>restore</td><td>POST</td><td>恢复已作废成绩（须填原因）</td></tr>
 * </table>
 * <p>所有写操作成功后使用 PRG（Post-Redirect-Get）重定向回列表，防止 F5 重复提交。</p>
 */
public class TeacherScoreServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String VIEW = "/WEB-INF/views/teacher/index.jsp";
    private static final String ERROR_VIEW = "/WEB-INF/views/error.jsp";
    private static final String LIST_URL = "/teacher/score";

    private static final int PAGE_SIZE = ScoreService.DEFAULT_PAGE_SIZE;

    private final ScoreService scoreService = new ScoreService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User teacher = currentTeacher(req);
        String action = TextUtil.trim(req.getParameter("action"));
        if ("export".equals(action)) {
            handleExport(req, resp, teacher);
            return;
        }
        if ("edit".equals(action)) {
            if (handleEdit(req, resp, teacher)) {
                return;
            }
        }
        showList(req, resp, teacher);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User teacher = currentTeacher(req);
        String action = TextUtil.trim(req.getParameter("action"));
        if ("save".equals(action)) {
            handleSave(req, resp, teacher);
        } else if ("void".equals(action)) {
            handleStatusChange(req, resp, teacher, true);
        } else if ("restore".equals(action)) {
            handleStatusChange(req, resp, teacher, false);
        } else {
            redirectToList(req, resp);
        }
    }

    // ==================================================================
    // GET：列表、编辑回填、导出
    // ==================================================================

    private boolean handleEdit(HttpServletRequest req, HttpServletResponse resp, User teacher)
            throws ServletException, IOException {
        try {
            long scoreId = ScoreService.parseId(req.getParameter("id"), "成绩");
            Score score = scoreService.getOwnedScore(scoreId, teacher.getId());
            req.setAttribute("formId", String.valueOf(score.getId()));
            req.setAttribute("formStudentId", String.valueOf(score.getStudentId()));
            req.setAttribute("formSubjectId", String.valueOf(score.getSubjectId()));
            req.setAttribute("formScore", score.getScoreText());
            req.setAttribute("formExamDate", score.getExamDateText());
            req.setAttribute("formReason", "");
            req.setAttribute("editingFlag", Boolean.TRUE);
            req.setAttribute("formStudentName", score.getStudentName() + "（" + score.getStudentNo() + "）");
            req.setAttribute("formSubjectName", score.getSubjectName() + "（" + score.getSubjectCode() + "）");
        } catch (ForbiddenException e) {
            forbidden(req, resp, e.getMessage());
            return true;
        } catch (BusinessException e) {
            req.setAttribute("errorMessage", e.getMessage());
        } catch (SQLException e) {
            log("编辑回填查询成绩失败", e);
            req.setAttribute("errorMessage", "查询成绩失败：数据库访问异常，请稍后重试。");
        }
        return false;
    }

    private void handleExport(HttpServletRequest req, HttpServletResponse resp, User teacher)
            throws ServletException, IOException {
        try {
            Filter filter = readFilter(req);
            List<Score> rows = scoreService.listScores(teacher.getId(), filter.subjectId, filter.keyword, filter.status);
            String csv = scoreService.exportCsv(rows);
            String encodedName = URLEncoder.encode("成绩导出.csv", "UTF-8").replace("+", "%20");
            resp.setContentType("text/csv;charset=UTF-8");
            resp.setHeader("Content-Disposition", "attachment; filename=\"scores.csv\"; filename*=UTF-8''" + encodedName);
            resp.getWriter().write(csv);
            resp.getWriter().flush();
        } catch (ForbiddenException e) {
            forbidden(req, resp, e.getMessage());
        } catch (BusinessException e) {
            req.setAttribute("errorMessage", e.getMessage());
            showList(req, resp, teacher);
        } catch (SQLException e) {
            log("导出教师端成绩失败", e);
            req.setAttribute("errorMessage", "导出失败：数据库访问异常，请稍后重试。");
            showList(req, resp, teacher);
        }
    }

    private void showList(HttpServletRequest req, HttpServletResponse resp, User teacher)
            throws ServletException, IOException {
        pullFlash(req);
        try {
            Filter filter = readFilter(req);
            int pageNo = parsePageNo(req.getParameter("page"));

            // 列表：受科目、关键字、状态三个筛选条件影响，分页展示
            List<Score> matched = scoreService.listScores(teacher.getId(), filter.subjectId, filter.keyword, filter.status);
            ScoreService.PageSlice<Score> page = scoreService.paginate(matched, pageNo, PAGE_SIZE);

            // 统计与排名：只统计有效成绩，只受科目筛选影响（不受关键字、状态筛选和分页影响）
            List<Score> statBase = scoreService.listScores(teacher.getId(), filter.subjectId, null, Score.STATUS_NORMAL);
            List<SubjectStat> stats = scoreService.buildSubjectStats(statBase);
            List<StudentRank> ranking = scoreService.buildRanking(statBase);
            int passTotal = scoreService.countPass(statBase);

            req.setAttribute("scores", page.getItems());
            req.setAttribute("page", page);
            req.setAttribute("stats", stats);
            req.setAttribute("ranking", ranking);
            req.setAttribute("statTotal", statBase.size());
            req.setAttribute("statPass", passTotal);
            req.setAttribute("statFail", statBase.size() - passTotal);
            req.setAttribute("statSubjectCount", stats.size());

            req.setAttribute("subjects", scoreService.listSubjects(teacher.getId()));
            req.setAttribute("students", scoreService.listStudents());
            req.setAttribute("filterSubjectId", filter.subjectId == null ? "" : String.valueOf(filter.subjectId));
            req.setAttribute("filterKeyword", filter.keyword);
            req.setAttribute("filterStatus", filter.status);
            req.getRequestDispatcher(VIEW).forward(req, resp);
        } catch (ForbiddenException e) {
            forbidden(req, resp, e.getMessage());
        } catch (BusinessException e) {
            req.setAttribute("errorMessage", e.getMessage());
            req.getRequestDispatcher(VIEW).forward(req, resp);
        } catch (SQLException e) {
            log("教师端查询成绩列表失败，teacherId=" + teacher.getId(), e);
            forwardError(req, resp, "500", "查询成绩失败：数据库访问异常。", "请稍后重试；如果持续失败，请检查 MySQL 服务是否正常。");
        }
    }

    // ==================================================================
    // POST：保存（新增 / 修改）、作废 / 恢复
    // ==================================================================

    private void handleSave(HttpServletRequest req, HttpServletResponse resp, User teacher)
            throws ServletException, IOException {
        String idText = TextUtil.trim(req.getParameter("id"));
        try {
            if (idText.isEmpty()) {
                scoreService.createScore(teacher, req.getParameter("studentId"), req.getParameter("subjectId"),
                        req.getParameter("score"), req.getParameter("examDate"));
                setFlash(req, "新增成功：成绩已保存，并写入一条“新增”审计记录。");
            } else {
                scoreService.updateScore(teacher, idText, req.getParameter("score"),
                        req.getParameter("examDate"), req.getParameter("reason"));
                setFlash(req, "修改成功：成绩已更新，并写入一条“修改”审计记录。");
            }
            redirectToList(req, resp);
        } catch (ForbiddenException e) {
            forbidden(req, resp, e.getMessage());
        } catch (BusinessException e) {
            keepForm(req);
            req.setAttribute("errorMessage", e.getMessage());
            showList(req, resp, teacher);
        } catch (SQLException e) {
            log("保存成绩失败，teacherId=" + teacher.getId(), e);
            keepForm(req);
            req.setAttribute("errorMessage", "保存失败：数据库访问异常，请稍后重试。");
            showList(req, resp, teacher);
        }
    }

    private void handleStatusChange(HttpServletRequest req, HttpServletResponse resp, User teacher, boolean toVoid)
            throws ServletException, IOException {
        try {
            if (toVoid) {
                scoreService.voidScore(teacher, req.getParameter("id"), req.getParameter("reason"));
                setFlash(req, "操作成功：成绩已作废，不再计入统计与排名。");
            } else {
                scoreService.restoreScore(teacher, req.getParameter("id"), req.getParameter("reason"));
                setFlash(req, "操作成功：成绩已恢复为有效，重新计入统计与排名。");
            }
            redirectToList(req, resp);
        } catch (ForbiddenException e) {
            forbidden(req, resp, e.getMessage());
        } catch (BusinessException e) {
            req.setAttribute("errorMessage", e.getMessage());
            showList(req, resp, teacher);
        } catch (SQLException e) {
            log("成绩状态流转失败，teacherId=" + teacher.getId(), e);
            req.setAttribute("errorMessage", "操作失败：数据库访问异常，请稍后重试。");
            showList(req, resp, teacher);
        }
    }

    // ==================================================================
    // 辅助方法
    // ==================================================================

    private User currentTeacher(HttpServletRequest req) {
        return (User) req.getSession().getAttribute(AuthFilter.LOGIN_USER);
    }

    private Filter readFilter(HttpServletRequest req) {
        Filter filter = new Filter();
        String subjectText = TextUtil.trim(req.getParameter("subjectId"));
        if (!subjectText.isEmpty()) {
            try {
                long id = Long.parseLong(subjectText);
                if (id > 0) {
                    filter.subjectId = Long.valueOf(id);
                }
            } catch (NumberFormatException ignore) {
                // 非法筛选参数按“不限科目”处理，避免把技术异常暴露给用户
            }
        }
        filter.keyword = TextUtil.trim(req.getParameter("keyword"));
        String status = TextUtil.trim(req.getParameter("status"));
        if (Score.STATUS_NORMAL.equals(status) || Score.STATUS_VOID.equals(status)) {
            filter.status = status;
        }
        return filter;
    }

    private int parsePageNo(String text) {
        try {
            return Math.max(1, Integer.parseInt(TextUtil.trim(text)));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /**
     * 校验失败时把表单原值放回 request，页面据此回显，避免教师重新填写。
     */
    private void keepForm(HttpServletRequest req) {
        req.setAttribute("formId", TextUtil.trim(req.getParameter("id")));
        req.setAttribute("formStudentId", TextUtil.trim(req.getParameter("studentId")));
        req.setAttribute("formSubjectId", TextUtil.trim(req.getParameter("subjectId")));
        req.setAttribute("formScore", TextUtil.trim(req.getParameter("score")));
        req.setAttribute("formExamDate", TextUtil.trim(req.getParameter("examDate")));
        req.setAttribute("formReason", TextUtil.trim(req.getParameter("reason")));
        if (!TextUtil.trim(req.getParameter("id")).isEmpty()) {
            req.setAttribute("editingFlag", Boolean.TRUE);
        }
    }

    private void setFlash(HttpServletRequest req, String message) {
        req.getSession().setAttribute("flashMessage", message);
    }

    private void pullFlash(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return;
        }
        Object message = session.getAttribute("flashMessage");
        if (message != null) {
            req.setAttribute("flashMessage", message);
            session.removeAttribute("flashMessage");
        }
    }

    private void redirectToList(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendRedirect(req.getContextPath() + LIST_URL);
    }

    private void forbidden(HttpServletRequest req, HttpServletResponse resp, String message)
            throws ServletException, IOException {
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        req.setAttribute("errorCode", "403");
        req.setAttribute("errorMessage", message);
        req.setAttribute("errorHint", "教师只能查看和操作本人任教科目的成绩。如需调整任教科目，请联系管理员。");
        req.getRequestDispatcher(ERROR_VIEW).forward(req, resp);
    }

    private void forwardError(HttpServletRequest req, HttpServletResponse resp, String code,
                              String message, String hint) throws ServletException, IOException {
        resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        req.setAttribute("errorCode", code);
        req.setAttribute("errorMessage", message);
        req.setAttribute("errorHint", hint);
        req.getRequestDispatcher(ERROR_VIEW).forward(req, resp);
    }

    /** 列表筛选条件 */
    private static class Filter {
        Long subjectId;
        String keyword = "";
        String status = "";
    }
}