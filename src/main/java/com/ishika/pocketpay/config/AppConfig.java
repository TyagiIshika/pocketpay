package com.ishika.pocketpay.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    // India ka business hai, to "aaj" ka din IST ke hisaab se count hoga (daily limit ke liye)
    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    // Clock ko bean banaya taaki tests me time control kar sakein
    @Bean
    public Clock clock() {
        return Clock.system(IST);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
