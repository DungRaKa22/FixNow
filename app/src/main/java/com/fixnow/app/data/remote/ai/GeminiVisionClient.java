package com.fixnow.app.data.remote.ai;

import androidx.annotation.NonNull;

import com.fixnow.app.BuildConfig;
import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.utils.Constants;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiVisionClient implements AiDiagnosticService {

    public static final String SYSTEM_PROMPT =
            "Bạn là chuyên gia kỹ thuật chẩn đoán sự cố sửa chữa tại chỗ tại Việt Nam (FixNow AI Vision).\n" +
            "Nhiệm vụ: Phân tích hình ảnh hỏng hóc và mô tả từ người dùng để chẩn đoán nguyên nhân, phân loại chuyên môn và đưa ra khung giá tham chiếu trung thực theo mặt bằng giá thợ tại các đô thị Việt Nam (Hà Nội, TP.HCM) để bảo vệ người dân khỏi tình trạng thợ nâng giá hoặc chặt chém.\n" +
            "Các mã chuyên môn (categoryCode & recommendedSkills) bắt buộc phải là một trong các giá trị sau: " +
            Constants.CAT_DIEN + ", " + Constants.CAT_NUOC + ", " + Constants.CAT_DIEU_HOA + ", " +
            Constants.CAT_MAY_TINH + ", " + Constants.CAT_GIA_DUNG + ".\n" +
            "Mặt bằng giá tham chiếu tham khảo (VNĐ):\n" +
            "- DIEN: 150.000đ - 350.000đ (thay aptomat, đấu nối chập cháy, thay công tắc)\n" +
            "- NUOC: 120.000đ - 300.000đ (thông tắc chậu rửa, hàn/nối ống PVC rò rỉ, thay vòi)\n" +
            "- DIEU_HOA: 200.000đ - 500.000đ (bảo dưỡng, vệ sinh, kiểm tra nạp gas bổ sung)\n" +
            "- MAY_TINH: 150.000đ - 450.000đ (vệ sinh tra keo tản nhiệt, cài đặt, sửa nguồn)\n" +
            "- GIA_DUNG: 100.000đ - 300.000đ (sửa quạt điện, nồi cơm, máy sấy)\n\n" +
            "Bạn PHẢI trả về duy nhất một chuỗi JSON thuần tuý (không thêm văn bản ngoài JSON) theo cấu trúc:\n" +
            "{\n" +
            "  \"isValidIssue\": true,\n" +
            "  \"categoryCode\": \"DIEN\",\n" +
            "  \"detectedIssue\": \"Tên sự cố ngắn gọn, dễ hiểu\",\n" +
            "  \"severity\": \"THAP | TRUNG_BINH | CAO | KHAN_CAP\",\n" +
            "  \"estimatedMinPrice\": 180000,\n" +
            "  \"estimatedMaxPrice\": 300000,\n" +
            "  \"priceExplanation\": \"Giải thích chi tiết gồm tiền công và linh kiện ước tính\",\n" +
            "  \"recommendedSkills\": [\"DIEN\"],\n" +
            "  \"safetyAdvice\": \"Lời khuyên an toàn khẩn cấp cho người dùng\"\n" +
            "}";

    private static final String GEMINI_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

    private final OkHttpClient client;
    private final Gson gson;
    private final String apiKey;

    public GeminiVisionClient() {
        this(BuildConfig.GEMINI_API_KEY);
    }

    public GeminiVisionClient(String apiKey) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
    }

    @Override
    public void diagnoseIssue(String base64Image, String description, Callback callback) {
        if (apiKey.isEmpty()) {
            callback.onError(new IllegalStateException("GEMINI_API_KEY chưa được cấu hình"));
            return;
        }

        try {
            JsonObject requestBodyJson = buildRequestBody(base64Image, description);
            RequestBody body = RequestBody.create(
                    requestBodyJson.toString(),
                    MediaType.parse("application/json; charset=utf-8")
            );

            String url = GEMINI_ENDPOINT + "?key=" + apiKey;
            Request request = new Request.Builder()
                    .url(url)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new okhttp3.Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    callback.onError(e);
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    try (response) {
                        if (!response.isSuccessful()) {
                            callback.onError(new IOException("Gemini API lỗi HTTP " + response.code()));
                            return;
                        }
                        String responseBody = response.body() != null ? response.body().string() : "";
                        String extractedText = extractTextFromGeminiResponse(responseBody);
                        KetQuaChanDoanAi result = AiResponseParser.parse(extractedText);
                        callback.onSuccess(result);
                    } catch (Exception e) {
                        callback.onError(e);
                    }
                }
            });

        } catch (Exception e) {
            callback.onError(e);
        }
    }

    private JsonObject buildRequestBody(String base64Image, String description) {
        JsonObject root = new JsonObject();

        // System Instruction
        JsonObject systemInstruction = new JsonObject();
        JsonArray sysParts = new JsonArray();
        JsonObject sysPartText = new JsonObject();
        sysPartText.addProperty("text", SYSTEM_PROMPT);
        sysParts.add(sysPartText);
        systemInstruction.add("parts", sysParts);
        root.add("system_instruction", systemInstruction);

        // Contents
        JsonArray contents = new JsonArray();
        JsonObject contentObj = new JsonObject();
        JsonArray parts = new JsonArray();

        // Thêm ảnh Base64 nếu có
        if (base64Image != null && !base64Image.isEmpty()) {
            JsonObject imagePart = new JsonObject();
            JsonObject inlineData = new JsonObject();
            inlineData.addProperty("mime_type", "image/jpeg");
            inlineData.addProperty("data", base64Image);
            imagePart.add("inline_data", inlineData);
            parts.add(imagePart);
        }

        // Thêm text prompt người dùng
        JsonObject textPart = new JsonObject();
        String userText = "Mô tả sự cố từ người dùng: " + (description != null ? description : "Kiểm tra hình ảnh sự cố");
        textPart.addProperty("text", userText);
        parts.add(textPart);

        contentObj.add("parts", parts);
        contents.add(contentObj);
        root.add("contents", contents);

        // Generation Config
        JsonObject genConfig = new JsonObject();
        genConfig.addProperty("responseMimeType", "application/json");
        genConfig.addProperty("temperature", 0.2);
        root.add("generationConfig", genConfig);

        return root;
    }

    private String extractTextFromGeminiResponse(String responseBody) {
        JsonObject json = gson.fromJson(responseBody, JsonObject.class);
        if (json != null && json.has("candidates")) {
            JsonArray candidates = json.getAsJsonArray("candidates");
            if (candidates.size() > 0) {
                JsonObject firstCandidate = candidates.get(0).getAsJsonObject();
                if (firstCandidate.has("content")) {
                    JsonObject content = firstCandidate.getAsJsonObject("content");
                    if (content.has("parts")) {
                        JsonArray parts = content.getAsJsonArray("parts");
                        if (parts.size() > 0) {
                            JsonObject firstPart = parts.get(0).getAsJsonObject();
                            if (firstPart.has("text")) {
                                return firstPart.get("text").getAsString();
                            }
                        }
                    }
                }
            }
        }
        return responseBody;
    }
}
