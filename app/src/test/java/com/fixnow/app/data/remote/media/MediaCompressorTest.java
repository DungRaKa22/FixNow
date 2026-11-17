package com.fixnow.app.data.remote.media;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MediaCompressorTest {

    @Test
    public void testCalculateInSampleSize() {
        // Ảnh 4000x3000 muốn thu nhỏ về max 1024x1024
        int sampleSize = MediaCompressor.calculateInSampleSize(4000, 3000, 1024, 1024);
        // 4000/1024 = 3.9 -> sampleSize phải là lũy thừa của 2: 2 hoặc 4
        assertTrue("sampleSize phải >= 2 khi kích thước ảnh lớn hơn yêu cầu", sampleSize >= 2);

        // Ảnh nhỏ hơn yêu cầu: 800x600 muốn scale 1024x1024 -> sampleSize = 1
        int sampleSmall = MediaCompressor.calculateInSampleSize(800, 600, 1024, 1024);
        assertEquals(1, sampleSmall);

        // Ảnh 2048x1536 với max 1024x768 -> sampleSize = 2
        int sample2 = MediaCompressor.calculateInSampleSize(2048, 1536, 1024, 768);
        assertTrue(sample2 >= 2);
    }

    @Test
    public void testScaleDimensions() {
        int[] scaled = MediaCompressor.calculateScaledDimensions(4000, 3000, 1024, 1024);
        assertTrue("Chiều rộng sau scale phải <= 1024", scaled[0] <= 1024);
        assertTrue("Chiều cao sau scale phải <= 1024", scaled[1] <= 1024);
        // Tỉ lệ khung hình xấp xỉ 4:3
        double ratioOriginal = 4000.0 / 3000.0;
        double ratioScaled = (double) scaled[0] / scaled[1];
        assertEquals(ratioOriginal, ratioScaled, 0.05);
    }
}
