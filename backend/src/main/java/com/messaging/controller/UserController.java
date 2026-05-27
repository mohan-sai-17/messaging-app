package com.messaging.controller;

import com.messaging.dto.UserDTO;
import com.messaging.model.User;
import com.messaging.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    @GetMapping("/me")
    public ResponseEntity<UserDTO> getCurrentUser(Authentication authentication) {
        User user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return ResponseEntity.ok(toDTO(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getUserById(@PathVariable Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return ResponseEntity.ok(toDTO(user));
    }

    /**
     * Search for users by username (used to start new conversations).
     * Excludes the currently authenticated user from results.
     */
    @GetMapping("/search")
    public ResponseEntity<List<UserDTO>> searchUsers(@RequestParam String query,
                                                      Authentication authentication) {
        List<UserDTO> results = userRepository.findByUsernameContainingIgnoreCase(query)
                .stream()
                .filter(u -> !u.getUsername().equals(authentication.getName()))
                .map(this::toDTO)
                .collect(Collectors.toList());
        return ResponseEntity.ok(results);
    }

    private UserDTO toDTO(User user) {
        return UserDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .publicKey(user.getPublicKey())
                .online(user.isOnline())
                .build();
    }
}
