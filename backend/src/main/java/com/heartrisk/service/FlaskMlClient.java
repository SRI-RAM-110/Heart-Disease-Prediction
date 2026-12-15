package com.heartrisk.service;

import com.heartrisk.dto.FlaskPredictRequest;
import com.heartrisk.dto.FlaskPredictResponse;
import com.heartrisk.exception.MlServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;

@Service
public class FlaskMlClient {

    private static final Logger logger = LoggerFactory.getLogger(FlaskMlClient.class);

    private final RestTemplate restTemplate;
    private final String flaskBaseUrl;
    private final long maxFileSizeBytes;

    public FlaskMlClient(
            RestTemplateBuilder builder,
            @Value("${app.flask.url:http://localhost:5000}") String flaskBaseUrl,
            @Value("${app.flask.connect-timeout-ms:5000}") long connectTimeout,
            @Value("${app.flask.read-timeout-ms:10000}") long readTimeout,
            @Value("${app.upload.max-file-size-bytes:12582912}") long maxFileSizeBytes) {
        this.flaskBaseUrl = flaskBaseUrl.endsWith("/") ? flaskBaseUrl.substring(0, flaskBaseUrl.length() - 1) : flaskBaseUrl;
        this.maxFileSizeBytes = maxFileSizeBytes;
        this.restTemplate = builder
                .setConnectTimeout(Duration.ofMillis(connectTimeout))
                .setReadTimeout(Duration.ofMillis(readTimeout))
                .build();
    }

    public FlaskPredictResponse predict(FlaskPredictRequest request) {
        String url = flaskBaseUrl + "/predict";
        logger.info("Invoking ML Inference Service at {}", url);

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<FlaskPredictRequest> entity = new HttpEntity<>(request, headers);
            ResponseEntity<FlaskPredictResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    FlaskPredictResponse.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            } else {
                throw new MlServiceException("ML Service returned unexpected status: " + response.getStatusCode());
            }

        } catch (ResourceAccessException e) {
            logger.error("Unable to connect to ML service at {}: {}", url, e.getMessage());
            throw new MlServiceException("The prediction service is temporarily unavailable. Please verify that the ML inference service is running.", e);
        } catch (RestClientResponseException e) {
            logger.error("ML service returned client/server error {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new MlServiceException("ML service error: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error communicating with ML service: {}", e.getMessage(), e);
            throw new MlServiceException("Unexpected ML service failure.", e);
        }
    }

    public Map<String, Object> checkHealth() {
        String url = flaskBaseUrl + "/health";
        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (Exception e) {
            logger.warn("ML service health check failed at {}: {}", url, e.getMessage());
            return Map.of(
                    "status", "DOWN",
                    "error", e.getMessage()
            );
        }
    }

    public com.heartrisk.dto.ReportExtractionResponse extractReport(org.springframework.web.multipart.MultipartFile file) {
        validateMultipartFile(file, java.util.Set.of(".pdf", ".docx", ".doc", ".jpg", ".jpeg", ".png"),
                "Please select a non-empty medical report file to upload.",
                "Unsupported file format. Supported formats are: PDF, DOCX, DOC, JPG, JPEG, PNG.");
        return forwardMultipartFile(file, "/extract-report", com.heartrisk.dto.ReportExtractionResponse.class,
                "report extraction");
    }

    public com.heartrisk.dto.BulkPredictionResponse bulkPredict(org.springframework.web.multipart.MultipartFile file) {
        validateMultipartFile(file, java.util.Set.of(".csv", ".xlsx", ".xls"),
                "Please select a non-empty CSV or Excel file to upload.",
                "Unsupported file format. Supported formats are: CSV, XLSX, XLS.");
        return forwardMultipartFile(file, "/predict-bulk", com.heartrisk.dto.BulkPredictionResponse.class,
                "bulk prediction");
    }

    private void validateMultipartFile(org.springframework.web.multipart.MultipartFile file,
            java.util.Set<String> allowedExtensions, String emptyMsg, String unsupportedMsg) {
        if (file == null || file.isEmpty()) {
            throw new com.heartrisk.exception.BadRequestException(emptyMsg);
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new com.heartrisk.exception.BadRequestException("Invalid filename.");
        }
        String lowerName = originalFilename.toLowerCase();
        boolean allowed = allowedExtensions.stream().anyMatch(lowerName::endsWith);
        if (!allowed) {
            throw new com.heartrisk.exception.BadRequestException(unsupportedMsg);
        }
        if (file.getSize() > maxFileSizeBytes) {
            long maxMb = Math.max(1L, maxFileSizeBytes / (1024L * 1024L));
            throw new com.heartrisk.exception.BadRequestException(
                    "Uploaded file exceeds maximum limit of " + maxMb + " MB.");
        }
    }

    private <T> T forwardMultipartFile(org.springframework.web.multipart.MultipartFile file,
            String path, Class<T> responseType, String operationLabel) {
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload";
        String url = flaskBaseUrl + path;
        logger.info("Invoking ML {} service at {} for file '{}' ({} bytes)", operationLabel, url, originalFilename, file.getSize());

        try {
            final String safeFilename = originalFilename;
            org.springframework.core.io.ByteArrayResource resource = new org.springframework.core.io.ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return safeFilename;
                }
            };

            org.springframework.util.MultiValueMap<String, Object> body = new org.springframework.util.LinkedMultiValueMap<>();
            body.add("file", resource);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            HttpEntity<org.springframework.util.MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);
            ResponseEntity<T> response = restTemplate.exchange(url, HttpMethod.POST, requestEntity, responseType);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            }
            throw new MlServiceException("ML " + operationLabel + " service returned unexpected status: " + response.getStatusCode());

        } catch (ResourceAccessException e) {
            logger.error("Unable to connect to ML {} service at {}: {}", operationLabel, url, e.getMessage());
            throw new MlServiceException("The ML " + operationLabel + " service is temporarily unavailable. Please verify the ML service is running.", e);
        } catch (RestClientResponseException e) {
            logger.error("ML {} service error {}: {}", operationLabel, e.getStatusCode(), e.getResponseBodyAsString());
            String errorMsg = "Processing failed: " + e.getMessage();
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(e.getResponseBodyAsString());
                if (root.has("message")) {
                    errorMsg = root.get("message").asText();
                } else if (root.has("error")) {
                    errorMsg = root.get("error").asText();
                }
            } catch (Exception ignored) {}
            throw new com.heartrisk.exception.BadRequestException(errorMsg);
        } catch (com.heartrisk.exception.BadRequestException e) {
            throw e;
        } catch (Exception e) {
            logger.error("Unexpected error in ML {}: {}", operationLabel, e.getMessage(), e);
            throw new MlServiceException("Failed to process uploaded file.", e);
        }
    }
}
