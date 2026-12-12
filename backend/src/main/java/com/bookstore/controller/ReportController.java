package com.bookstore.controller;

import com.bookstore.person3.dto.CategorySales;
import com.bookstore.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

/** Sales-by-category report page and Excel export. Chart data comes from ReportApiController. */
@Controller
@RequestMapping("/admin/reports")
public class ReportController {

    private static final String EXCEL_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public String reportPage(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                             @RequestParam(required = false) Long categoryId,
                             Model model) {
        // Default: last 30 days
        LocalDate fromDate = reportService.fromOrDefault(from);
        LocalDate toDate = reportService.toOrDefault(to);

        List<CategorySales> rows = reportService.getCategorySales(fromDate, toDate, categoryId);

        model.addAttribute("rows", rows);
        model.addAttribute("bestSelling", reportService.getBestSelling(rows));
        model.addAttribute("slowSelling", reportService.getSlowSelling(rows));
        model.addAttribute("totalUnits", reportService.getTotalUnits(rows));
        model.addAttribute("totalRevenue", reportService.getTotalRevenue(rows));
        model.addAttribute("categories", reportService.getCategories());
        model.addAttribute("lowStockBooks", reportService.getLowStockBooks());
        model.addAttribute("from", fromDate);
        model.addAttribute("to", toDate);
        model.addAttribute("categoryId", categoryId);
        return "admin/reports";
    }

    /** Excel export with the same filters. */
    @GetMapping("/export.xlsx")
    public ResponseEntity<byte[]> exportExcel(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                              @RequestParam(required = false) Long categoryId) {
        LocalDate fromDate = reportService.fromOrDefault(from);
        LocalDate toDate = reportService.toOrDefault(to);

        List<CategorySales> rows = reportService.getCategorySales(fromDate, toDate, categoryId);
        byte[] file = reportService.exportExcel(rows, fromDate, toDate);

        String fileName = "bao-cao-the-loai_" + fromDate + "_" + toDate + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType(EXCEL_TYPE))
                .body(file);
    }
}
