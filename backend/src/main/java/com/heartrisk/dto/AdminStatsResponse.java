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
public class AdminStatsResponse {
    private long totalUsers;
    private long totalPredictions;
    private long diseasePredictions;
    private long noDiseasePredictions;
    private double diseasePrevalenceRate;
    private List<PredictionResponse> recentPredictions;
    private Map<String, Object> systemHealth;
}
