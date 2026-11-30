package com.ishika.pocketpay.topup;

import com.ishika.pocketpay.topup.TopupDtos.WebhookAck;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Payment gateway yaha call karta hai. Body ko String me liya hai (object me nahi),
 * kyunki signature EXACT raw bytes pe bana hota hai. JSON parse karke wapas banaya to
 * spaces/order badal sakte hai aur signature match nahi hoga.
 */
@RestController
@RequestMapping("/api/webhooks")
public class WebhookController {

    public static final String SIGNATURE_HEADER = "X-PocketPay-Signature";

    private final TopupService topupService;

    public WebhookController(TopupService topupService) {
        this.topupService = topupService;
    }

    @PostMapping("/payment")
    public WebhookAck payment(@RequestBody String rawBody,
                              @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature) {
        return topupService.handleWebhook(rawBody, signature);
    }
}
