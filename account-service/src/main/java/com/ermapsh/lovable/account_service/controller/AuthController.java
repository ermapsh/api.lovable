package com.ermapsh.lovable.account_service.controller;

import com.ermapsh.lovable.account_service.dto.auth.AuthResponse;
import com.ermapsh.lovable.account_service.dto.auth.LoginRequest;
import com.ermapsh.lovable.account_service.dto.auth.SignupRequest;
import com.ermapsh.lovable.account_service.service.AuthService;
import com.ermapsh.lovable.common_lib.dto.res.ApiResponse;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class AuthController {

    AuthService authService;

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<AuthResponse>> signup(
            @RequestBody SignupRequest request) {

        return ApiResponse.created(
                "Account created successfully",
                authService.signup(request)
        );
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @RequestBody LoginRequest request) {

        return ApiResponse.ok(
                "Login successful",
                authService.login(request)
        );
    }
}