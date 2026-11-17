package com.fixnow.app.data.remote.ai;

import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.utils.Constants;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class AiResponseParserTest {

    @Test
    public void testParseCleanJson() {
        String cleanJson = "{\n" +
                "  \"isValidIssue\": true,\n" +
                "  \"categoryCode\": \"DIEN\",\n" +
                "  \"detectedIssue\": \"Chập cầu dao & Aptomat nhảy liên tục\",\n" +
                "  \"severity\": \"CAO\",\n" +
                "  \"estimatedMinPrice\": 180000,\n" +
                "  \"estimatedMaxPrice\": 300000,\n" +
                "  \"priceExplanation\": \"Chi phí kiểm tra đường dây và thay aptomat 32A LiOA\",\n" +
                "  \"recommendedSkills\": [\"DIEN\"],\n" +
                "  \"safetyAdvice\": \"Ngắt ngay nguồn điện tổng trước khi thợ tới kiểm tra\"\n" +
                "}";

        KetQuaChanDoanAi result = AiResponseParser.parse(cleanJson);
        assertNotNull(result);
        assertTrue(result.isValidIssue());
        assertEquals("DIEN", result.getCategoryCode());
        assertEquals("Chập cầu dao & Aptomat nhảy liên tục", result.getDetectedIssue());
        assertEquals("CAO", result.getSeverity());
        assertEquals(180000, result.getEstimatedMinPrice());
        assertEquals(300000, result.getEstimatedMaxPrice());
        assertEquals("Ngắt ngay nguồn điện tổng trước khi thợ tới kiểm tra", result.getSafetyAdvice());
    }

    @Test
    public void testParseMarkdownWrappedJson() {
        String markdownJson = "```json\n" +
                "{\n" +
                "  \"isValidIssue\": true,\n" +
                "  \"categoryCode\": \"NUOC\",\n" +
                "  \"detectedIssue\": \"Vỡ đường ống nước ngầm\",\n" +
                "  \"severity\": \"TRUNG_BINH\",\n" +
                "  \"estimatedMinPrice\": 120000,\n" +
                "  \"estimatedMaxPrice\": 200000,\n" +
                "  \"priceExplanation\": \"Thay cút nối PVC Tiền Phong\",\n" +
                "  \"recommendedSkills\": [\"NUOC\"],\n" +
                "  \"safetyAdvice\": \"Khóa van nước tổng cấp vào phòng\"\n" +
                "}\n" +
                "```";

        KetQuaChanDoanAi result = AiResponseParser.parse(markdownJson);
        assertNotNull(result);
        assertTrue(result.isValidIssue());
        assertEquals("NUOC", result.getCategoryCode());
        assertEquals(120000, result.getEstimatedMinPrice());
    }

    @Test
    public void testFallbackWhenEmptyOrInvalid() {
        KetQuaChanDoanAi result = AiResponseParser.createFallbackResult("Ống nước bị rò");
        assertNotNull(result);
        assertTrue(result.isValidIssue());
        assertNotNull(result.getCategoryCode());
        assertTrue(result.getEstimatedMinPrice() > 0);
        assertTrue(result.getEstimatedMaxPrice() >= result.getEstimatedMinPrice());
    }

    @Test
    public void testSystemPromptContainsCategories() {
        String prompt = GeminiVisionClient.SYSTEM_PROMPT;
        assertTrue(prompt.contains(Constants.CAT_DIEN));
        assertTrue(prompt.contains(Constants.CAT_NUOC));
        assertTrue(prompt.contains(Constants.CAT_DIEU_HOA));
        assertTrue(prompt.contains(Constants.CAT_MAY_TINH));
        assertTrue(prompt.contains(Constants.CAT_GIA_DUNG));
    }

    @Test
    public void testFallbackWhenGeminiFails() {
        // Mô phỏng Gemini bị lỗi mạng / hết hạn ngạch
        AiDiagnosticService failingGemini = (base64Image, description, callback) ->
                callback.onError(new RuntimeException("Gemini Quota Exceeded"));

        // Mô phỏng OpenAI fallback thành công
        AiDiagnosticService successOpenAi = (base64Image, description, callback) -> {
            KetQuaChanDoanAi aiRes = new KetQuaChanDoanAi();
            aiRes.setValidIssue(true);
            aiRes.setCategoryCode(Constants.CAT_DIEN);
            aiRes.setDetectedIssue("Chập điện qua OpenAI");
            aiRes.setEstimatedMinPrice(150000);
            aiRes.setEstimatedMaxPrice(250000);
            callback.onSuccess(aiRes);
        };

        AiProviderManager manager = new AiProviderManager(failingGemini, successOpenAi);
        AtomicReference<KetQuaChanDoanAi> resultRef = new AtomicReference<>();
        AtomicBoolean called = new AtomicBoolean(false);

        manager.diagnoseIssue("fake_base64", "Mùi khét aptomat", new AiDiagnosticService.Callback() {
            @Override
            public void onSuccess(KetQuaChanDoanAi result) {
                resultRef.set(result);
                called.set(true);
            }

            @Override
            public void onError(Exception error) {
                called.set(true);
            }
        });

        assertTrue("Callback phải được gọi", called.get());
        assertNotNull("Kết quả chẩn đoán phải có qua fallback", resultRef.get());
        assertEquals("Chập điện qua OpenAI", resultRef.get().getDetectedIssue());
    }

    @Test
    public void testFallbackWhenBothFail() {
        // Mô phỏng cả Gemini và OpenAI đều lỗi
        AiDiagnosticService failingGemini = (base64Image, description, callback) ->
                callback.onError(new RuntimeException("Gemini Failed"));

        AiDiagnosticService failingOpenAi = (base64Image, description, callback) ->
                callback.onError(new RuntimeException("OpenAI Failed"));

        AiProviderManager manager = new AiProviderManager(failingGemini, failingOpenAi);
        AtomicReference<KetQuaChanDoanAi> resultRef = new AtomicReference<>();
        AtomicBoolean called = new AtomicBoolean(false);

        manager.diagnoseIssue("fake_base64", "Chập dây điện", new AiDiagnosticService.Callback() {
            @Override
            public void onSuccess(KetQuaChanDoanAi result) {
                resultRef.set(result);
                called.set(true);
            }

            @Override
            public void onError(Exception error) {
                called.set(true);
            }
        });

        assertTrue("Callback phải được gọi khi cả 2 provider lỗi", called.get());
        assertNotNull("Phải nhận được kết quả chẩn đoán an toàn", resultRef.get());
        assertEquals(Constants.CAT_DIEN, resultRef.get().getCategoryCode());
    }
}
