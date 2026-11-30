package com.ishika.pocketpay.ledger;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demo ke liye kisi bhi logged-in user ke liye khula hai.
 * Real system me ye sirf internal/admin ke liye hoga, ya cron job ki tarah chalega.
 */
@RestController
@RequestMapping("/api/admin/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping
    public ReconciliationService.Report run() {
        return reconciliationService.run();
    }
}
