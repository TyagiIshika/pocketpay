package com.ishika.pocketpay.topup;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ishika.pocketpay.auth.AuthUser;
import com.ishika.pocketpay.topup.TopupDtos.GatewayEvent;
import com.ishika.pocketpay.topup.TopupDtos.WebhookAck;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Asli gateway (Razorpay/Cashfree) ki jagah ek nakli gateway, local testing ke liye.
 * "Pay" dabane pe ye wahi karta hai jo asli gateway karta: signed event banake webhook handler ko deta hai.
 * Webhook wala code path bilkul same chalta hai (signature verify bhi).
 */
@RestController
@RequestMapping("/api/mock-gateway")
public class MockGatewayController {

    private final TopupService topupService;
    private final WebhookSigner signer;
    private final ObjectMapper objectMapper;

    public MockGatewayController(TopupService topupService, WebhookSigner signer, ObjectMapper objectMapper) {
        this.topupService = topupService;
        this.signer = signer;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/orders/{orderId}/pay")
    public WebhookAck pay(@AuthenticationPrincipal AuthUser user, @PathVariable String orderId,
                          @RequestParam(defaultValue = "SUCCESS") String outcome) throws JsonProcessingException {
        TopupOrder order = topupService.findOwnedOrder(user.id(), orderId);
        String status = "FAILED".equalsIgnoreCase(outcome) ? "FAILED" : "SUCCESS";
        GatewayEvent event = new GatewayEvent(order.getId(), status,
                "mockpay_" + UUID.randomUUID().toString().substring(0, 12), order.getAmountPaise());
        String body = objectMapper.writeValueAsString(event);
        return topupService.handleWebhook(body, signer.sign(body));
    }
}
