package com.ishika.pocketpay.controls;

import com.ishika.pocketpay.auth.AuthUser;
import com.ishika.pocketpay.controls.ParentDtos.TeenSummary;
import com.ishika.pocketpay.controls.ParentDtos.UpdateControlsRequest;
import com.ishika.pocketpay.wallet.WalletDtos.StatementPage;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** /api/parent/** sirf PARENT role ke liye khula hai (SecurityConfig me set kiya hai). */
@RestController
@RequestMapping("/api/parent/teens")
public class ParentController {

    private final ParentService parentService;

    public ParentController(ParentService parentService) {
        this.parentService = parentService;
    }

    @GetMapping
    public List<TeenSummary> teens(@AuthenticationPrincipal AuthUser parent) {
        return parentService.listTeens(parent.id());
    }

    @PutMapping("/{teenId}/controls")
    public TeenSummary updateControls(@AuthenticationPrincipal AuthUser parent, @PathVariable Long teenId,
                                      @Valid @RequestBody UpdateControlsRequest request) {
        return parentService.updateControls(parent.id(), teenId, request);
    }

    @GetMapping("/{teenId}/statement")
    public StatementPage statement(@AuthenticationPrincipal AuthUser parent, @PathVariable Long teenId,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return parentService.teenStatement(parent.id(), teenId, page, size);
    }
}
