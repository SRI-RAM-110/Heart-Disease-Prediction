package com.heartrisk.controller;

import com.heartrisk.service.FlaskMlClient;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final MongoTemplate mongoTemplate;
    private final FlaskMlClient flaskMlClient;

    @GetMapping
    public ResponseEntity<Map<String, Object>> checkHealth() {
        Map<String, Object> response = new HashMap<>();
        Map<String, Object> components = new HashMap<>();

        // 1. Spring Boot Status
        components.put("springBoot", Map.of(
                "status", "UP",
                "version", "3.3.4"
        ));

        // 2. MongoDB Status
        boolean mongoUp = false;
        try {
            mongoTemplate.executeCommand("{ ping: 1 }");
            mongoUp = true;
            components.put("mongoDb", Map.of(
                    "status", "CONNECTED"
            ));
        } catch (Exception e) {
            components.put("mongoDb", Map.of(
                    "status", "DISCONNECTED",
                    "error", e.getMessage()
            ));
        }

        // 3. Flask ML Service Status
        Map<String, Object> flaskHealth = flaskMlClient.checkHealth();
        components.put("flaskMlService", flaskHealth);

        boolean flaskUp = "UP".equalsIgnoreCase((String) flaskHealth.get("status"));
        boolean modelReady = Boolean.TRUE.equals(flaskHealth.get("inferenceReady"));

        String overallStatus = (mongoUp && flaskUp && modelReady) ? "UP" : "DEGRADED";

        response.put("status", overallStatus);
        response.put("timestamp", Instant.now().toString());
        response.put("components", components);

        return ResponseEntity.ok(response);
    }
}
