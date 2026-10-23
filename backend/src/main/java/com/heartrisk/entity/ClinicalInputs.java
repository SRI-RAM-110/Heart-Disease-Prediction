package com.heartrisk.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClinicalInputs {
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
