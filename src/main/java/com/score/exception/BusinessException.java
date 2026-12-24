package com.score.exception;

/**
 * 业务异常：携带面向用户的中文提示，由 Servlet 捕获后回显到页面，不打印堆栈到前端。
 */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BusinessException(String message) {
        super(message);
    }
}