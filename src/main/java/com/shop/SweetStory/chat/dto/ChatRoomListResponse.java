package com.shop.SweetStory.chat.dto;

import java.util.List;

public record ChatRoomListResponse (
        List<ChatRoomResponse> rooms
) {
}
