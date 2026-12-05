package com.shop.SweetStory.chat.controller;

import com.shop.SweetStory.chat.dto.*;
import com.shop.SweetStory.chat.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/admin/chats")
public class AdminChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public AdminChatController(ChatService chatService, SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping
    public ResponseEntity<ChatRoomListResponse> getAllRooms() {
        return ResponseEntity.ok(chatService.getAllRoomsForAdmin());
    }

    @GetMapping("/{roomId}/messages")
    public ResponseEntity<ChatMessageListResponse> getRoomMessages(@PathVariable Long roomId) {
        return ResponseEntity.ok(chatService.getRoomMessagesForAdmin(roomId));
    }

    @MessageMapping("/admin.chat.reply")
    public void handleAdminReply(
            @Valid @Payload AdminReplyMessageRequest request,
            Principal principal
    ) {
        String adminEmail = extractEmail(principal);
        ChatMessageResponse saved = chatService.sendAdminReply(adminEmail, request);
        String customerEmail = chatService.getCustomerEmailByRoomId(request.roomId());

        messagingTemplate.convertAndSendToUser(customerEmail, "/queue/messages", saved);
        messagingTemplate.convertAndSend("/topic/admin.chats", saved);
    }

    private String extractEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new IllegalStateException("Authenticated WebSocket principal not found");
        }
        return principal.getName();
    }
}