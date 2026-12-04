package com.shop.SweetStory.chat.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerSendMessageRequest(
        @NotBlank(message = "message must not be empty")
        @Size(max = 2000, message = "message must be under 2000 symbols")
        String content
) {
}
