package com.fixnow.app.ui.common;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MapPickerActivityTest {

    @Test
    public void isValidCoords_acceptsValidVietnamCoordinates() {
        assertTrue(MapPickerActivity.isValidCoords(21.0285, 105.8542));
        assertTrue(MapPickerActivity.isValidCoords(10.7769, 106.7009));
        assertTrue(MapPickerActivity.isValidCoords(-33.8688, 151.2093));
        assertTrue(MapPickerActivity.isValidCoords(90.0, 180.0));
        assertTrue(MapPickerActivity.isValidCoords(-90.0, -180.0));
    }

    @Test
    public void isValidCoords_rejectsZeroOutOfRangeAndNonFinite() {
        assertFalse(MapPickerActivity.isValidCoords(0.0, 0.0));
        assertFalse(MapPickerActivity.isValidCoords(91.0, 105.85));
        assertFalse(MapPickerActivity.isValidCoords(-90.1, 105.85));
        assertFalse(MapPickerActivity.isValidCoords(21.02, 180.1));
        assertFalse(MapPickerActivity.isValidCoords(21.02, -181.0));
        assertFalse(MapPickerActivity.isValidCoords(Double.NaN, 105.85));
        assertFalse(MapPickerActivity.isValidCoords(21.02, Double.NaN));
        assertFalse(MapPickerActivity.isValidCoords(Double.POSITIVE_INFINITY, 105.85));
        assertFalse(MapPickerActivity.isValidCoords(21.02, Double.NEGATIVE_INFINITY));
    }
}
