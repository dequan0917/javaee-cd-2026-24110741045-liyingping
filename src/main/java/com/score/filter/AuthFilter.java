package com.score.filter;

import com.score.entity.User;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 登录与角色权限过滤器：所有请求先过白名单，再判登录，最后判角色。
 * <ul>
 *   <li>未登录访问受保护地址：302 跳转登录页并带 expired=1；</li>
 *   <li>角色不匹配（学生访问 /teacher*、教师访问 /student*）：403 并转发统一错误页；</li>
 *   <li>受保护视图 JSP 全部放在 /WEB-INF/views 下，浏览器无法绕过过滤器直接访问。</li>
 * </ul>
 */
public class AuthFilter implements Filter {

    /** Session 中保存当前登录用户的属性名，全工程统一使用该常量 */
    public static final String LOGIN_USER = "loginUser";

    @Override
    public void init(FilterConfig filterConfig) {
        // 无需初始化参数
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String path = req.getServletPath();

        // 1. 白名单：登录、探针、静态资源
        if (isPublicPath(path)) {
            chain.doFilter(request, response);
            return;
        }

        // 2. 登录校验
        HttpSession session = req.getSession(false);
        User loginUser = (User) (session == null ? null : session.getAttribute(LOGIN_USER));
        if (loginUser == null) {
            resp.sendRedirect(req.getContextPath() + "/login?expired=1");
            return;
        }

        // 3. 角色校验（同时作为服务端数据范围校验的第一道防线）
        if (path.startsWith("/teacher") && !loginUser.isTeacher()) {
            forbidden(req, resp, "当前账号是学生，无权访问教师端功能。");
            return;
        }
        if (path.startsWith("/student") && !loginUser.isStudent()) {
            forbidden(req, resp, "当前账号是教师，无权访问学生端页面。");
            return;
        }
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // 无资源需要释放
    }

    private boolean isPublicPath(String path) {
        if (path == null) {
            return false;
        }
        if ("/login".equals(path)) {
            return true;
        }
        if ("/hello".equals(path) || "/health".equals(path)) {
            return true;
        }
        return path.startsWith("/css/")
                || path.startsWith("/js/")
                || path.startsWith("/images/")
                || "/favicon.ico".equals(path);
    }

    private void forbidden(HttpServletRequest req, HttpServletResponse resp, String message)
            throws ServletException, IOException {
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        req.setAttribute("errorCode", "403");
        req.setAttribute("errorMessage", message);
        req.setAttribute("errorHint", "如果你认为这是误判，请退出后使用正确角色的账号重新登录。");
        req.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(req, resp);
    }
}