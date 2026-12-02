package com.syllect.intelligence.application;

import com.syllect.intelligence.infrastructure.persistence.UserEntity;
import com.syllect.intelligence.infrastructure.persistence.UserRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserEntity register(String email, String displayName, String rawPassword) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }
        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                normalizedEmail,
                displayName.trim(),
                passwordEncoder.encode(rawPassword)
        );
        return userRepository.save(user);
    }
}
