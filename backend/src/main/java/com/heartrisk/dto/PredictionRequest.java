package com.heartrisk.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PredictionRequest {

    @NotBlank(message = "Patient name is required")
    @Size(min = 2, max = 100, message = "Patient name must be between 2 and 100 characters")
    private String patientName;

    @NotNull(message = "Age is required")
    @Min(value = 1, message = "Age must be at least 1")
    @Max(value = 120, message = "Age cannot exceed 120")
    private Double age;

    @NotNull(message = "Sex is required")
    @Min(value = 0, message = "Sex must be 0 (Female) or 1 (Male)")
    @Max(value = 1, message = "Sex must be 0 (Female) or 1 (Male)")
    private Integer sex;

    @NotNull(message = "Chest pain type (cp) is required")
    @Min(value = 1, message = "Chest pain type must be between 1 and 4")
    @Max(value = 4, message = "Chest pain type must be between 1 and 4")
    private Integer cp;

    @NotNull(message = "Resting blood pressure (trestbps) is required")
    @Min(value = 50, message = "Resting BP must be at least 50 mm Hg")
    @Max(value = 300, message = "Resting BP cannot exceed 300 mm Hg")
    private Double trestbps;

    @NotNull(message = "Serum cholesterol (chol) is required")
    @Min(value = 50, message = "Cholesterol must be at least 50 mg/dl")
    @Max(value = 700, message = "Cholesterol cannot exceed 700 mg/dl")
    private Double chol;

    @NotNull(message = "Fasting blood sugar (fbs) is required")
    @Min(value = 0, message = "Fasting blood sugar must be 0 or 1")
    @Max(value = 1, message = "Fasting blood sugar must be 0 or 1")
    private Integer fbs;

    @NotNull(message = "Resting ECG (restecg) is required")
    @Min(value = 0, message = "Resting ECG must be between 0 and 2")
    @Max(value = 2, message = "Resting ECG must be between 0 and 2")
    private Integer restecg;

    @NotNull(message = "Max heart rate (thalach) is required")
    @Min(value = 40, message = "Max heart rate must be at least 40 bpm")
    @Max(value = 260, message = "Max heart rate cannot exceed 260 bpm")
    private Double thalach;

    @NotNull(message = "Exercise-induced angina (exang) is required")
    @Min(value = 0, message = "Exercise angina must be 0 (No) or 1 (Yes)")
    @Max(value = 1, message = "Exercise angina must be 0 (No) or 1 (Yes)")
    private Integer exang;

    @NotNull(message = "ST depression (oldpeak) is required")
    @DecimalMin(value = "0.0", message = "Oldpeak cannot be negative")
    @DecimalMax(value = "12.0", message = "Oldpeak cannot exceed 12.0")
    private Double oldpeak;

    @NotNull(message = "Slope of peak exercise ST is required")
    @Min(value = 1, message = "Slope must be between 1 and 3")
    @Max(value = 3, message = "Slope must be between 1 and 3")
    private Integer slope;

    @NotBlank(message = "Major vessels colored by fluoroscopy (ca) is required")
    @Pattern(regexp = "^(0|1|2|3|\\?|-1)$", message = "ca must be 0, 1, 2, 3, or '?'")
    private String ca;

    @NotBlank(message = "Thallium scan defect (thal) is required")
    @Pattern(regexp = "^(3|6|7|\\?|-1)$", message = "thal must be 3 (Normal), 6 (Fixed Defect), 7 (Reversible Defect), or '?'")
    private String thal;

    private Boolean saveToHistory;

    private String sourceType; // "MANUAL" or "MEDICAL_REPORT"

    private String sourceFilename; // original uploaded file name if any

    private String extractionWarnings; // extraction notes or unmapped fields

    private java.util.Map<String, java.util.Map<String, Object>> extractionMetadata; // per-field raw, status, confidence, manualEdit
}
