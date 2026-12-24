package com.score.servlet;

import com.score.entity.User;
import com.score.exception.BusinessException;
import com.score.filter.AuthFilter;
import com.score.service.AuthService;
import com.score.util.TextUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

/**
 * 登录 Servlet，映射 /login。
 * <ul>
 *   <li>GET：已登录按角色分流；未登录转发登录页（支持 logout=1 / expired=1 提示）；</li>
 *   <li>POST：非空校验 → AuthService 校验（含失败锁定）→ 销毁旧 Session 防会话固定 → 写入登录用户 → 按角色分流。</li>
 * </ul>
 */
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String LOGIN_VIEW = "/WEB-INF/views/login.jsp";

    /** 会话 30 分钟无操作失效（与 web.xml 的 session-timeout 保持一致） */
    private static final int SESSION_TIMEOUT_SECONDS = 30 * 60;

    private final AuthService authService = new AuthService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User loginUser = (User) (session == null ? null : session.getAttribute(AuthFilter.LOGIN_USER));
        if (loginUser != null) {
            resp.sendRedirect(req.getContextPath() + homeOf(loginUser));
            return;
        }
        if ("1".equals(req.getParameter("logout"))) {
            req.setAttribute("infoMessage", "您已安全退出系统。");
        } else if ("1".equals(req.getParameter("expired"))) {
            req.setAttribute("infoMessage", "登录状态已过期或尚未登录，请先登录。");
        }
        req.getRequestDispatcher(LOGIN_VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String username = TextUtil.trim(req.getParameter("username"));
        String password = TextUtil.trim(req.getParameter("password"));

        String inputError = authService.checkLoginInput(username, password);
        if (inputError != null) {
            fail(req, resp, username, inputError);
            return;
        }

        try {
            User user = authService.login(username, password);

            // 防会话固定攻击：登录成功先销毁旧会话，再建立新会话
            HttpSession oldSession = req.getSession(false);
            if (oldSession != null) {
                oldSession.invalidate();
            }
            HttpSession session = req.getSession(true);
            session.setMaxInactiveInterval(SESSION_TIMEOUT_SECONDS);
            session.setAttribute(AuthFilter.LOGIN_USER, user);

            resp.sendRedirect(req.getContextPath() + homeOf(user));
        } catch (BusinessException e) {
            fail(req, resp, username, e.getMessage());
        } catch (SQLException e) {
            log("登录时数据库访问失败，username=" + username, e);
            fail(req, resp, username, "数据库访问失败，请确认 MySQL 已启动并已导入数据库脚本，稍后重试。");
        }
    }

    private String homeOf(User user) {
        return user.isTeacher() ? "/teacher/score" : "/student/score";
    }

    private void fail(HttpServletRequest req, HttpServletResponse resp, String username, String message)
            throws ServletException, IOException {
        req.setAttribute("errorMessage", message);
        req.setAttribute("username", username);
        req.getRequestDispatcher(LOGIN_VIEW).forward(req, resp);
    }
}