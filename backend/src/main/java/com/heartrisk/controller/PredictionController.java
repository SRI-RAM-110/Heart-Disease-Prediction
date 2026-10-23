package com.heartrisk.controller;

import com.heartrisk.dto.PredictionRequest;
import com.heartrisk.dto.PredictionResponse;
import com.heartrisk.entity.Prediction;
import com.heartrisk.security.SecurityUtils;
import com.heartrisk.service.PdfReportService;
import com.heartrisk.service.PredictionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionService predictionService;
    private final PdfReportService pdfReportService;

    @PostMapping
    public ResponseEntity<PredictionResponse> createPrediction(@Valid @RequestBody PredictionRequest request) {
        PredictionResponse response = predictionService.predict(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<Page<PredictionResponse>> getUserPredictions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new RuntimeException("Unauthorized request"));

        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        Page<PredictionResponse> predictions = predictionService.getUserPredictions(currentUserId, search, riskLevel, pageable);
        return ResponseEntity.ok(predictions);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PredictionResponse> getPredictionById(@PathVariable String id) {
        String currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        boolean isAdmin = SecurityUtils.isAdmin();

        PredictionResponse response = predictionService.getPredictionById(id, currentUserId, isAdmin);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/save")
    public ResponseEntity<PredictionResponse> savePredictionToAccount(@PathVariable String id) {
        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new RuntimeException("Authentication required to save prediction to account"));

        PredictionResponse response = predictionService.savePredictionToAccount(id, currentUserId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deletePrediction(@PathVariable String id) {
        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new RuntimeException("Authentication required to delete prediction"));
        boolean isAdmin = SecurityUtils.isAdmin();

        predictionService.deletePrediction(id, currentUserId, isAdmin);
        return ResponseEntity.ok(Map.of("message", "Prediction deleted successfully", "id", id));
    }

    @GetMapping("/{id}/report")
    public ResponseEntity<byte[]> downloadReport(@PathVariable String id) {
        Prediction prediction = predictionService.getPredictionEntityById(id);
        byte[] pdfBytes = pdfReportService.generatePredictionReport(prediction);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("filename", "HeartRisk_Report_" + id + ".pdf");
        headers.setContentLength(pdfBytes.length);

        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }
}
