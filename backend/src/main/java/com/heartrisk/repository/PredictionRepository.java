package com.heartrisk.repository;

import com.heartrisk.entity.Prediction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PredictionRepository extends MongoRepository<Prediction, String> {

    List<Prediction> findByUserIdOrderByCreatedAtDesc(String userId);

    Page<Prediction> findByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);

    Page<Prediction> findByUserIdAndPatientNameContainingIgnoreCaseOrderByCreatedAtDesc(
            String userId, String patientName, Pageable pageable
    );

    Page<Prediction> findByUserIdAndRiskLevelOrderByCreatedAtDesc(
            String userId, String riskLevel, Pageable pageable
    );

    Page<Prediction> findByUserIdAndPatientNameContainingIgnoreCaseAndRiskLevelOrderByCreatedAtDesc(
            String userId, String patientName, String riskLevel, Pageable pageable
    );

    long countByUserId(String userId);

    long countByUserIdAndPrediction(String userId, Integer prediction);

    long countByPrediction(Integer prediction);

    Page<Prediction> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<Prediction> findByPatientNameContainingIgnoreCaseOrderByCreatedAtDesc(
            String patientName, Pageable pageable
    );

    void deleteByUserId(String userId);
}
