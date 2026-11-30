package com.ishika.pocketpay.wallet;

import com.ishika.pocketpay.auth.AuthUser;
import com.ishika.pocketpay.wallet.WalletDtos.BalanceResponse;
import com.ishika.pocketpay.wallet.WalletDtos.StatementPage;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    public BalanceResponse balance(@AuthenticationPrincipal AuthUser user) {
        return walletService.balance(user.id());
    }

    @GetMapping("/statement")
    public StatementPage statement(@AuthenticationPrincipal AuthUser user,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return walletService.statement(user.id(), page, size);
    }
}
