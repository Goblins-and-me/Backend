package com.shop.SweetStory.chat.repository;

import com.shop.SweetStory.chat.entity.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    Optional<ChatRoom> findByCustomerId(Long customerId);

    boolean existsByCustomerId(Long customerId);

    List<ChatRoom> findAllByOrderByLastMessageAtDescIdDesc();
}
