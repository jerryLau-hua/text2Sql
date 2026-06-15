package com.text2sql.agent.exception;

import com.text2sql.agent.dto.QueryResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.sql.SQLException;

/**
 * 全局异常处理器
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    /**
     * 处理参数验证异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<QueryResponse> handleValidationException(MethodArgumentNotValidException e) {
        log.warn("参数验证失败: {}", e.getMessage());
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("参数验证失败");
        
        return ResponseEntity.badRequest().body(response);
    }
    
    /**
     * 处理缺少请求参数异常
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<QueryResponse> handleMissingParameterException(MissingServletRequestParameterException e) {
        log.warn("缺少请求参数: {}", e.getMessage());
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("缺少必要参数: " + e.getParameterName());
        
        return ResponseEntity.badRequest().body(response);
    }
    
    /**
     * 处理非法参数异常
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<QueryResponse> handleIllegalArgumentException(IllegalArgumentException e) {
        log.warn("非法参数: {}", e.getMessage());
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("参数错误: " + e.getMessage());
        
        return ResponseEntity.badRequest().body(response);
    }
    
    /**
     * 处理方法不支持异常
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<QueryResponse> handleMethodNotSupportedException(HttpRequestMethodNotSupportedException e) {
        log.warn("不支持的请求方法: {}", e.getMessage());
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("不支持的请求方法");
        
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(response);
    }
    
    /**
     * 处理404异常
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<QueryResponse> handleNoHandlerFoundException(NoHandlerFoundException e) {
        log.warn("资源不存在: {}", e.getRequestURL());
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("请求的资源不存在");
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }
    
    /**
     * 处理数据库异常（不暴露内部信息）
     */
    @ExceptionHandler(SQLException.class)
    public ResponseEntity<QueryResponse> handleSQLException(SQLException e) {
        log.error("数据库异常: errorCode={}, sqlState={}", e.getErrorCode(), e.getSQLState(), e);
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("数据库操作失败，请稍后重试");
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
    
    /**
     * 处理运行时异常（不暴露内部信息）
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<QueryResponse> handleRuntimeException(RuntimeException e) {
        log.error("运行时异常: {}", e.getMessage(), e);
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("系统异常，请稍后重试");
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
    
    /**
     * 处理所有其他异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<QueryResponse> handleException(Exception e) {
        log.error("未知异常: {}", e.getMessage(), e);
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(false);
        response.setErrorMessage("系统异常，请稍后重试");
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
