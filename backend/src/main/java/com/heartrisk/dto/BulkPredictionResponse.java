package com.heartrisk.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BulkPredictionResponse {

    private String status;
    private String filename;
    private Integer totalRows;
    private Integer successCount;
    private Integer errorCount;
    private Integer highRiskCount;
    private Integer lowRiskCount;
    private String modelName;
    private String modelVersion;
    private List<BulkRowResult> results;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BulkRowResult {
        private Integer rowNumber;
        private String patientName;
        private String status;
        private Integer prediction;
        private Double probability;
        private String label;
        private String riskLevel;
        private List<String> errors;
        private Map<String, Object> inputs;
    }
}
