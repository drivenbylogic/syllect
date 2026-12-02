package com.syllect.intelligence.api;

import com.syllect.intelligence.api.dto.AuthDtos.LoginRequest;
import com.syllect.intelligence.api.dto.AuthDtos.RegisterRequest;
import com.syllect.intelligence.api.dto.AuthDtos.UserResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.application.AuthService;
import com.syllect.intelligence.infrastructure.persistence.UserEntity;
import com.syllect.intelligence.infrastructure.persistence.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final UserRepository userRepository;

    public AuthController(
            AuthService authService,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            UserRepository userRepository) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        UserEntity user = authService.register(request.email(), request.displayName(), request.password());
        authenticateSession(user.getEmail(), request.password(), httpRequest, httpResponse);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getCreatedAt()));
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        Authentication auth = authenticateSession(request.email().trim(), request.password(), httpRequest, httpResponse);
        SyllectUserPrincipal principal = (SyllectUserPrincipal) auth.getPrincipal();
        UserEntity user = userRepository.findById(principal.getId()).orElseThrow();
        return ResponseEntity.ok(
                new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getCreatedAt()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response, Authentication auth) {
        new SecurityContextLogoutHandler().logout(request, response, auth);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal SyllectUserPrincipal principal) {
        UserEntity user = userRepository.findById(principal.getId()).orElseThrow();
        return ResponseEntity.ok(
                new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getCreatedAt()));
    }

    private Authentication authenticateSession(
            String email, String rawPassword, HttpServletRequest request, HttpServletResponse response) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, rawPassword));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return auth;
    }
}
