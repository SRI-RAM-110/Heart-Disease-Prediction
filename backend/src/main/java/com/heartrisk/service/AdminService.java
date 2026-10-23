package com.heartrisk.service;

import com.heartrisk.dto.AdminStatsResponse;
import com.heartrisk.dto.PredictionResponse;
import com.heartrisk.dto.UserDto;
import com.heartrisk.entity.Prediction;
import com.heartrisk.entity.User;
import com.heartrisk.exception.BadRequestException;
import com.heartrisk.exception.ResourceNotFoundException;
import com.heartrisk.repository.PredictionRepository;
import com.heartrisk.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final PredictionRepository predictionRepository;
    private final FlaskMlClient flaskMlClient;

    public List<UserDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> UserDto.builder()
                        .id(user.getId())
                        .name(user.getName())
                        .email(user.getEmail())
                        .role(user.getRole())
                        .createdAt(user.getCreatedAt())
                        .build())
                .toList();
    }

    public void deleteUser(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if ("ROLE_ADMIN".equals(user.getRole()) && userRepository.findAll().stream().filter(u -> "ROLE_ADMIN".equals(u.getRole())).count() <= 1) {
            throw new BadRequestException("Cannot delete the only remaining administrator account.");
        }

        predictionRepository.deleteByUserId(userId);
        userRepository.delete(user);
    }

    public Page<PredictionResponse> getAllPredictions(Pageable pageable) {
        return predictionRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::mapToResponse);
    }

    public AdminStatsResponse getPlatformStatistics() {
        long totalUsers = userRepository.count();
        long totalPredictions = predictionRepository.count();
        long diseaseCount = predictionRepository.countByPrediction(1);
        long noDiseaseCount = predictionRepository.countByPrediction(0);

        double prevalenceRate = totalPredictions > 0
                ? Math.round(((double) diseaseCount / totalPredictions) * 1000.0) / 10.0
                : 0.0;

        List<PredictionResponse> recent = predictionRepository
                .findAllByOrderByCreatedAtDesc(PageRequest.of(0, 10))
                .getContent().stream()
                .map(this::mapToResponse)
                .toList();

        Map<String, Object> flaskHealth = flaskMlClient.checkHealth();

        return AdminStatsResponse.builder()
                .totalUsers(totalUsers)
                .totalPredictions(totalPredictions)
                .diseasePredictions(diseaseCount)
                .noDiseasePredictions(noDiseaseCount)
                .diseasePrevalenceRate(prevalenceRate)
                .recentPredictions(recent)
                .systemHealth(Map.of(
                        "springBoot", "UP",
                        "database", "CONNECTED",
                        "flaskMlService", flaskHealth.getOrDefault("status", "UNKNOWN"),
                        "modelReady", flaskHealth.getOrDefault("inferenceReady", false)
                ))
                .build();
    }

    private PredictionResponse mapToResponse(Prediction entity) {
        return PredictionResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .patientName(entity.getPatientName())
                .clinicalInputs(entity.getClinicalInputs())
                .prediction(entity.getPrediction())
                .probability(entity.getProbability())
                .label(entity.getLabel())
                .riskLevel(entity.getRiskLevel())
                .modelName(entity.getModelName())
                .modelVersion(entity.getModelVersion())
                .isSaved(entity.getIsSaved())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
