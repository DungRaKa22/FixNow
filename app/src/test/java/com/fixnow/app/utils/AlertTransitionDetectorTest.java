package com.fixnow.app.utils;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AlertTransitionDetectorTest {

    @Test
    public void onQuotesUpdated_seedsBaselineSilentlyAndAlertsOnlyOnNewIds() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        // First call seeds baseline -> always silent
        assertFalse(detector.onQuotesUpdated(Arrays.asList("q1", "q2")));
        // Same quotes repeated -> silent
        assertFalse(detector.onQuotesUpdated(Arrays.asList("q1", "q2")));
        // Subset of already seen quotes -> silent
        assertFalse(detector.onQuotesUpdated(Collections.singletonList("q1")));
        // Brand-new quote arrives -> alert
        assertTrue(detector.onQuotesUpdated(Arrays.asList("q1", "q2", "q3")));
        // Repeated with q3 -> silent
        assertFalse(detector.onQuotesUpdated(Arrays.asList("q1", "q2", "q3")));
        // Duplicate new IDs in a single update -> alert once, then silent
        assertTrue(detector.onQuotesUpdated(Arrays.asList("q4", "q4")));
        assertFalse(detector.onQuotesUpdated(Collections.singletonList("q4")));
    }

    @Test
    public void onQuotesUpdated_handlesNullEmptyAndBlankIds() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        // First call is empty -> baseline seeded as empty
        assertFalse(detector.onQuotesUpdated(Collections.emptyList()));
        // Null and blank-only lists -> silent
        assertFalse(detector.onQuotesUpdated(null));
        assertFalse(detector.onQuotesUpdated(Arrays.asList(null, "", "   ")));
        // First valid quote appears -> alert
        assertTrue(detector.onQuotesUpdated(Arrays.asList(null, "  q1  ", "")));
        // Trimmed equivalent of already-seen quote -> silent
        assertFalse(detector.onQuotesUpdated(Collections.singletonList("q1")));
        // Empty list then previously seen quote -> silent
        assertFalse(detector.onQuotesUpdated(Collections.emptyList()));
        assertFalse(detector.onQuotesUpdated(Collections.singletonList("q1")));
        // Brand-new quote after empty list -> alert
        assertTrue(detector.onQuotesUpdated(Collections.singletonList("q2")));
    }

    @Test
    public void onQuotesUpdated_initialNullSeedsBaseline() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onQuotesUpdated(null));
        assertTrue(detector.onQuotesUpdated(Collections.singletonList("q1")));
    }

    @Test
    public void onRequestStatusUpdated_initialLoadIsAlwaysSilentEvenIfAlreadyAcceptance() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
        // Transient null/blank should not reset acceptance state
        assertFalse(detector.onRequestStatusUpdated(null));
        assertFalse(detector.onRequestStatusUpdated("   "));
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
    }

    @Test
    public void onRequestStatusUpdated_triggersOnlyOnTransitionIntoChoNghiemThu() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_CHO_BAO_GIA));
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_DA_CHOT));
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_DANG_SUA));
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_DANG_SUA));
        // Transition DANG_SUA -> CHO_NGHIEM_THU => alert
        assertTrue(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
        // Repeated CHO_NGHIEM_THU => silent
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
        // Moving forward to HOAN_THANH => silent
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_HOAN_THANH));
    }

    @Test
    public void onRequestStatusUpdated_nullInitialToChoNghiemThuTriggersOnce() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onRequestStatusUpdated(null));
        assertTrue(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
    }

    @Test
    public void onNearbyJobsUpdated_seedsBaselineSilentlyAndAlertsOnNewJob() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onNearbyJobsUpdated(Arrays.asList("job1", "job2")));
        assertFalse(detector.onNearbyJobsUpdated(Arrays.asList("job2", "job1")));
        assertFalse(detector.onNearbyJobsUpdated(Collections.emptyList()));
        assertFalse(detector.onNearbyJobsUpdated(null));
        // Previously seen job re-appearing -> silent
        assertFalse(detector.onNearbyJobsUpdated(Collections.singletonList("job1")));
        // Brand-new nearby job -> alert
        assertTrue(detector.onNearbyJobsUpdated(Arrays.asList("job1", "job3")));
        // Repeated -> silent
        assertFalse(detector.onNearbyJobsUpdated(Arrays.asList("job1", "job3")));
    }

    @Test
    public void onNearbyJobsUpdated_handlesEmptyInitialAndBlankValues() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onNearbyJobsUpdated(Collections.emptyList()));
        assertFalse(detector.onNearbyJobsUpdated(Arrays.asList(null, "", "  ")));
        assertTrue(detector.onNearbyJobsUpdated(Arrays.asList("jobA", "jobA")));
        assertFalse(detector.onNearbyJobsUpdated(Collections.singletonList("  jobA  ")));
    }

    @Test
    public void onActiveJobUpdated_initialNullThenNewDaChotTriggersOncePerJob() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        // Initial load: no assigned job
        assertFalse(detector.onActiveJobUpdated(null, null));
        // Null/blank jobId even with DA_CHOT -> silent
        assertFalse(detector.onActiveJobUpdated(null, Constants.STATUS_DA_CHOT));
        assertFalse(detector.onActiveJobUpdated("   ", Constants.STATUS_DA_CHOT));
        // Newly assigned DA_CHOT job -> alert
        assertTrue(detector.onActiveJobUpdated("job1", Constants.STATUS_DA_CHOT));
        // Repeated emission of same DA_CHOT job -> silent
        assertFalse(detector.onActiveJobUpdated("job1", Constants.STATUS_DA_CHOT));
        // Progressing to DANG_SUA -> silent
        assertFalse(detector.onActiveJobUpdated("job1", Constants.STATUS_DANG_SUA));
        // Clearing active job -> silent
        assertFalse(detector.onActiveJobUpdated(null, null));
        // Same job1 re-emitted as DA_CHOT -> silent (already alerted)
        assertFalse(detector.onActiveJobUpdated("job1", Constants.STATUS_DA_CHOT));
        // New job2 assigned as DA_CHOT -> alert
        assertTrue(detector.onActiveJobUpdated("job2", Constants.STATUS_DA_CHOT));
        assertFalse(detector.onActiveJobUpdated("job2", Constants.STATUS_DA_CHOT));
    }

    @Test
    public void onActiveJobUpdated_initialExistingDaChotIsSilent() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        // Opening screen while already assigned to job1 -> silent
        assertFalse(detector.onActiveJobUpdated("job1", Constants.STATUS_DA_CHOT));
        assertFalse(detector.onActiveJobUpdated("job1", Constants.STATUS_DA_CHOT));
        // Non-DA_CHOT job -> silent
        assertFalse(detector.onActiveJobUpdated("job2", Constants.STATUS_DANG_SUA));
        // Brand-new DA_CHOT job -> alert
        assertTrue(detector.onActiveJobUpdated("job3", Constants.STATUS_DA_CHOT));
    }

    @Test
    public void onActiveJobUpdated_sameJobTransitioningIntoDaChotTriggersOnce() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onActiveJobUpdated("job1", Constants.STATUS_CHO_BAO_GIA));
        assertTrue(detector.onActiveJobUpdated("job1", Constants.STATUS_DA_CHOT));
        assertFalse(detector.onActiveJobUpdated("job1", Constants.STATUS_DA_CHOT));
    }

    @Test
    public void independentChannelsDoNotInterfere() {
        AlertTransitionDetector detector = new AlertTransitionDetector();

        assertFalse(detector.onQuotesUpdated(Collections.emptyList()));
        assertFalse(detector.onRequestStatusUpdated(Constants.STATUS_CHO_BAO_GIA));
        assertFalse(detector.onNearbyJobsUpdated(Collections.emptyList()));
        assertFalse(detector.onActiveJobUpdated(null, null));

        assertTrue(detector.onQuotesUpdated(Collections.singletonList("q1")));
        assertTrue(detector.onRequestStatusUpdated(Constants.STATUS_CHO_NGHIEM_THU));
        assertTrue(detector.onNearbyJobsUpdated(Collections.singletonList("j1")));
        assertTrue(detector.onActiveJobUpdated("a1", Constants.STATUS_DA_CHOT));
    }
}
