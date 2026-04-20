package com.affiliate.config;

import com.affiliate.model.Campaign;
import com.affiliate.model.User;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final CampaignRepository campaignRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        
        User adminUser = userRepository.findByEmail("admin@gmail.com").orElseGet(() -> {
            User newUser = User.builder()
                .email("admin@gmail.com")
                .password(passwordEncoder.encode("123123"))
                .role("ROLE_USER")
                .build();
            return userRepository.save(newUser);
        });

        if (campaignRepository.count() > 0) return;

        List<Campaign> samples = List.of(
                Campaign.builder()
                        .name("Shopee Electronics Sale")
                        .url("https://shopee.vn/m/electronics")
                        .platform(Campaign.Platform.SHOPEE)
                        .category("Productivity")
                        .commissionRate(new BigDecimal("10"))
                        .clicks(1200L)
                        .conversions(48L)
                        .revenue(new BigDecimal("2880.00"))
                        .user(adminUser)
                        .build(),
                Campaign.builder()
                        .name("Lazada Home Appliances")
                        .url("https://www.lazada.vn/home")
                        .platform(Campaign.Platform.LAZADA)
                        .category("Design")
                        .commissionRate(new BigDecimal("8"))
                        .clicks(850L)
                        .conversions(17L)
                        .revenue(new BigDecimal("816.00"))
                        .user(adminUser)
                        .build(),
                Campaign.builder()
                        .name("AccessTrade Marketing")
                        .url("https://accesstrade.vn/campaign/marketing")
                        .platform(Campaign.Platform.ACCESSTRADE)
                        .category("Marketing")
                        .commissionRate(new BigDecimal("15"))
                        .clicks(420L)
                        .conversions(6L)
                        .revenue(new BigDecimal("594.00"))
                        .user(adminUser)
                        .build(),
                Campaign.builder()
                        .name("Tiktok Fashion Hot")
                        .url("https://tiktok.com/shop/fashion")
                        .platform(Campaign.Platform.TIKTOK)
                        .category("DevTools")
                        .commissionRate(new BigDecimal("12"))
                        .clicks(190L)
                        .conversions(2L)
                        .revenue(new BigDecimal("96.00"))
                        .user(adminUser)
                        .build()
        );

        campaignRepository.saveAll(samples);
        log.info("Seeded {} sample campaigns for admin user", samples.size());
    }
}
