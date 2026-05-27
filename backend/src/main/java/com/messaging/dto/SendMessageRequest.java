package com.messaging.dto;

import com.messaging.model.Message;
import lombok.Data;

@Data
public class SendMessageRequest {

    // Either conversationId (existing) or recipientId (new conversation)
    private Long conversationId;
    private Long recipientId;

    // Encrypted message content (AES-256-GCM, encrypted client-side)
    private String encryptedContent;

    // AES key encrypted with recipient's RSA public key (Bouncy Castle RSA-OAEP)
    private String encryptedKey;

    // AES-GCM initialization vector (base64)
    private String iv;

    private Message.MessageType messageType;

    // For file/image messages (S3 key)
    private String fileUrl;
    private String fileName;
}
