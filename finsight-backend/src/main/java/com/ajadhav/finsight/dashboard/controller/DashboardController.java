package com.ajadhav.finsight.dashboard.controller;

import com.ajadhav.finsight.dashboard.dto.DashboardPeriod;
import com.ajadhav.finsight.dashboard.dto.DashboardSummary;
import com.ajadhav.finsight.dashboard.dto.MonthlyTotals;
import com.ajadhav.finsight.dashboard.service.DashboardService;
import jakarta.validation.Valid;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Provides the figures of the dashboard. */
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

	private final DashboardService dashboard;

	public DashboardController(DashboardService dashboard) {
		this.dashboard = dashboard;
	}

	/** Net worth, income, expenses, savings rate and spending by category for a period. */
	@GetMapping("/summary")
	public DashboardSummary summary(@Valid @ParameterObject DashboardPeriod period) {
		return dashboard.summary(period);
	}

	/** Income and expenses of the last 12 months, oldest first. The current month is the last one. */
	@GetMapping("/monthly-totals")
	public List<MonthlyTotals> monthlyTotals() {
		return dashboard.monthlyTotals();
	}

}
