package com.bookstore.controller;

import com.bookstore.entity.AuditLog;
import com.bookstore.service.AuditService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@Controller
public class AdminAuditController {

    private static final List<Integer> PAGE_SIZES = List.of(10, 20, 50, 100);

    private final AuditService auditService;

    public AdminAuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/admin/audit")
    public String listAuditLogs(@RequestParam(required = false) String action,
                                @RequestParam(required = false) String entity,
                                @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "20") int size,
                                Model model) {
        int pageSize = PAGE_SIZES.contains(size) ? size : 20;
        PageRequest pageable = PageRequest.of(Math.max(page, 0), pageSize,
                Sort.by("createdAt").descending().and(Sort.by("id").descending()));

        Page<AuditLog> logs = auditService.search(action, entity, pageable);

        model.addAttribute("logs", logs);
        model.addAttribute("action", action);
        model.addAttribute("entity", entity);
        model.addAttribute("size", pageSize);
        model.addAttribute("actions", AuditService.ACTIONS);
        model.addAttribute("pageSizes", PAGE_SIZES);
        model.addAttribute("baseUrl", UriComponentsBuilder.fromPath("/admin/audit")
                .queryParam("action", action == null ? "" : action)
                .queryParam("entity", entity == null ? "" : entity)
                .queryParam("size", pageSize)
                .encode()
                .build()
                .toUriString());
        return "admin/audit";
    }
}
