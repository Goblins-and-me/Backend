package com.shop.SweetStory.chat.dto;

import java.time.LocalDateTime;

public record ChatRoomResponse (
        Long id,
        Long customerId,
        String customerName,
        String customerEmail,
        String lastMessage,
        LocalDateTime lastMessageAt,
        int unreadByAdmin
) {
}
