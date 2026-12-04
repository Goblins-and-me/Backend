package com.shop.SweetStory.chat.repository;

import com.shop.SweetStory.chat.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findAllByRoomIdOrderByCreatedAtAscIdAsc(Long roomId);

    Optional<ChatMessage> findTopByRoomIdOrderByCreatedAtDescIdDesc(Long roomId);
}
