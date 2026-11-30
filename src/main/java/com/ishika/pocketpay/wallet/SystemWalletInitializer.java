package com.ishika.pocketpay.wallet;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** App start hote hi system top-up wallet bana deta hai (agar pehle se nahi hai). */
@Component
public class SystemWalletInitializer implements ApplicationRunner {

    private final WalletRepository walletRepository;

    public SystemWalletInitializer(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (walletRepository.findFirstByType(WalletType.SYSTEM_TOPUP).isEmpty()) {
            walletRepository.save(new Wallet(null, WalletType.SYSTEM_TOPUP));
        }
    }
}
