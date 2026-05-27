package com.messaging.controller;

import com.messaging.dto.ConversationDTO;
import com.messaging.dto.MessageDTO;
import com.messaging.dto.SendMessageRequest;
import com.messaging.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    /**
     * WebSocket endpoint for real-time message delivery.
     * Clients send to /app/chat.send — the message is then pushed
     * to the recipient via /user/{username}/queue/messages.
     */
    @MessageMapping("/chat.send")
    public void sendMessageWs(@Payload SendMessageRequest request, Principal principal) {
        messageService.sendMessage(principal.getName(), request);
    }

    /**
     * REST fallback for sending messages (used when WebSocket is not available).
     */
    @PostMapping("/send")
    public ResponseEntity<MessageDTO> sendMessage(@RequestBody SendMessageRequest request,
                                                   Authentication authentication) {
        return ResponseEntity.ok(messageService.sendMessage(authentication.getName(), request));
    }

    /**
     * Retrieves all messages in a conversation (encrypted — client decrypts locally).
     */
    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<List<MessageDTO>> getMessages(@PathVariable Long conversationId) {
        return ResponseEntity.ok(messageService.getConversationMessages(conversationId));
    }

    /**
     * Returns all conversations for the authenticated user.
     */
    @GetMapping("/conversations")
    public ResponseEntity<List<ConversationDTO>> getConversations(Authentication authentication) {
        return ResponseEntity.ok(messageService.getUserConversations(authentication.getName()));
    }
}
