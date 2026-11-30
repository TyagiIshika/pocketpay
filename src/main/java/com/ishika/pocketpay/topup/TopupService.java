package com.ishika.pocketpay.topup;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.ledger.LedgerService;
import com.ishika.pocketpay.topup.TopupDtos.CreateTopupRequest;
import com.ishika.pocketpay.topup.TopupDtos.GatewayEvent;
import com.ishika.pocketpay.topup.TopupDtos.TopupOrderResponse;
import com.ishika.pocketpay.topup.TopupDtos.WebhookAck;
import com.ishika.pocketpay.transaction.PaymentTransaction;
import com.ishika.pocketpay.transaction.PaymentTransactionRepository;
import com.ishika.pocketpay.transaction.TxnType;
import com.ishika.pocketpay.wallet.Wallet;
import com.ishika.pocketpay.wallet.WalletLocker;
import com.ishika.pocketpay.wallet.WalletService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class TopupService {

    private static final Logger log = LoggerFactory.getLogger(TopupService.class);

    private final TopupOrderRepository orderRepository;
    private final WalletService walletService;
    private final WalletLocker walletLocker;
    private final LedgerService ledgerService;
    private final PaymentTransactionRepository transactionRepository;
    private final WebhookSigner signer;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public TopupService(TopupOrderRepository orderRepository, WalletService walletService, WalletLocker walletLocker,
                        LedgerService ledgerService, PaymentTransactionRepository transactionRepository,
                        WebhookSigner signer, ObjectMapper objectMapper, Clock clock) {
        this.orderRepository = orderRepository;
        this.walletService = walletService;
        this.walletLocker = walletLocker;
        this.ledgerService = ledgerService;
        this.transactionRepository = transactionRepository;
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public TopupOrderResponse createOrder(Long userId, CreateTopupRequest req) {
        TopupOrder order = orderRepository.save(new TopupOrder(userId, Money.toPaise(req.amount())));
        return TopupOrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public TopupOrderResponse getOrder(Long userId, String orderId) {
        return TopupOrderResponse.from(findOwnedOrder(userId, orderId));
    }

    public TopupOrder findOwnedOrder(Long userId, String orderId) {
        // Kisi aur ka order ho to bhi "not found" bolo, taaki doosro ke order ids guess na ho sake
        return orderRepository.findById(orderId)
                .filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND, "Top-up order not found"));
    }

    /**
     * Gateway ka webhook. Rules:
     * - Signature galat = reject (fake request)
     * - Order pehle se PAID/FAILED = kuch mat karo, bas 200 do (gateway retries bhejta rehta hai)
     * - Amount match nahi = reject (koi tampering)
     * - SUCCESS = system wallet se user wallet me paisa (ledger ke through)
     */
    @Transactional
    public WebhookAck handleWebhook(String rawBody, String signature) {
        if (!signer.verify(rawBody, signature)) {
            throw new BusinessException(ErrorCode.INVALID_SIGNATURE, "Invalid webhook signature");
        }
        GatewayEvent event = parse(rawBody);

        TopupOrder order = orderRepository.lockById(event.orderId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND, "Unknown order " + event.orderId()));

        if (order.getStatus().isFinal()) {
            log.info("Webhook for already-processed order {} ignored", order.getId());
            return new WebhookAck(order.getId(), order.getStatus(), false);
        }

        if ("FAILED".equals(event.status())) {
            order.markFailed(event.gatewayRef());
            return new WebhookAck(order.getId(), order.getStatus(), true);
        }
        if (!"SUCCESS".equals(event.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Unknown payment status " + event.status());
        }
        if (event.amountPaise() == null || event.amountPaise() != order.getAmountPaise()) {
            throw new BusinessException(ErrorCode.AMOUNT_MISMATCH, "Paid amount does not match the order amount");
        }

        Wallet system = walletService.getSystemTopupWallet();
        Wallet userWallet = walletService.getByUserId(order.getUserId());
        WalletLocker.LockedPair locked = walletLocker.lockBoth(system.getId(), userWallet.getId());

        // Idempotency key = order id. Kisi bhi wajah se dobara aaye to DB unique constraint rok dega.
        PaymentTransaction txn = transactionRepository.saveAndFlush(new PaymentTransaction(
                TxnType.TOPUP, system.getId(), userWallet.getId(), order.getAmountPaise(), null,
                "Wallet top-up", order.getUserId(), "topup:" + order.getId(), clock.instant()));
        ledgerService.post(txn, locked.from(), locked.to());
        order.markPaid(event.gatewayRef(), txn.getId());

        log.info("Top-up order {} paid, credited {} paise to wallet {}", order.getId(), order.getAmountPaise(),
                userWallet.getId());
        return new WebhookAck(order.getId(), order.getStatus(), true);
    }

    private GatewayEvent parse(String rawBody) {
        try {
            GatewayEvent event = objectMapper.readValue(rawBody, GatewayEvent.class);
            if (event.orderId() == null || event.status() == null) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "orderId and status are required");
            }
            return event;
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Malformed webhook body");
        }
    }
}
