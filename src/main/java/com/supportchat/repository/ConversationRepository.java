package com.supportchat.repository;

import com.supportchat.model.Conversation;
import com.supportchat.model.ConversationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    List<Conversation> findByCustomerIdOrderByUpdatedAtDesc(Long customerId);
    List<Conversation> findAllByOrderByUpdatedAtDesc();
    List<Conversation> findByStatusOrderByUpdatedAtDesc(ConversationStatus status);
    List<Conversation> findByStaffIdOrderByUpdatedAtDesc(Long staffId);
    long countByStatus(ConversationStatus status);
}
