package com.example.taskbot.ai.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AiTaskRecommendationResponse(
        String model,
        List<AiTaskRecommendationItem> recommendations,
        OffsetDateTime generatedAt,
        OffsetDateTime nextRefreshAt,
        boolean cached
) {
}
