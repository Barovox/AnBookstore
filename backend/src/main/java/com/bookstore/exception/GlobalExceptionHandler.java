package com.bookstore.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

/**
 * Error handling for HTML pages. Controllers don't catch; services throw.
 * Unexpected errors fall back to templates/error/500.html.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    public ModelAndView handleNotFound(NotFoundException ex) {
        log.warn("Không tìm thấy dữ liệu: {}", ex.getMessage());
        ModelAndView view = new ModelAndView("error/404");
        view.addObject("message", ex.getMessage());
        view.setStatus(HttpStatus.NOT_FOUND);
        return view;
    }

    /** Redirect back with a flash "errorMessage". */
    @ExceptionHandler(BusinessException.class)
    public String handleBusiness(BusinessException ex, HttpServletRequest request,
                                 RedirectAttributes redirectAttributes) {
        log.warn("Lỗi nghiệp vụ [{}]: {}", ex.getCode(), ex.getMessage());
        redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        return "redirect:" + previousPage(request);
    }

    /** Previous page from the Referer header; same-site only to avoid open redirects. */
    private String previousPage(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null) {
            return "/";
        }
        try {
            URI uri = URI.create(referer);
            if (!request.getServerName().equals(uri.getHost()) || uri.getRawPath() == null) {
                return "/";
            }
            return uri.getRawQuery() == null ? uri.getRawPath() : uri.getRawPath() + "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return "/";
        }
    }
}
