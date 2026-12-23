package com.supportchat.service;

import com.supportchat.config.OnlineUserTracker;
import com.supportchat.dto.ChatMessageDTO;
import com.supportchat.dto.ConversationSummaryDTO;
import com.supportchat.model.*;
import com.supportchat.repository.ConversationParticipantRepository;
import com.supportchat.repository.ConversationRepository;
import com.supportchat.repository.MessageRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private static final DateTimeFormatter SHORT_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM");

    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageRepository messageRepository;
    private final OnlineUserTracker onlineUserTracker;

    public ChatService(ConversationRepository conversationRepository,
                       ConversationParticipantRepository participantRepository,
                       MessageRepository messageRepository,
                       OnlineUserTracker onlineUserTracker) {
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.messageRepository = messageRepository;
        this.onlineUserTracker = onlineUserTracker;
    }

    @Transactional(readOnly = true)
    public List<ConversationSummaryDTO> getConversationsForUser(User user) {
        List<Conversation> conversations;
        if (user.getRole() == Role.CUSTOMER) {
            conversations = conversationRepository.findByCustomerIdOrderByUpdatedAtDesc(user.getId());
        } else {
            conversations = conversationRepository.findAllByOrderByUpdatedAtDesc();
        }
        return conversations.stream()
                .map(c -> toSummaryDTO(c, user.getId()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ConversationSummaryDTO> getAllConversationsForAdmin() {
        return conversationRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(c -> toSummaryDTO(c, null))
                .collect(Collectors.toList());
    }

    @Transactional
    public ConversationSummaryDTO createConversation(User customer, String subject) {
        if (customer.getRole() != Role.CUSTOMER && customer.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Chỉ khách hàng mới có thể tạo yêu cầu hỗ trợ mới.");
        }
        Conversation conv = new Conversation();
        conv.setCustomer(customer);
        conv.setSubject(subject != null && !subject.isBlank() ? subject.trim() : "Yêu cầu hỗ trợ mới");
        conv.setStatus(ConversationStatus.OPEN);
        Conversation saved = conversationRepository.save(conv);

        ensureParticipant(saved, customer);

        Message welcome = new Message();
        welcome.setConversation(saved);
        welcome.setSender(customer);
        welcome.setContent("Cuộc hội thoại đã được tạo. Nhân viên hỗ trợ sẽ phản hồi trong giây lát.");
        welcome.setMessageType(MessageType.SYSTEM);
        welcome.setStatus(MessageStatus.READ);
        messageRepository.save(welcome);

        return toSummaryDTO(saved, customer.getId());
    }

    @Transactional
    public Conversation getOrCreateDefaultConversationForCustomer(User customer) {
        List<Conversation> existing = conversationRepository.findByCustomerIdOrderByUpdatedAtDesc(customer.getId());
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        Conversation conv = new Conversation();
        conv.setCustomer(customer);
        conv.setSubject("Hỗ trợ khách hàng trực tuyến");
        conv.setStatus(ConversationStatus.OPEN);
        Conversation saved = conversationRepository.save(conv);
        ensureParticipant(saved, customer);
        return saved;
    }

    @Transactional
    public ConversationSummaryDTO assignStaffToConversation(Long conversationId, User staff) {
        if (staff.getRole() != Role.STAFF && staff.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Bạn không có quyền tiếp nhận cuộc hội thoại.");
        }
        Conversation conv = findConversationById(conversationId);
        if (conv.getStaff() == null || !conv.getStaff().getId().equals(staff.getId())) {
            conv.setStaff(staff);
            if (conv.getStatus() == ConversationStatus.OPEN) {
                conv.setStatus(ConversationStatus.IN_PROGRESS);
            }
            conv.setUpdatedAt(LocalDateTime.now());
            conversationRepository.save(conv);
            ensureParticipant(conv, staff);
        }
        return toSummaryDTO(conv, staff.getId());
    }

    @Transactional
    public ChatMessageDTO createSystemMessage(Long conversationId, User actor, String content) {
        Conversation conv = findConversationById(conversationId);
        Message sys = new Message();
        sys.setConversation(conv);
        sys.setSender(actor);
        sys.setContent(content);
        sys.setMessageType(MessageType.SYSTEM);
        sys.setStatus(MessageStatus.READ);
        Message saved = messageRepository.save(sys);
        conv.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conv);
        return ChatMessageDTO.fromEntity(saved);
    }

    @Transactional
    public ConversationSummaryDTO rateConversation(Long conversationId, User customer, int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Điểm đánh giá phải từ 1 đến 5 sao.");
        }
        Conversation conv = findConversationById(conversationId);
        verifyAccess(conv, customer, false);
        conv.setRating(rating);
        conv.setRatingComment(comment != null && !comment.isBlank() ? comment.trim() : null);
        conv.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conv);
        return toSummaryDTO(conv, customer.getId());
    }

    public Double getAverageRating() {
        return conversationRepository.findAverageRating();
    }

    public long countRatedConversations() {
        return conversationRepository.countByRatingIsNotNull();
    }

    @Transactional
    public ConversationSummaryDTO updateConversationStatus(Long conversationId, ConversationStatus newStatus, User actor) {
        if (actor.getRole() != Role.STAFF && actor.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Chỉ nhân viên hỗ trợ hoặc quản trị viên mới có thể cập nhật trạng thái.");
        }
        Conversation conv = findConversationById(conversationId);
        conv.setStatus(newStatus);
        conv.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conv);
        return toSummaryDTO(conv, actor.getId());
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDTO> getMessages(Long conversationId, User requester) {
        Conversation conv = findConversationById(conversationId);
        verifyAccess(conv, requester, false);
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId).stream()
                .map(ChatMessageDTO::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public ChatMessageDTO saveMessage(Long conversationId, User sender, String rawContent) {
        if (rawContent == null || rawContent.isBlank()) {
            throw new IllegalArgumentException("Nội dung tin nhắn không được để trống.");
        }
        String content = rawContent.trim();
        if (content.length() > 4000) {
            throw new IllegalArgumentException("Tin nhắn vượt quá giới hạn 4000 ký tự.");
        }

        Conversation conv = findConversationById(conversationId);
        verifyAccess(conv, sender, true);

        // Nếu nhân viên hỗ trợ nhắn vào hội thoại chưa có người phụ trách -> tự động tiếp nhận
        if (sender.getRole() == Role.STAFF) {
            if (conv.getStaff() == null) {
                conv.setStaff(sender);
            }
            if (conv.getStatus() == ConversationStatus.OPEN) {
                conv.setStatus(ConversationStatus.IN_PROGRESS);
            }
            ensureParticipant(conv, sender);
        } else if (sender.getRole() == Role.CUSTOMER) {
            // Nếu khách hàng nhắn lại vào hội thoại đã đóng -> mở lại hội thoại
            if (conv.getStatus() == ConversationStatus.RESOLVED) {
                conv.setStatus(ConversationStatus.OPEN);
            }
            ensureParticipant(conv, sender);
        }

        Message msg = new Message();
        msg.setConversation(conv);
        msg.setSender(sender);
        msg.setContent(content);
        msg.setMessageType(MessageType.CHAT);
        msg.setStatus(MessageStatus.SENT);
        Message saved = messageRepository.save(msg);

        conv.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conv);

        return ChatMessageDTO.fromEntity(saved);
    }

    @Transactional
    public void markAsRead(Long conversationId, User reader) {
        Conversation conv = findConversationById(conversationId);
        verifyAccess(conv, reader, false);
        messageRepository.markMessagesAsStatus(conversationId, reader.getId(), MessageStatus.READ);
        participantRepository.findByConversationIdAndUserId(conversationId, reader.getId())
                .ifPresent(p -> {
                    p.setLastReadAt(LocalDateTime.now());
                    participantRepository.save(p);
                });
    }

    public Conversation findConversationById(Long conversationId) {
        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cuộc hội thoại #" + conversationId));
    }

    public void verifyAccess(Conversation conv, User user, boolean forSending) {
        if (user.getRole() == Role.ADMIN) {
            return;
        }
        if (user.getRole() == Role.CUSTOMER) {
            if (!conv.getCustomer().getId().equals(user.getId())) {
                throw new AccessDeniedException("Bạn không có quyền truy cập cuộc hội thoại này.");
            }
            return;
        }
        if (user.getRole() == Role.STAFF) {
            // Nhân viên có thể xem tất cả hội thoại hỗ trợ;
            // Khi gửi tin nhắn, nếu chưa có nhân viên phụ trách thì tự động tiếp nhận,
            // nếu đã có nhân viên khác phụ trách thì kiểm tra quyền tham gia.
            if (forSending && conv.getStaff() != null
                    && !conv.getStaff().getId().equals(user.getId())
                    && !participantRepository.existsByConversationIdAndUserId(conv.getId(), user.getId())) {
                throw new AccessDeniedException("Cuộc hội thoại này đang được nhân viên khác phụ trách.");
            }
            return;
        }
        throw new AccessDeniedException("Không có quyền truy cập.");
    }

    public long countAllConversations() {
        return conversationRepository.count();
    }

    public long countConversationsByStatus(ConversationStatus status) {
        return conversationRepository.countByStatus(status);
    }

    public long countAllMessages() {
        return messageRepository.count();
    }

    private void ensureParticipant(Conversation conv, User user) {
        if (!participantRepository.existsByConversationIdAndUserId(conv.getId(), user.getId())) {
            ConversationParticipant p = new ConversationParticipant();
            p.setConversation(conv);
            p.setUser(user);
            participantRepository.save(p);
        }
    }

    public ConversationSummaryDTO toSummaryDTO(Conversation conv, Long viewerUserId) {
        ConversationSummaryDTO dto = new ConversationSummaryDTO();
        dto.setId(conv.getId());
        dto.setSubject(conv.getSubject());
        dto.setStatus(conv.getStatus());

        User customer = conv.getCustomer();
        dto.setCustomerId(customer.getId());
        dto.setCustomerUsername(customer.getUsername());
        dto.setCustomerFullName(customer.getFullName());
        dto.setCustomerEmail(customer.getEmail());
        dto.setCustomerInitials(customer.getInitials());
        dto.setCustomerAvatarColor(customer.getAvatarColor());
        dto.setCustomerOnline(onlineUserTracker.isOnline(customer.getUsername()) || customer.isOnline());

        User staff = conv.getStaff();
        if (staff != null) {
            dto.setStaffId(staff.getId());
            dto.setStaffUsername(staff.getUsername());
            dto.setStaffFullName(staff.getFullName());
            dto.setStaffInitials(staff.getInitials());
            dto.setStaffAvatarColor(staff.getAvatarColor());
            dto.setStaffOnline(onlineUserTracker.isOnline(staff.getUsername()) || staff.isOnline());
        }

        Optional<Message> lastMsgOpt = messageRepository.findTopByConversationIdOrderByCreatedAtDesc(conv.getId());
        if (lastMsgOpt.isPresent()) {
            Message last = lastMsgOpt.get();
            dto.setLastMessage(last.getContent());
            if (last.getCreatedAt() != null) {
                dto.setLastMessageTime(last.getCreatedAt().format(SHORT_FMT));
            }
        } else {
            dto.setLastMessage("Chưa có tin nhắn nào");
            if (conv.getUpdatedAt() != null) {
                dto.setLastMessageTime(conv.getUpdatedAt().format(SHORT_FMT));
            }
        }

        dto.setTotalMessages(messageRepository.countByConversationId(conv.getId()));
        dto.setRating(conv.getRating());
        dto.setRatingComment(conv.getRatingComment());
        if (viewerUserId != null) {
            dto.setUnreadCount(messageRepository.countByConversationIdAndSenderIdNotAndStatusNot(
                    conv.getId(), viewerUserId, MessageStatus.READ));
        }
        return dto;
    }
}
