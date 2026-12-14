package com.heartrisk.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.heartrisk.entity.ClinicalInputs;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PredictionResponse {
    private String id;
    private String userId;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String guestAccessToken;
    private String patientName;
    private ClinicalInputs clinicalInputs;
    private Integer prediction;
    private Double probability;
    private String label;
    private String riskLevel;
    private String modelName;
    private String modelVersion;
    private Boolean isSaved;
    private Instant createdAt;
    private String sourceType;
    private String sourceFilename;
    private String extractionWarnings;
    private List<Map<String, Object>> featureImportance;
    private String disclaimer;
}
