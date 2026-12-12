package com.bookstore.controller;

import com.bookstore.person3.dto.CategorySales;
import com.bookstore.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * JSON for the report chart.
 * Example: GET /api/v1/reports/categories?from=2026-11-01&to=2026-11-30&categoryId=2
 */
@RestController
@RequestMapping("/api/v1/reports")
public class ReportApiController {

    private final ReportService reportService;

    public ReportApiController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/categories")
    public List<CategorySales> categorySales(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                             @RequestParam(required = false) Long categoryId) {
        return reportService.getCategorySales(
                reportService.fromOrDefault(from), reportService.toOrDefault(to), categoryId);
    }
}
