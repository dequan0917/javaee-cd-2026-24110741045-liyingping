package com.score.exception;

/**
 * 越权异常：已登录用户访问或操作了不属于自己数据范围的资源，由 Servlet 转为 HTTP 403。
 */
public class ForbiddenException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ForbiddenException(String message) {
        super(message);
    }
}