package com.messaging.service;

import com.messaging.dto.ConversationDTO;
import com.messaging.dto.MessageDTO;
import com.messaging.dto.SendMessageRequest;
import com.messaging.dto.UserDTO;
import com.messaging.model.Conversation;
import com.messaging.model.Message;
import com.messaging.model.User;
import com.messaging.repository.ConversationRepository;
import com.messaging.repository.MessageRepository;
import com.messaging.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Sends an encrypted message.
     * The message content is already encrypted client-side (AES-256-GCM).
     * The AES key is encrypted with the recipient's RSA public key (Bouncy Castle).
     * The server stores only ciphertext — true end-to-end encryption.
     */
    @Transactional
    public MessageDTO sendMessage(String senderUsername, SendMessageRequest request) {
        User sender = userRepository.findByUsername(senderUsername)
                .orElseThrow(() -> new RuntimeException("Sender not found"));

        // Resolve or create the conversation
        Conversation conversation = resolveConversation(sender, request);

        Message message = Message.builder()
                .sender(sender)
                .conversation(conversation)
                .encryptedContent(request.getEncryptedContent())
                .encryptedKey(request.getEncryptedKey())
                .iv(request.getIv())
                .messageType(request.getMessageType() != null
                        ? request.getMessageType() : Message.MessageType.TEXT)
                .fileUrl(request.getFileUrl())
                .fileName(request.getFileName())
                .build();

        Message savedMessage = messageRepository.save(message);
        MessageDTO messageDTO = toMessageDTO(savedMessage);

        // Push real-time notification to recipient via WebSocket (STOMP)
        User recipient = conversation.getParticipants().stream()
                .filter(p -> !p.getUsername().equals(senderUsername))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Recipient not found in conversation"));

        messagingTemplate.convertAndSendToUser(
                recipient.getUsername(),
                "/queue/messages",
                messageDTO);

        return messageDTO;
    }

    public List<MessageDTO> getConversationMessages(Long conversationId) {
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId)
                .stream()
                .map(this::toMessageDTO)
                .collect(Collectors.toList());
    }

    public List<ConversationDTO> getUserConversations(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return conversationRepository.findByParticipantId(user.getId())
                .stream()
                .map(this::toConversationDTO)
                .collect(Collectors.toList());
    }

    // ─── Private Helpers ─────────────────────────────────────────────────────

    private Conversation resolveConversation(User sender, SendMessageRequest request) {
        if (request.getConversationId() != null) {
            return conversationRepository.findById(request.getConversationId())
                    .orElseThrow(() -> new RuntimeException("Conversation not found"));
        }

        User recipient = userRepository.findById(request.getRecipientId())
                .orElseThrow(() -> new RuntimeException("Recipient not found"));

        return conversationRepository
                .findConversationBetweenUsers(sender.getId(), recipient.getId())
                .orElseGet(() -> {
                    List<User> participants = new ArrayList<>();
                    participants.add(sender);
                    participants.add(recipient);
                    Conversation newConversation = Conversation.builder()
                            .participants(participants)
                            .build();
                    return conversationRepository.save(newConversation);
                });
    }

    private MessageDTO toMessageDTO(Message message) {
        return MessageDTO.builder()
                .id(message.getId())
                .conversationId(message.getConversation().getId())
                .senderUsername(message.getSender().getUsername())
                .senderId(message.getSender().getId())
                .encryptedContent(message.getEncryptedContent())
                .encryptedKey(message.getEncryptedKey())
                .iv(message.getIv())
                .messageType(message.getMessageType())
                .fileUrl(message.getFileUrl())
                .fileName(message.getFileName())
                .createdAt(message.getCreatedAt())
                .read(message.isRead())
                .build();
    }

    private ConversationDTO toConversationDTO(Conversation conversation) {
        List<UserDTO> participants = conversation.getParticipants().stream()
                .map(u -> UserDTO.builder()
                        .id(u.getId())
                        .username(u.getUsername())
                        .email(u.getEmail())
                        .publicKey(u.getPublicKey())
                        .online(u.isOnline())
                        .build())
                .collect(Collectors.toList());

        List<Message> messages = conversation.getMessages();
        MessageDTO lastMessage = null;
        if (messages != null && !messages.isEmpty()) {
            lastMessage = toMessageDTO(messages.get(messages.size() - 1));
        }

        return ConversationDTO.builder()
                .id(conversation.getId())
                .participants(participants)
                .lastMessage(lastMessage)
                .createdAt(conversation.getCreatedAt())
                .build();
    }
}
