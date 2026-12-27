package com.dinomarket.web.api;

import com.dinomarket.exception.*;
import com.dinomarket.web.api.dto.ApiDtos.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * Претвора исклучоци во JSON одговори со соодветен HTTP статус. Важи само за REST API-то.
 *
 * <table>
 *   <tr><th>Исклучок</th><th>Статус</th></tr>
 *   <tr><td>NotFoundException</td><td>404 Not Found</td></tr>
 *   <tr><td>InsufficientStockException</td><td>409 Conflict</td></tr>
 *   <tr><td>InvalidQuantityException, InvalidCouponException, EmptyCartException, невалиден JSON</td><td>400 Bad Request</td></tr>
 *   <tr><td>SupplierUnavailableException</td><td>502 Bad Gateway</td></tr>
 * </table>
 */
@RestControllerAdvice(basePackageClasses = ApiExceptionHandler.class)
public class ApiExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotFoundException e, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ApiError> conflict(InsufficientStockException e, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    @ExceptionHandler(SupplierUnavailableException.class)
    public ResponseEntity<ApiError> badGateway(SupplierUnavailableException e, HttpServletRequest request) {
        return error(HttpStatus.BAD_GATEWAY, e.getMessage(), request);
    }

    @ExceptionHandler(DinoMarketException.class)
    public ResponseEntity<ApiError> badRequest(DinoMarketException e, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException e, HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> unreadable(Exception e, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "Невалидно барање (проверете го JSON телото и параметрите).", request);
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, HttpServletRequest request) {
        ApiError body = new ApiError(status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), LocalDateTime.now());
        return ResponseEntity.status(status).body(body);
    }
}
