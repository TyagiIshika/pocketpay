package com.ishika.pocketpay.topup;

import com.ishika.pocketpay.auth.AuthUser;
import com.ishika.pocketpay.topup.TopupDtos.CreateTopupRequest;
import com.ishika.pocketpay.topup.TopupDtos.TopupOrderResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/topups")
public class TopupController {

    private final TopupService topupService;

    public TopupController(TopupService topupService) {
        this.topupService = topupService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TopupOrderResponse create(@AuthenticationPrincipal AuthUser user,
                                     @Valid @RequestBody CreateTopupRequest request) {
        return topupService.createOrder(user.id(), request);
    }

    @GetMapping("/{orderId}")
    public TopupOrderResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable String orderId) {
        return topupService.getOrder(user.id(), orderId);
    }
}
