package com.affiliate.engine;

import com.affiliate.model.Campaign;
import com.affiliate.model.User;

import java.util.List;

public interface RecommendationRule {
    String getRuleName();
    List<EngineResult> evaluate(User user, List<Campaign> campaigns);
}
