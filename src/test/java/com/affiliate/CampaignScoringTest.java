package com.affiliate;

import com.affiliate.model.Campaign;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CampaignScoringTest {

    @Test
    void highPerformanceCampaign_shouldScoreHigh() {
        Campaign c = Campaign.builder()
                .clicks(1000L)
                .conversions(50L)       // CVR = 5%
                .revenue(new BigDecimal("500"))  // RPC = 0.5
                .commissionRate(new BigDecimal("40"))
                .build();

        // Score = 5*5 + 0.5*2 + 40*0.3 = 25 + 1 + 12 = 38
        assertThat(c.getPerformanceScore()).isEqualTo(38);
        assertThat(c.getScoreLevel()).isEqualTo(Campaign.ScoreLevel.MEDIUM);
    }

    @Test
    void noCampaignData_shouldScoreZero() {
        Campaign c = Campaign.builder().build();
        assertThat(c.getPerformanceScore()).isEqualTo(0);
        assertThat(c.getScoreLevel()).isEqualTo(Campaign.ScoreLevel.LOW);
    }

    @Test
    void cvr_calculatedCorrectly() {
        Campaign c = Campaign.builder()
                .clicks(200L)
                .conversions(10L)
                .build();
        assertThat(c.getCvr()).isEqualTo(5.0);
    }

    @Test
    void scoreCapAt99() {
        Campaign c = Campaign.builder()
                .clicks(100L)
                .conversions(100L)      // CVR = 100% → *5 = 500
                .revenue(new BigDecimal("10000"))
                .commissionRate(new BigDecimal("100"))
                .build();
        assertThat(c.getPerformanceScore()).isEqualTo(99);
    }
}
