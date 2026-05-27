package com.messaging.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 50)
    private String username;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    // RSA Public Key (stored on server, shared with others for encryption)
    @Column(name = "public_key", columnDefinition = "TEXT")
    private String publicKey;

    // RSA Private Key (returned to client on login, stored in localStorage)
    @Column(name = "private_key", columnDefinition = "TEXT")
    private String privateKey;

    @Column(name = "is_online")
    @Builder.Default
    private boolean online = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
