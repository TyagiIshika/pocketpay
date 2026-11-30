package com.ishika.pocketpay.transaction;

import com.ishika.pocketpay.auth.AuthUser;
import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.ratelimit.RateLimiter;
import com.ishika.pocketpay.transaction.TransferDtos.TransferRequest;
import com.ishika.pocketpay.transaction.TransferDtos.TransferResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;
    private final RateLimiter rateLimiter;

    public TransferController(TransferService transferService, RateLimiter rateLimiter) {
        this.transferService = transferService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(@AuthenticationPrincipal AuthUser user,
                                                     @RequestHeader("Idempotency-Key") String idempotencyKey,
                                                     @Valid @RequestBody TransferRequest request) {
        if (!rateLimiter.tryAcquire("transfer:" + user.id())) {
            throw new BusinessException(ErrorCode.RATE_LIMITED, "Too many transfers. Please wait a minute.");
        }
        TransferResponse response = transferService.transfer(user, idempotencyKey, request);
        // Naya transfer = 201 Created, retry ka replay = 200 OK
        return ResponseEntity.status(response.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(response);
    }
}
