package com.messaging.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket Configuration using STOMP over SockJS.
 *
 * Enables real-time bidirectional communication between clients and the server.
 * Uses STOMP (Simple Text Oriented Messaging Protocol) as the messaging sub-protocol.
 * SockJS provides fallback options for browsers that don't support WebSocket natively.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /**
     * Registers the WebSocket endpoint that clients connect to.
     * SockJS fallback is enabled for broad browser compatibility.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

    /**
     * Configures the message broker:
     * - /app prefix: routes to @MessageMapping methods in controllers
     * - /topic: broadcast to all subscribers (group chats)
     * - /queue: send to specific user (private messages via convertAndSendToUser)
     * - /user prefix: used internally for user-specific destinations
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes("/app");
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setUserDestinationPrefix("/user");
    }
}
