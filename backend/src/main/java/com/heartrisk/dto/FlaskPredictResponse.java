package com.heartrisk.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlaskPredictResponse {
    private Integer prediction;
    private String label;
    private Double probability;
    private String riskLevel;
    private String model;
    private String modelVersion;
    private List<Map<String, Object>> featureImportance;
    private String error;
    private String message;
    private List<String> details;
}
