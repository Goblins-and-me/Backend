package com.shop.SweetStory.chat.service;

import com.shop.SweetStory.auth.entity.User;
import com.shop.SweetStory.auth.repository.UserRepository;
import com.shop.SweetStory.chat.dto.AdminReplyMessageRequest;
import com.shop.SweetStory.chat.dto.ChatMessageListResponse;
import com.shop.SweetStory.chat.dto.ChatMessageResponse;
import com.shop.SweetStory.chat.dto.ChatRoomListResponse;
import com.shop.SweetStory.chat.dto.ChatRoomResponse;
import com.shop.SweetStory.chat.dto.CustomerSendMessageRequest;
import com.shop.SweetStory.chat.entity.ChatMessage;
import com.shop.SweetStory.chat.entity.ChatRoom;
import com.shop.SweetStory.chat.repository.ChatMessageRepository;
import com.shop.SweetStory.chat.repository.ChatRoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final UserRepository userRepository;

    public ChatService(
            ChatMessageRepository chatMessageRepository,
            ChatRoomRepository chatRoomRepository,
            UserRepository userRepository
    ) {
        this.chatMessageRepository = chatMessageRepository;
        this.chatRoomRepository = chatRoomRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ChatMessageResponse sendCustomerMessage(String customerEmail, CustomerSendMessageRequest request) {
        String content = normalizeContent(request.content());
        User customer = findUserByEmail(customerEmail);

        ChatRoom room = chatRoomRepository.findByCustomerId(customer.getId())
                .orElseGet(() -> {
                    ChatRoom newRoom = new ChatRoom();
                    newRoom.setCustomer(customer);
                    newRoom.setUnreadByAdmin(0);
                    return chatRoomRepository.save(newRoom);
                });

        LocalDateTime now = LocalDateTime.now();

        ChatMessage message = new ChatMessage();
        message.setContent(content);
        message.setCreatedAt(now);
        message.setIsAdmin(false);
        message.setRoom(room);
        message.setSender(customer);

        ChatMessage savedMessage = chatMessageRepository.save(message);

        room.setLastMessageAt(now);
        room.setUnreadByAdmin(room.getUnreadByAdmin() + 1);
        chatRoomRepository.save(room);

        return toMessageResponse(savedMessage);
    }

    @Transactional
    public ChatMessageResponse sendAdminReply(String adminEmail, AdminReplyMessageRequest request) {
        String content = normalizeContent(request.content());
        Long roomId = request.roomId();
        User admin = findUserByEmail(adminEmail);
        ChatRoom room = findRoomOrThrow(roomId);

        LocalDateTime now = LocalDateTime.now();

        ChatMessage message = new ChatMessage();
        message.setRoom(room);
        message.setSender(admin);
        message.setContent(content);
        message.setIsAdmin(true);
        message.setCreatedAt(now);

        ChatMessage savedMessage = chatMessageRepository.save(message);

        room.setLastMessageAt(now);
        chatRoomRepository.save(room);

        return toMessageResponse(savedMessage);
    }

    public ChatMessageListResponse getMyMessages(String customerEmail) {
        User customer = findUserByEmail(customerEmail);
        List<ChatMessageResponse> items = chatRoomRepository.findByCustomerId(customer.getId())
                .map(room -> chatMessageRepository.findAllByRoomIdOrderByCreatedAtAscIdAsc(room.getId())
                        .stream()
                        .map(this::toMessageResponse)
                        .toList())
                .orElseGet(List::of);
        return new ChatMessageListResponse(items);
    }

    public ChatRoomListResponse getAllRoomsForAdmin() {
        List<ChatRoomResponse> items = chatRoomRepository.findAllByOrderByLastMessageAtDescIdDesc()
                .stream()
                .map(this::toRoomResponse)
                .toList();
        return new ChatRoomListResponse(items);
    }

    @Transactional
    public ChatMessageListResponse getRoomMessagesForAdmin(Long roomId) {
        ChatRoom room = findRoomOrThrow(roomId);
        if (room.getUnreadByAdmin() > 0) {
            room.setUnreadByAdmin(0);
            chatRoomRepository.save(room);
        }

        List<ChatMessageResponse> items = chatMessageRepository.findAllByRoomIdOrderByCreatedAtAscIdAsc(room.getId())
                .stream()
                .map(this::toMessageResponse)
                .toList();
        return new ChatMessageListResponse(items);
    }

    public String getCustomerEmailByRoomId(Long roomId) {
        ChatRoom room = findRoomOrThrow(roomId);
        User customer = room.getCustomer();
        if (customer == null || customer.getEmail() == null) {
            throw new IllegalStateException("Customer email not found for room id: " + roomId);
        }
        return customer.getEmail();
    }

    private String normalizeContent(String rawContent) {
        if (rawContent == null || rawContent.isBlank()) {
            throw new IllegalArgumentException("Message content must not be blank");
        }
        return rawContent.trim();
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + email));
    }

    private ChatRoom findRoomOrThrow(Long roomId) {
        return chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new NoSuchElementException("Chat room not found with id: " + roomId));
    }

    private ChatMessageResponse toMessageResponse(ChatMessage message) {
        User sender = message.getSender();
        return new ChatMessageResponse(
                message.getId(),
                message.getRoom().getId(),
                sender != null ? sender.getId() : null,
                sender != null ? sender.getName() : null,
                message.getIsAdmin(),
                message.getContent(),
                message.getCreatedAt()
        );
    }

    private ChatRoomResponse toRoomResponse(ChatRoom room) {
        User customer = room.getCustomer();
        String lastMessage = chatMessageRepository.findTopByRoomIdOrderByCreatedAtDescIdDesc(room.getId())
                .map(ChatMessage::getContent)
                .orElse(null);

        return new ChatRoomResponse(
                room.getId(),
                customer != null ? customer.getId() : null,
                customer != null ? customer.getName() : null,
                customer != null ? customer.getEmail() : null,
                lastMessage,
                room.getLastMessageAt(),
                room.getUnreadByAdmin()
        );
    }
}