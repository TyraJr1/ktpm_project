package com.ktpm.salesmanagement.controller;

import com.ktpm.salesmanagement.dto.response.AdminDashboardResponse;
import com.ktpm.salesmanagement.service.AdminDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {

    private final AdminDashboardService service;

    public AdminDashboardController(AdminDashboardService service) {
        this.service = service;
    }

    @GetMapping
    public AdminDashboardResponse getDashboard() {
        return service.getDashboard();
    }
}
