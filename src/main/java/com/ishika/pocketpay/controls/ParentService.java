package com.ishika.pocketpay.controls;

import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.controls.ParentDtos.ControlsResponse;
import com.ishika.pocketpay.controls.ParentDtos.TeenSummary;
import com.ishika.pocketpay.controls.ParentDtos.UpdateControlsRequest;
import com.ishika.pocketpay.user.User;
import com.ishika.pocketpay.user.UserRepository;
import com.ishika.pocketpay.wallet.Wallet;
import com.ishika.pocketpay.wallet.WalletDtos.StatementPage;
import com.ishika.pocketpay.wallet.WalletService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Parent ke saare kaam. Har method pehle check karta hai ki teen sach me isi parent ka hai. */
@Service
public class ParentService {

    private final UserRepository userRepository;
    private final SpendControlRepository spendControlRepository;
    private final SpendControlService spendControlService;
    private final WalletService walletService;

    public ParentService(UserRepository userRepository, SpendControlRepository spendControlRepository,
                         SpendControlService spendControlService, WalletService walletService) {
        this.userRepository = userRepository;
        this.spendControlRepository = spendControlRepository;
        this.spendControlService = spendControlService;
        this.walletService = walletService;
    }

    @Transactional(readOnly = true)
    public List<TeenSummary> listTeens(Long parentId) {
        return userRepository.findByParentIdOrderByIdAsc(parentId).stream().map(this::summary).toList();
    }

    @Transactional
    public TeenSummary updateControls(Long parentId, Long teenId, UpdateControlsRequest req) {
        User teen = requireOwnTeen(parentId, teenId);
        SpendControl control = spendControlRepository.findById(teen.getId()).orElseThrow();
        control.update(Money.toPaise(req.dailyLimit()),
                req.perTransactionLimit() == null ? null : Money.toPaise(req.perTransactionLimit()),
                req.frozen(), req.blockedCategories());
        return summary(teen);
    }

    @Transactional(readOnly = true)
    public StatementPage teenStatement(Long parentId, Long teenId, int page, int size) {
        User teen = requireOwnTeen(parentId, teenId);
        return walletService.statement(teen.getId(), page, size);
    }

    private User requireOwnTeen(Long parentId, Long teenId) {
        // Doosre parent ke teen ka data dikhna nahi chahiye (IDOR bug se bachne ke liye)
        return userRepository.findById(teenId)
                .filter(u -> u.isTeen() && parentId.equals(u.getParentId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "Teen account not found"));
    }

    private TeenSummary summary(User teen) {
        Wallet wallet = walletService.getByUserId(teen.getId());
        SpendControl c = spendControlRepository.findById(teen.getId()).orElseThrow();
        ControlsResponse controls = new ControlsResponse(Money.toRupees(c.getDailyLimitPaise()),
                c.getPerTxnLimitPaise() == null ? null : Money.toRupees(c.getPerTxnLimitPaise()),
                c.isFrozen(), c.getBlockedCategories());
        return new TeenSummary(teen.getId(), teen.getName(), teen.getPhone(),
                Money.toRupees(wallet.getBalancePaise()),
                Money.toRupees(spendControlService.spentTodayPaise(wallet.getId())), controls);
    }
}
