package com.promanage.service.dto.response;

public record SearchSuggestionResponse(
        String text,
        String type,
        Double score,
        String context
) {
}
