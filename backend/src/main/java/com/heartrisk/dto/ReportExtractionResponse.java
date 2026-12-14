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
public class ReportExtractionResponse {
    private String status;
    private String filename;
    private Long fileSizeBytes;
    private Map<String, Object> extractedValues;
    private Map<String, Object> fieldMetadata;
    private List<String> missingFields;
    private Double completionRate;
    private Boolean isReadyForInference;
    private List<String> warnings;
    private String error;
    private String message;
}
