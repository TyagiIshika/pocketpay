package com.ishika.pocketpay.auth;

import com.ishika.pocketpay.auth.AuthDtos.AuthResponse;
import com.ishika.pocketpay.auth.AuthDtos.LoginRequest;
import com.ishika.pocketpay.auth.AuthDtos.RegisterRequest;
import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.controls.SpendControl;
import com.ishika.pocketpay.controls.SpendControlRepository;
import com.ishika.pocketpay.user.Role;
import com.ishika.pocketpay.user.User;
import com.ishika.pocketpay.user.UserRepository;
import com.ishika.pocketpay.wallet.WalletService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final SpendControlRepository spendControlRepository;
    private final WalletService walletService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final long defaultTeenDailyLimitPaise;

    public AuthService(UserRepository userRepository, SpendControlRepository spendControlRepository,
                       WalletService walletService, PasswordEncoder passwordEncoder, JwtService jwtService,
                       @Value("${pocketpay.defaults.teen-daily-limit}") BigDecimal defaultTeenDailyLimit) {
        this.userRepository = userRepository;
        this.spendControlRepository = spendControlRepository;
        this.walletService = walletService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.defaultTeenDailyLimitPaise = Money.toPaise(defaultTeenDailyLimit);
    }

    /** User + uska wallet (+ teen ho to default controls) ek hi DB transaction me banta hai. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByPhone(req.phone())) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_REGISTERED, "Phone number is already registered");
        }

        Long parentId = null;
        if (req.role() == Role.TEEN) {
            if (req.parentPhone() == null) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "parentPhone is required for a TEEN account");
            }
            User parent = userRepository.findByPhone(req.parentPhone())
                    .filter(u -> u.getRole() == Role.PARENT)
                    .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND,
                            "No parent account found with this phone"));
            parentId = parent.getId();
        }

        User user = userRepository.save(new User(req.name().trim(), req.phone(),
                passwordEncoder.encode(req.password()), req.role(), parentId));
        walletService.createWalletFor(user.getId());

        if (user.isTeen()) {
            spendControlRepository.save(new SpendControl(user.getId(), defaultTeenDailyLimitPaise));
        }
        return toResponse(user);
    }

    public AuthResponse login(LoginRequest req) {
        // Phone galat ho ya password, dono me same error. Isse koi ye pata nahi laga sakta ki kaunsa phone registered hai.
        User user = userRepository.findByPhone(req.phone())
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS, "Invalid phone or password"));
        return toResponse(user);
    }

    private AuthResponse toResponse(User user) {
        return new AuthResponse(user.getId(), user.getName(), user.getRole(),
                jwtService.generateToken(user), jwtService.expirySeconds());
    }
}
