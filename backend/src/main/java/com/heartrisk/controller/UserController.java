package com.heartrisk.controller;

import com.heartrisk.dto.UserDto;
import com.heartrisk.security.SecurityUtils;
import com.heartrisk.service.PredictionService;
import com.heartrisk.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final PredictionService predictionService;

    @GetMapping("/me")
    public ResponseEntity<UserDto> getCurrentUser() {
        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new com.heartrisk.exception.UnauthorizedException("Authentication required"));
        UserDto userDto = userService.getUserProfile(currentUserId);
        return ResponseEntity.ok(userDto);
    }

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboardStats() {
        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new com.heartrisk.exception.UnauthorizedException("Authentication required"));
        Map<String, Object> stats = predictionService.getUserDashboardStats(currentUserId);
        return ResponseEntity.ok(stats);
    }
}
