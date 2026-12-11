package com.bookstore.job;

import com.bookstore.entity.BookInventory;
import com.bookstore.service.ReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/** Daily job: logs a WARN for books at or below their reorder level. */
@Component
public class LowStockJob {

    private static final Logger log = LoggerFactory.getLogger(LowStockJob.class);

    private final ReportService reportService;

    public LowStockJob(ReportService reportService) {
        this.reportService = reportService;
    }

    @Scheduled(cron = "${app.low-stock.cron}")
    public void checkLowStock() {
        List<BookInventory> lowStockBooks = reportService.getLowStockBooks();

        if (lowStockBooks.isEmpty()) {
            log.info("Kiểm tra tồn kho: không có sách nào sắp hết");
            return;
        }

        log.warn("Có {} đầu sách chạm mức đặt hàng lại", lowStockBooks.size());
        for (BookInventory item : lowStockBooks) {
            log.warn("Sắp hết hàng: '{}' (id={}) còn {} cuốn, mức đặt lại {}", item.getBook().getTitle(),
                    item.getBookId(), item.getQuantityOnHand(), item.getReorderLevel());
        }
    }
}
