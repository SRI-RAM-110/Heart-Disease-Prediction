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

    public FlaskMlClient(
            RestTemplateBuilder builder,
            @Value("${app.flask.url:http://localhost:5000}") String flaskBaseUrl,
            @Value("${app.flask.connect-timeout-ms:5000}") long connectTimeout,
            @Value("${app.flask.read-timeout-ms:10000}") long readTimeout) {
        this.flaskBaseUrl = flaskBaseUrl.endsWith("/") ? flaskBaseUrl.substring(0, flaskBaseUrl.length() - 1) : flaskBaseUrl;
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

    public Map<String, Object> getModelInfo() {
        String url = flaskBaseUrl + "/model-info";
        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (Exception e) {
            logger.warn("Failed to fetch model info from {}: {}", url, e.getMessage());
            return Map.of("error", e.getMessage());
        }
    }
}
