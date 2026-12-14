package com.heartrisk.controller;

import com.heartrisk.dto.AdminStatsResponse;
import com.heartrisk.dto.PredictionResponse;
import com.heartrisk.dto.UserDto;
import com.heartrisk.service.AdminService;
import com.heartrisk.service.FlaskMlClient;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "patientName", "probability", "prediction", "riskLevel"
    );

    private final AdminService adminService;
    private final FlaskMlClient flaskMlClient;

    @GetMapping("/users")
    public ResponseEntity<List<UserDto>> getAllUsers() {
        return ResponseEntity.ok(adminService.getAllUsers());
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Map<String, String>> deleteUser(@PathVariable String id) {
        adminService.deleteUser(id);
        return ResponseEntity.ok(Map.of("message", "User and associated predictions deleted successfully."));
    }

    @GetMapping("/predictions")
    public ResponseEntity<Page<PredictionResponse>> getAllPredictions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new com.heartrisk.exception.BadRequestException("Unsupported sort field: " + sortBy);
        }

        int boundedSize = Math.min(Math.max(size, 1), 100);
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(Math.max(page, 0), boundedSize, sort);

        return ResponseEntity.ok(adminService.getAllPredictions(pageable));
    }

    @GetMapping("/statistics")
    public ResponseEntity<AdminStatsResponse> getStatistics() {
        return ResponseEntity.ok(adminService.getPlatformStatistics());
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> getSystemHealth() {
        Map<String, Object> flaskHealth = flaskMlClient.checkHealth();
        return ResponseEntity.ok(Map.of(
                "springBoot", "UP",
                "database", "CONNECTED",
                "flaskMlService", flaskHealth,
                "timestamp", System.currentTimeMillis()
        ));
    }
}
