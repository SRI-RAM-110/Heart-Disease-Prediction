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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PredictionService {

    private static final Logger logger = LoggerFactory.getLogger(PredictionService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public static final String MEDICAL_DISCLAIMER = "This system provides an ML-based heart disease risk prediction for educational and decision-support purposes. "
            +
            "It is not a medical diagnosis and should not replace professional medical evaluation.";

    private final PredictionRepository predictionRepository;
    private final FlaskMlClient flaskMlClient;

    @Value("${app.model.name:Gradient Boosting}")
    private String configuredModelName;

    @Value("${app.model.version:1.0}")
    private String configuredModelVersion;

    public PredictionResponse predict(PredictionRequest request) {
        logger.info("Processing prediction request for patient: {}", request.getPatientName());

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

        FlaskPredictResponse flaskResponse = flaskMlClient.predict(flaskRequest);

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

        Optional<String> currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAuthenticated = currentUserId.isPresent();
        boolean shouldSave = Boolean.TRUE.equals(request.getSaveToHistory()) || isAuthenticated;

        Instant expiresAt = isAuthenticated ? null : Instant.now().plus(24, java.time.temporal.ChronoUnit.HOURS);

        String rawGuestToken = null;
        String guestTokenHash = null;
        if (!isAuthenticated) {
            rawGuestToken = generateGuestToken();
            guestTokenHash = sha256Hex(rawGuestToken);
        }

        List<Map<String, Object>> featureImportance = flaskResponse.getFeatureImportance() != null
                ? flaskResponse.getFeatureImportance()
                : Collections.emptyList();

        Prediction prediction = Prediction.builder()
                .userId(isAuthenticated ? currentUserId.get() : null)
                .guestAccessTokenHash(guestTokenHash)
                .patientName(request.getPatientName().trim())
                .clinicalInputs(clinicalInputs)
                .prediction(flaskResponse.getPrediction())
                .probability(flaskResponse.getProbability())
                .label(flaskResponse.getLabel())
                .riskLevel(flaskResponse.getRiskLevel())
                .modelName(flaskResponse.getModel() != null ? flaskResponse.getModel() : configuredModelName)
                .modelVersion(flaskResponse.getModelVersion() != null ? flaskResponse.getModelVersion()
                        : configuredModelVersion)
                .isSaved(shouldSave && isAuthenticated)
                .sourceType(request.getSourceType() != null ? request.getSourceType() : "MANUAL")
                .sourceFilename(request.getSourceFilename())
                .extractionWarnings(request.getExtractionWarnings())
                .extractionMetadata(request.getExtractionMetadata())
                .featureImportance(featureImportance)
                .expiresAt(expiresAt)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        Prediction savedPrediction = predictionRepository.save(prediction);
        logger.info("Prediction generated and saved: id={}, label={}, proba={}, isSaved={}, sourceType={}",
                savedPrediction.getId(), savedPrediction.getLabel(), savedPrediction.getProbability(),
                savedPrediction.getIsSaved(), savedPrediction.getSourceType());

        return mapToResponse(savedPrediction, flaskResponse, rawGuestToken);
    }

    public Page<PredictionResponse> getUserPredictions(
            String userId, String search, String riskLevel, Pageable pageable) {

        Page<Prediction> page;
        boolean hasSearch = search != null && !search.trim().isEmpty();
        boolean hasRisk = riskLevel != null && !riskLevel.trim().isEmpty() && !riskLevel.equalsIgnoreCase("ALL");

        if (hasSearch && hasRisk) {
            page = predictionRepository.findByUserIdAndPatientNameContainingIgnoreCaseAndRiskLevel(
                    userId, search.trim(), riskLevel.trim(), pageable);
        } else if (hasSearch) {
            page = predictionRepository.findByUserIdAndPatientNameContainingIgnoreCase(
                    userId, search.trim(), pageable);
        } else if (hasRisk) {
            page = predictionRepository.findByUserIdAndRiskLevel(
                    userId, riskLevel.trim(), pageable);
        } else {
            page = predictionRepository.findByUserId(userId, pageable);
        }

        return page.map(this::mapToResponse);
    }

    public PredictionResponse getPredictionById(String id, String currentUserId, boolean isAdmin) {
        return getPredictionById(id, currentUserId, isAdmin, null);
    }

    public PredictionResponse getPredictionById(String id, String currentUserId, boolean isAdmin, String guestToken) {
        Prediction prediction = getPredictionEntityById(id, currentUserId, isAdmin, guestToken);
        return mapToResponse(prediction);
    }

    public PredictionResponse savePredictionToAccount(String id, String userId, String guestToken) {
        Prediction prediction = predictionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prediction not found with id: " + id));

        if (prediction.getUserId() != null && !prediction.getUserId().equals(userId)) {
            throw new UnauthorizedException("Cannot claim a prediction belonging to another account.");
        }

        if (prediction.getUserId() == null) {
            verifyGuestToken(prediction, guestToken);
        }

        prediction.setUserId(userId);
        prediction.setGuestAccessTokenHash(null);
        prediction.setIsSaved(true);
        prediction.setExpiresAt(null);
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
                "diseasePrevalenceRate", total > 0 ? Math.round(((double) diseaseCount / total) * 1000.0) / 10.0 : 0.0);
    }

    public Prediction getPredictionEntityById(String id, String currentUserId, boolean isAdmin) {
        return getPredictionEntityById(id, currentUserId, isAdmin, null);
    }

    public Prediction getPredictionEntityById(String id, String currentUserId, boolean isAdmin, String guestToken) {
        Prediction prediction = predictionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prediction not found with id: " + id));

        if (prediction.getUserId() != null) {
            if (currentUserId == null || (!prediction.getUserId().equals(currentUserId) && !isAdmin)) {
                throw new UnauthorizedException("You do not have permission to access this prediction record.");
            }
        } else if (!isAdmin) {
            verifyGuestToken(prediction, guestToken);
        }

        return prediction;
    }

    private void verifyGuestToken(Prediction prediction, String guestToken) {
        if (prediction.getGuestAccessTokenHash() == null || guestToken == null || guestToken.isBlank()) {
            throw new UnauthorizedException(
                    "A valid guest access token is required to access this temporary prediction.");
        }
        String providedHash = sha256Hex(guestToken.trim());
        boolean matches = MessageDigest.isEqual(
                providedHash.getBytes(StandardCharsets.UTF_8),
                prediction.getGuestAccessTokenHash().getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            throw new UnauthorizedException("Invalid guest access token for this prediction record.");
        }
    }

    private String generateGuestToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(2 * hash.length);
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1)
                    hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private PredictionResponse mapToResponse(Prediction entity) {
        return mapToResponse(entity, null, null);
    }

    private PredictionResponse mapToResponse(Prediction entity, FlaskPredictResponse flaskResponse,
            String rawGuestToken) {
        List<Map<String, Object>> importance = Collections.emptyList();
        if (flaskResponse != null && flaskResponse.getFeatureImportance() != null) {
            importance = flaskResponse.getFeatureImportance();
        } else if (entity.getFeatureImportance() != null) {
            importance = entity.getFeatureImportance();
        }

        return PredictionResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .guestAccessToken(rawGuestToken)
                .patientName(entity.getPatientName())
                .clinicalInputs(entity.getClinicalInputs())
                .prediction(entity.getPrediction())
                .probability(entity.getProbability())
                .label(entity.getLabel())
                .riskLevel(entity.getRiskLevel())
                .modelName(entity.getModelName())
                .modelVersion(entity.getModelVersion())
                .isSaved(entity.getIsSaved())
                .sourceType(entity.getSourceType() != null ? entity.getSourceType() : "MANUAL")
                .sourceFilename(entity.getSourceFilename())
                .extractionWarnings(entity.getExtractionWarnings())
                .createdAt(entity.getCreatedAt())
                .featureImportance(importance)
                .disclaimer(MEDICAL_DISCLAIMER)
                .build();
    }

    public com.heartrisk.dto.ReportExtractionResponse extractMedicalReport(
            org.springframework.web.multipart.MultipartFile file) {
        return flaskMlClient.extractReport(file);
    }
}
