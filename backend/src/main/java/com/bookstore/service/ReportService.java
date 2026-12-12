package com.bookstore.service;

import com.bookstore.person3.dto.CategorySales;
import com.bookstore.entity.BookInventory;
import com.bookstore.entity.Category;
import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.person3.repository.OrderDetailRepository;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * Sales by category, top/bottom sellers, low stock and Excel export.
 * Sales data comes from OrderDetailRepository.sumByCategory (read-only).
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final int DEFAULT_DAYS = 30; // last 30 days by default
    private static final int TOP_N = 5;          // rows in the top/bottom tables

    private final OrderDetailRepository orderDetailRepository;
    private final ManagerReferenceService referenceService;
    private final BookService bookService;

    public ReportService(OrderDetailRepository orderDetailRepository,
                         ManagerReferenceService referenceService,
                         BookService bookService) {
        this.orderDetailRepository = orderDetailRepository;
        this.referenceService = referenceService;
        this.bookService = bookService;
    }

    public LocalDate fromOrDefault(LocalDate from) {
        return from != null ? from : LocalDate.now().minusDays(DEFAULT_DAYS);
    }

    public LocalDate toOrDefault(LocalDate to) {
        return to != null ? to : LocalDate.now();
    }

    /** Sales per category in [from, to] (inclusive); optional categoryId filter. */
    public List<CategorySales> getCategorySales(LocalDate from, LocalDate to, Long categoryId) {
        // from must not be after to
        if (from.isAfter(to)) {
            throw new BusinessException("INVALID_DATE_RANGE", "Start date must be on or before the end date");
        }

        // [from 00:00, (to + 1 day) 00:00)
        List<CategorySales> rows = orderDetailRepository.sumByCategory(startOfDay(from), startOfDay(to.plusDays(1)));

        if (categoryId == null) {
            return rows;
        }
        String categoryName = findCategoryName(categoryId);
        return rows.stream()
                .filter(row -> row.categoryName().equals(categoryName))
                .toList();
    }

    public List<CategorySales> getBestSelling(List<CategorySales> rows) {
        return rows.stream()
                .sorted(Comparator.comparing(CategorySales::units).reversed())
                .limit(TOP_N)
                .toList();
    }

    public List<CategorySales> getSlowSelling(List<CategorySales> rows) {
        return rows.stream()
                .sorted(Comparator.comparing(CategorySales::units))
                .limit(TOP_N)
                .toList();
    }

    public long getTotalUnits(List<CategorySales> rows) {
        return rows.stream().mapToLong(CategorySales::units).sum();
    }

    public BigDecimal getTotalRevenue(List<CategorySales> rows) {
        return rows.stream().map(CategorySales::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<Category> getCategories() {
        return referenceService.categories();
    }

    /** Books with quantity_on_hand <= reorder_level. */
    public List<BookInventory> getLowStockBooks() {
        return bookService.findLowStock();
    }

    /** Builds the Excel report; the total row uses a SUM formula. */
    public byte[] exportExcel(List<CategorySales> rows, LocalDate from, LocalDate to) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Sales by category");

            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            CellStyle boldStyle = workbook.createCellStyle();
            boldStyle.setFont(boldFont);
            CellStyle numberStyle = workbook.createCellStyle();
            numberStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0"));

            Row titleRow = sheet.createRow(0);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("SALES BY CATEGORY (" + from + " to " + to + ")");
            titleCell.setCellStyle(boldStyle);

            String[] headers = {"No.", "Category", "Units sold", "Revenue (VND)"};
            Row headerRow = sheet.createRow(2);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(boldStyle);
            }

            int rowIndex = 3;
            for (CategorySales item : rows) {
                Row row = sheet.createRow(rowIndex);
                row.createCell(0).setCellValue(rowIndex - 2);
                row.createCell(1).setCellValue(item.categoryName());
                Cell unitsCell = row.createCell(2);
                unitsCell.setCellValue(item.units());
                unitsCell.setCellStyle(numberStyle);
                Cell revenueCell = row.createCell(3);
                revenueCell.setCellValue(item.revenue().doubleValue());
                revenueCell.setCellStyle(numberStyle);
                rowIndex++;
            }

            // Total row as an Excel formula
            if (!rows.isEmpty()) {
                int firstDataRow = 4;          // Excel rows are 1-based
                int lastDataRow = rowIndex;
                Row totalRow = sheet.createRow(rowIndex);
                Cell labelCell = totalRow.createCell(1);
                labelCell.setCellValue("Total");
                labelCell.setCellStyle(boldStyle);
                Cell totalUnits = totalRow.createCell(2);
                totalUnits.setCellFormula("SUM(C" + firstDataRow + ":C" + lastDataRow + ")");
                totalUnits.setCellStyle(numberStyle);
                Cell totalRevenue = totalRow.createCell(3);
                totalRevenue.setCellFormula("SUM(D" + firstDataRow + ":D" + lastDataRow + ")");
                totalRevenue.setCellStyle(numberStyle);
            }

            // Fixed column widths (units of 1/256 char)
            sheet.setColumnWidth(0, 6 * 256);
            sheet.setColumnWidth(1, 30 * 256);
            sheet.setColumnWidth(2, 16 * 256);
            sheet.setColumnWidth(3, 20 * 256);

            workbook.write(output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new BusinessException("EXPORT_FAILED", "Could not create the Excel file, please try again");
        }
    }

    private static OffsetDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private String findCategoryName(Long categoryId) {
        return referenceService.categories().stream()
                .filter(category -> category.getId().equals(categoryId))
                .map(Category::getName)
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Category not found: #" + categoryId));
    }
}
