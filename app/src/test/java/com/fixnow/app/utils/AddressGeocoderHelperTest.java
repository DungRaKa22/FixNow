package com.fixnow.app.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class AddressGeocoderHelperTest {

    @Test
    public void parseNominatimReverseJson_prefersStructuredVietnameseAddressAndFallsBackToDisplayName() {
        String structuredJson = "{"
                + "\"address\":{"
                + "\"house_number\":\"144\","
                + "\"road\":\"Đường Xuân Thủy\","
                + "\"suburb\":\"Dịch Vọng Hậu\","
                + "\"city_district\":\"Quận Cầu Giấy\","
                + "\"city\":\"Hà Nội\","
                + "\"country\":\"Việt Nam\""
                + "},"
                + "\"display_name\":\"144, Đường Xuân Thủy, Dịch Vọng Hậu, Cầu Giấy, Hà Nội, Việt Nam\""
                + "}";
        assertEquals(
                "144 Đường Xuân Thủy, Dịch Vọng Hậu, Quận Cầu Giấy, Hà Nội",
                AddressGeocoderHelper.parseNominatimReverseJson(structuredJson)
        );

        String displayOnlyJson = "{"
                + "\"display_name\":\"Ngõ 68 Cầu Giấy, Hà Nội, Việt Nam\""
                + "}";
        assertEquals(
                "Ngõ 68 Cầu Giấy, Hà Nội",
                AddressGeocoderHelper.parseNominatimReverseJson(displayOnlyJson)
        );

        assertEquals("", AddressGeocoderHelper.parseNominatimReverseJson(null));
        assertEquals("", AddressGeocoderHelper.parseNominatimReverseJson("not-json"));
    }

    @Test
    public void parseNominatimSearchJson_extractsCoordinatesSafely() {
        String validArray = "[{\"lat\":\"21.036841\",\"lon\":\"105.782462\",\"display_name\":\"144 Xuân Thủy\"}]";
        double[] coords = AddressGeocoderHelper.parseNominatimSearchJson(validArray);
        assertNotNull(coords);
        assertEquals(21.036841, coords[0], 0.00001);
        assertEquals(105.782462, coords[1], 0.00001);

        assertNull(AddressGeocoderHelper.parseNominatimSearchJson("[]"));
        assertNull(AddressGeocoderHelper.parseNominatimSearchJson("{}"));
        assertNull(AddressGeocoderHelper.parseNominatimSearchJson("[{\"lat\":\"0\",\"lon\":\"0\"}]"));
        assertNull(AddressGeocoderHelper.parseNominatimSearchJson(null));
    }

    @Test
    public void appendVietnamHint_appendsOnlyWhenMissing() {
        assertEquals("", AddressGeocoderHelper.appendVietnamHint("   "));
        assertEquals("144 Xuân Thủy, Cầu Giấy, Việt Nam",
                AddressGeocoderHelper.appendVietnamHint(" 144 Xuân Thủy, Cầu Giấy "));
        assertEquals("Quận 1, TP.HCM, Việt Nam",
                AddressGeocoderHelper.appendVietnamHint("Quận 1, TP.HCM, Việt Nam"));
    }
}
