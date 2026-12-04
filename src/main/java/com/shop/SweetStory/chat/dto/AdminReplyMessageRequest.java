package com.shop.SweetStory.chat.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminReplyMessageRequest (
        @NotNull(message = "room id must not be empty")
        Long roomId,

        @NotNull(message = "content must not be null")
        @Size(max = 2000, message = "content size must be under 2000")
        String content
) {
}
