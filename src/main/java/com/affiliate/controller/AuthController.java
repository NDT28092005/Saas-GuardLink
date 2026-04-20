package com.affiliate.controller;

import com.affiliate.dto.ApiResponse;
import com.affiliate.dto.auth.AuthRequest;
import com.affiliate.dto.auth.AuthResponse;
import com.affiliate.dto.auth.RegisterRequest;
import com.affiliate.model.User;
import com.affiliate.repository.UserRepository;
import com.affiliate.security.JwtTokenProvider;
import com.affiliate.security.UserDetailsImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder encoder;
    private final JwtTokenProvider jwtUtils;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@RequestBody AuthRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.getEmail(), loginRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateToken(authentication);

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();     

        return ResponseEntity.ok(ApiResponse.ok("Đăng nhập thành công", new AuthResponse(jwt,
                userDetails.getId(),
                userDetails.getUsername(),
                userDetails.getAuthorities().stream().findFirst().get().getAuthority(),
                userDetails.isHasOnboarded())));
    }

    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest signUpRequest) {
        if (userRepository.existsByEmail(signUpRequest.getEmail())) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Error: Email is already in use!"));
        }

        // Tạo tài khoản mới
        User user = User.builder()
                .email(signUpRequest.getEmail())
                .password(encoder.encode(signUpRequest.getPassword()))
                .build();

        userRepository.save(user);

        // Phát sự kiện để tạo demo data bất đồng bộ
        eventPublisher.publishEvent(new com.affiliate.event.UserRegisteredEvent(this, user));

        return ResponseEntity.ok(ApiResponse.ok("Đăng ký thành công", null));
    }
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser() {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userRepository.findById(userDetails.getId()).orElseThrow();
        return ResponseEntity.ok(ApiResponse.ok("Profile", java.util.Map.of(
            "id", user.getId(),
            "email", user.getEmail(),
            "hasOnboarded", user.isHasOnboarded()
        )));
    }
}
