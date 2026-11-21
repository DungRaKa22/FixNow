package com.fixnow.app.data.model;

import androidx.annotation.Keep;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Keep
public class KetQuaChanDoanAi implements Serializable {
    private boolean isValidIssue;
    private String categoryCode;
    private String detectedIssue;
    private String severity;
    private long estimatedMinPrice;
    private long estimatedMaxPrice;
    private String priceExplanation;
    private List<String> recommendedSkills;
    private String safetyAdvice;

    public KetQuaChanDoanAi() {
        // No-arg constructor for Firestore deserialization
        this.recommendedSkills = new ArrayList<>();
    }

    public KetQuaChanDoanAi(boolean isValidIssue, String categoryCode, String detectedIssue,
                            String severity, long estimatedMinPrice, long estimatedMaxPrice,
                            String priceExplanation, List<String> recommendedSkills, String safetyAdvice) {
        this.isValidIssue = isValidIssue;
        this.categoryCode = categoryCode;
        this.detectedIssue = detectedIssue;
        this.severity = severity;
        this.estimatedMinPrice = estimatedMinPrice;
        this.estimatedMaxPrice = estimatedMaxPrice;
        this.priceExplanation = priceExplanation;
        this.recommendedSkills = recommendedSkills != null ? recommendedSkills : new ArrayList<>();
        this.safetyAdvice = safetyAdvice;
    }

    public boolean isValidIssue() {
        return isValidIssue;
    }

    public void setValidIssue(boolean validIssue) {
        isValidIssue = validIssue;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public String getDetectedIssue() {
        return detectedIssue;
    }

    public void setDetectedIssue(String detectedIssue) {
        this.detectedIssue = detectedIssue;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public long getEstimatedMinPrice() {
        return estimatedMinPrice;
    }

    public void setEstimatedMinPrice(long estimatedMinPrice) {
        this.estimatedMinPrice = estimatedMinPrice;
    }

    public long getEstimatedMaxPrice() {
        return estimatedMaxPrice;
    }

    public void setEstimatedMaxPrice(long estimatedMaxPrice) {
        this.estimatedMaxPrice = estimatedMaxPrice;
    }

    public String getPriceExplanation() {
        return priceExplanation;
    }

    public void setPriceExplanation(String priceExplanation) {
        this.priceExplanation = priceExplanation;
    }

    public List<String> getRecommendedSkills() {
        return recommendedSkills;
    }

    public void setRecommendedSkills(List<String> recommendedSkills) {
        this.recommendedSkills = recommendedSkills;
    }

    public String getSafetyAdvice() {
        return safetyAdvice;
    }

    public void setSafetyAdvice(String safetyAdvice) {
        this.safetyAdvice = safetyAdvice;
    }
}
