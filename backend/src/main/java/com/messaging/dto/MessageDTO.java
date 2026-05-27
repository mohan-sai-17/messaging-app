package com.messaging.dto;

import com.messaging.model.Message;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageDTO {

    private Long id;
    private Long conversationId;
    private String senderUsername;
    private Long senderId;
    private String encryptedContent;
    private String encryptedKey;
    private String iv;
    private Message.MessageType messageType;
    private String fileUrl;
    private String fileName;
    private LocalDateTime createdAt;
    private boolean read;
}
