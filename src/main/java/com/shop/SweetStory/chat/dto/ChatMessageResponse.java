package com.shop.SweetStory.chat.dto;

import java.time.LocalDateTime;

public record ChatMessageResponse (
        Long id,
        Long roomId,
        Long senderId,
        String senderName,
        Boolean isAdmin,
        String content,
        LocalDateTime createdAt
) {
}
