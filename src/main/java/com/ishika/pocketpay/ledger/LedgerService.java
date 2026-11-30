package com.ishika.pocketpay.ledger;

import com.ishika.pocketpay.transaction.PaymentTransaction;
import com.ishika.pocketpay.wallet.Wallet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Paisa move karne ka EK hi raasta. Koi bhi service wallet ka balance directly nahi badalti,
 * sab yahi se jata hai, taaki har movement ki DEBIT + CREDIT entry zaroor bane.
 */
@Service
public class LedgerService {

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    /**
     * Dono wallets caller ne pehle se LOCK kar rakhe hone chahiye.
     * MANDATORY = bina chalti hui DB transaction ke call hua to error, taaki galti se aadha kaam commit na ho.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void post(PaymentTransaction txn, Wallet from, Wallet to) {
        long amount = txn.getAmountPaise();
        from.debit(amount);
        to.credit(amount);
        ledgerEntryRepository.saveAll(List.of(
                new LedgerEntry(txn.getId(), from.getId(), EntryDirection.DEBIT, amount,
                        from.getBalancePaise(), txn.getCreatedAt()),
                new LedgerEntry(txn.getId(), to.getId(), EntryDirection.CREDIT, amount,
                        to.getBalancePaise(), txn.getCreatedAt())));
    }
}
