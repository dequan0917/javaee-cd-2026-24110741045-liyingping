package com.score.filter;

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
import java.security.SecureRandom;

/**
 * CSRF 防护过滤器：为每个会话生成一次性令牌，所有 POST 请求必须携带与该会话一致的 {@code _csrf} 参数。
 * <p>
 * 为什么需要：仅靠 Session 判断“已登录”，攻击者可以诱导已登录教师在自己伪造的页面里提交
 * 新增 / 作废成绩的表单。令牌对第三方站点不可见，校验不通过直接返回 403。
 * </p>
 */
public class CsrfFilter implements Filter {

    /** Session 与请求参数中使用的令牌键名（JSP 通过 ${sessionScope.csrfToken} 取值） */
    public static final String CSRF_PARAM = "_csrf";
    public static final String CSRF_ATTR = "csrfToken";

    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public void init(FilterConfig filterConfig) {
        // 无需初始化参数
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        HttpSession session = req.getSession(true);
        String token = (String) session.getAttribute(CSRF_ATTR);
        if (token == null) {
            token = newToken();
            session.setAttribute(CSRF_ATTR, token);
        }

        if ("POST".equalsIgnoreCase(req.getMethod())) {
            String submitted = req.getParameter(CSRF_PARAM);
            if (submitted == null || !constantEquals(token, submitted)) {
                resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                req.setAttribute("errorCode", "403");
                req.setAttribute("errorMessage", "表单校验失败：页面可能已过期或请求来源不可信。");
                req.setAttribute("errorHint", "请返回上一页刷新后重新提交，不要重复点击提交按钮。");
                req.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(req, resp);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // 无资源需要释放
    }

    private String newToken() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }

    private boolean constantEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}