package com.heartrisk.repository;

import com.heartrisk.entity.Prediction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PredictionRepository extends MongoRepository<Prediction, String> {

    Page<Prediction> findByUserId(String userId, Pageable pageable);

    Page<Prediction> findByUserIdAndPatientNameContainingIgnoreCase(
            String userId, String patientName, Pageable pageable
    );

    Page<Prediction> findByUserIdAndRiskLevel(
            String userId, String riskLevel, Pageable pageable
    );

    Page<Prediction> findByUserIdAndPatientNameContainingIgnoreCaseAndRiskLevel(
            String userId, String patientName, String riskLevel, Pageable pageable
    );

    long countByUserId(String userId);

    long countByUserIdAndPrediction(String userId, Integer prediction);

    long countByPrediction(Integer prediction);

    void deleteByUserId(String userId);
}
