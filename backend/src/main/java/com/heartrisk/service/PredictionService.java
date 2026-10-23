package com.heartrisk.service;

import com.heartrisk.dto.FlaskPredictRequest;
import com.heartrisk.dto.FlaskPredictResponse;
import com.heartrisk.dto.PredictionRequest;
import com.heartrisk.dto.PredictionResponse;
import com.heartrisk.entity.ClinicalInputs;
import com.heartrisk.entity.Prediction;
import com.heartrisk.exception.ResourceNotFoundException;
import com.heartrisk.exception.UnauthorizedException;
import com.heartrisk.repository.PredictionRepository;
import com.heartrisk.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PredictionService {

    private static final Logger logger = LoggerFactory.getLogger(PredictionService.class);

    private static final String MEDICAL_DISCLAIMER =
            "This system provides an ML-based heart disease risk prediction for educational and decision-support purposes. " +
            "It is not a medical diagnosis and should not replace professional medical evaluation.";

    private final PredictionRepository predictionRepository;
    private final FlaskMlClient flaskMlClient;

    @Value("${app.model.name:Gradient Boosting}")
    private String configuredModelName;

    @Value("${app.model.version:1.0}")
    private String configuredModelVersion;

    public PredictionResponse predict(PredictionRequest request) {
        logger.info("Processing prediction request for patient: {}", request.getPatientName());

        // 1. Build request for Flask ML service
        FlaskPredictRequest flaskRequest = FlaskPredictRequest.builder()
                .age(request.getAge())
                .sex(request.getSex())
                .cp(request.getCp())
                .trestbps(request.getTrestbps())
                .chol(request.getChol())
                .fbs(request.getFbs())
                .restecg(request.getRestecg())
                .thalach(request.getThalach())
                .exang(request.getExang())
                .oldpeak(request.getOldpeak())
                .slope(request.getSlope())
                .ca(request.getCa())
                .thal(request.getThal())
                .build();

        // 2. Invoke Flask ML service
        FlaskPredictResponse flaskResponse = flaskMlClient.predict(flaskRequest);

        // 3. Extract clinical inputs
        ClinicalInputs clinicalInputs = ClinicalInputs.builder()
                .age(request.getAge())
                .sex(request.getSex())
                .cp(request.getCp())
                .trestbps(request.getTrestbps())
                .chol(request.getChol())
                .fbs(request.getFbs())
                .restecg(request.getRestecg())
                .thalach(request.getThalach())
                .exang(request.getExang())
                .oldpeak(request.getOldpeak())
                .slope(request.getSlope())
                .ca(request.getCa())
                .thal(request.getThal())
                .build();

        // 4. Determine user context
        Optional<String> currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAuthenticated = currentUserId.isPresent();
        boolean shouldSave = Boolean.TRUE.equals(request.getSaveToHistory()) || isAuthenticated;

        // 5. Persist prediction entity
        Prediction prediction = Prediction.builder()
                .userId(isAuthenticated ? currentUserId.get() : null)
                .patientName(request.getPatientName().trim())
                .clinicalInputs(clinicalInputs)
                .prediction(flaskResponse.getPrediction())
                .probability(flaskResponse.getProbability())
                .label(flaskResponse.getLabel())
                .riskLevel(flaskResponse.getRiskLevel())
                .modelName(flaskResponse.getModel() != null ? flaskResponse.getModel() : configuredModelName)
                .modelVersion(flaskResponse.getModelVersion() != null ? flaskResponse.getModelVersion() : configuredModelVersion)
                .isSaved(shouldSave && isAuthenticated)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        Prediction savedPrediction = predictionRepository.save(prediction);
        logger.info("Prediction generated and saved: id={}, label={}, proba={}, isSaved={}",
                savedPrediction.getId(), savedPrediction.getLabel(), savedPrediction.getProbability(), savedPrediction.getIsSaved());

        return mapToResponse(savedPrediction, flaskResponse);
    }

    public Page<PredictionResponse> getUserPredictions(
            String userId, String search, String riskLevel, Pageable pageable) {

        Page<Prediction> page;
        boolean hasSearch = search != null && !search.trim().isEmpty();
        boolean hasRisk = riskLevel != null && !riskLevel.trim().isEmpty() && !riskLevel.equalsIgnoreCase("ALL");

        if (hasSearch && hasRisk) {
            page = predictionRepository.findByUserIdAndPatientNameContainingIgnoreCaseAndRiskLevelOrderByCreatedAtDesc(
                    userId, search.trim(), riskLevel.trim(), pageable
            );
        } else if (hasSearch) {
            page = predictionRepository.findByUserIdAndPatientNameContainingIgnoreCaseOrderByCreatedAtDesc(
                    userId, search.trim(), pageable
            );
        } else if (hasRisk) {
            page = predictionRepository.findByUserIdAndRiskLevelOrderByCreatedAtDesc(
                    userId, riskLevel.trim(), pageable
            );
        } else {
            page = predictionRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }

        return page.map(this::mapToResponse);
    }

    public PredictionResponse getPredictionById(String id, String currentUserId, boolean isAdmin) {
        Prediction prediction = predictionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prediction not found with id: " + id));

        // Security check: guest predictions (userId == null) or owner or admin can access
        if (prediction.getUserId() != null && !prediction.getUserId().equals(currentUserId) && !isAdmin) {
            throw new UnauthorizedException("You do not have permission to view this prediction record.");
        }

        return mapToResponse(prediction);
    }

    public PredictionResponse savePredictionToAccount(String id, String userId) {
        Prediction prediction = predictionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prediction not found with id: " + id));

        if (prediction.getUserId() != null && !prediction.getUserId().equals(userId)) {
            throw new UnauthorizedException("Cannot claim a prediction belonging to another account.");
        }

        prediction.setUserId(userId);
        prediction.setIsSaved(true);
        prediction.setUpdatedAt(Instant.now());

        Prediction updated = predictionRepository.save(prediction);
        logger.info("Prediction id={} claimed/saved to user account id={}", id, userId);
        return mapToResponse(updated);
    }

    public void deletePrediction(String id, String currentUserId, boolean isAdmin) {
        Prediction prediction = predictionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prediction not found with id: " + id));

        if (!isAdmin && (prediction.getUserId() == null || !prediction.getUserId().equals(currentUserId))) {
            throw new UnauthorizedException("You do not have permission to delete this prediction record.");
        }

        predictionRepository.delete(prediction);
        logger.info("Deleted prediction id={}", id);
    }

    public Map<String, Object> getUserDashboardStats(String userId) {
        long total = predictionRepository.countByUserId(userId);
        long diseaseCount = predictionRepository.countByUserIdAndPrediction(userId, 1);
        long noDiseaseCount = predictionRepository.countByUserIdAndPrediction(userId, 0);

        return Map.of(
                "totalPredictions", total,
                "diseasePredictions", diseaseCount,
                "noDiseasePredictions", noDiseaseCount,
                "diseasePrevalenceRate", total > 0 ? Math.round(((double) diseaseCount / total) * 1000.0) / 10.0 : 0.0
        );
    }

    public Prediction getPredictionEntityById(String id) {
        return predictionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prediction not found with id: " + id));
    }

    private PredictionResponse mapToResponse(Prediction entity) {
        return mapToResponse(entity, null);
    }

    private PredictionResponse mapToResponse(Prediction entity, FlaskPredictResponse flaskResponse) {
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
                .featureImportance(flaskResponse != null ? flaskResponse.getFeatureImportance() : Collections.emptyList())
                .disclaimer(MEDICAL_DISCLAIMER)
                .build();
    }
}
