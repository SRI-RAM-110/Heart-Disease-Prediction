package com.heartrisk.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "predictions")
public class Prediction {

    @Id
    private String id;

    @Indexed
    private String userId; // null for guest predictions that haven't been saved

    private String patientName;

    private ClinicalInputs clinicalInputs;

    private Integer prediction; // 0 = No Disease, 1 = Heart Disease

    private Double probability; // 0.0 to 1.0

    private String label; // "Heart Disease Detected" or "No Heart Disease Detected"

    private String riskLevel; // "High Risk" or "Low Risk"

    private String modelName; // "Gradient Boosting"

    private String modelVersion; // "1.0"

    private Boolean isSaved; // whether saved to user account

    @CreatedDate
    @Indexed
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
