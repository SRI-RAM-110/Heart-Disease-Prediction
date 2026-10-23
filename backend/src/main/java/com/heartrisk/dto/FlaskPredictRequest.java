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
public class FlaskPredictRequest {
    private Double age;
    private Integer sex;
    private Integer cp;
    private Double trestbps;
    private Double chol;
    private Integer fbs;
    private Integer restecg;
    private Double thalach;
    private Integer exang;
    private Double oldpeak;
    private Integer slope;
    private String ca;
    private String thal;
}
