package com.supportchat.repository;

import com.supportchat.model.Message;
import com.supportchat.model.MessageStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByConversationIdOrderByCreatedAtAsc(Long conversationId);
    Optional<Message> findTopByConversationIdOrderByCreatedAtDesc(Long conversationId);
    long countByConversationId(Long conversationId);
    long countByConversationIdAndSenderIdNotAndStatusNot(Long conversationId, Long senderId, MessageStatus status);

    @Modifying
    @Query("UPDATE Message m SET m.status = :status WHERE m.conversation.id = :conversationId AND m.sender.id <> :readerId AND m.status <> :status")
    int markMessagesAsStatus(@Param("conversationId") Long conversationId,
                             @Param("readerId") Long readerId,
                             @Param("status") MessageStatus status);
}
