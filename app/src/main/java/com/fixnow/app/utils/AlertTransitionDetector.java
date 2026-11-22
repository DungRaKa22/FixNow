package com.fixnow.app.utils;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java transition detector for real-time sound & haptic alerts.
 * Seeds initial baseline silently so opening a screen never triggers false alerts.
 */
public class AlertTransitionDetector {

    private boolean quotesInitialized = false;
    private final Set<String> seenQuoteIds = new HashSet<>();

    private boolean requestStatusInitialized = false;
    private String lastRequestStatus = null;

    private boolean nearbyJobsInitialized = false;
    private final Set<String> seenNearbyJobIds = new HashSet<>();

    private boolean activeJobInitialized = false;
    private final Set<String> seenAssignedJobIds = new HashSet<>();

    /**
     * Tracks previously seen quote IDs.
     * First call seeds baseline and returns {@code false}.
     * Subsequent calls return {@code true} only if at least one brand-new non-empty quote ID appears.
     */
    public boolean onQuotesUpdated(List<String> quoteIds) {
        if (!quotesInitialized) {
            quotesInitialized = true;
            addValidIds(seenQuoteIds, quoteIds);
            return false;
        }
        return addValidIds(seenQuoteIds, quoteIds);
    }

    /**
     * Tracks repair request status transitions.
     * First call seeds baseline and returns {@code false}.
     * Subsequent calls return {@code true} only when transitioning from a non-{@code CHO_NGHIEM_THU}
     * state into {@link Constants#STATUS_CHO_NGHIEM_THU}.
     */
    public boolean onRequestStatusUpdated(String newStatus) {
        String normalized = normalize(newStatus);
        if (!requestStatusInitialized) {
            requestStatusInitialized = true;
            lastRequestStatus = normalized;
            return false;
        }
        if (normalized == null) {
            return false;
        }
        boolean wasAcceptance = Constants.STATUS_CHO_NGHIEM_THU.equals(lastRequestStatus);
        boolean isAcceptance = Constants.STATUS_CHO_NGHIEM_THU.equals(normalized);
        lastRequestStatus = normalized;
        return !wasAcceptance && isAcceptance;
    }

    /**
     * Tracks nearby radar job IDs for technicians.
     * First call seeds baseline and returns {@code false}.
     * Subsequent calls return {@code true} only when a brand-new non-empty job ID appears.
     */
    public boolean onNearbyJobsUpdated(List<String> jobIds) {
        if (!nearbyJobsInitialized) {
            nearbyJobsInitialized = true;
            addValidIds(seenNearbyJobIds, jobIds);
            return false;
        }
        return addValidIds(seenNearbyJobIds, jobIds);
    }

    /**
     * Tracks the technician's active assigned job.
     * First call seeds baseline and returns {@code false}.
     * Subsequent calls return {@code true} only when a newly assigned {@link Constants#STATUS_DA_CHOT}
     * job appears.
     */
    public boolean onActiveJobUpdated(String jobId, String status) {
        String normalizedId = normalize(jobId);
        String normalizedStatus = normalize(status);
        if (!activeJobInitialized) {
            activeJobInitialized = true;
            if (normalizedId != null && Constants.STATUS_DA_CHOT.equals(normalizedStatus)) {
                seenAssignedJobIds.add(normalizedId);
            }
            return false;
        }
        if (normalizedId == null || !Constants.STATUS_DA_CHOT.equals(normalizedStatus)) {
            return false;
        }
        return seenAssignedJobIds.add(normalizedId);
    }

    private static boolean addValidIds(Set<String> target, List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        boolean hasNew = false;
        for (String id : ids) {
            String normalized = normalize(id);
            if (normalized != null && target.add(normalized)) {
                hasNew = true;
            }
        }
        return hasNew;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
