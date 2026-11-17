package com.fixnow.app.data.remote.ai;

import androidx.annotation.NonNull;

import com.fixnow.app.BuildConfig;
import com.fixnow.app.data.model.KetQuaChanDoanAi;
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

public class OpenAiVisionClient implements AiDiagnosticService {

    private static final String OPENAI_ENDPOINT = "https://api.openai.com/v1/chat/completions";

    private final OkHttpClient client;
    private final Gson gson;
    private final String apiKey;

    public OpenAiVisionClient() {
        this(BuildConfig.OPENAI_API_KEY);
    }

    public OpenAiVisionClient(String apiKey) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
    }

    @Override
    public void diagnoseIssue(String base64Image, String description, Callback callback) {
        if (apiKey.isEmpty()) {
            callback.onError(new IllegalStateException("OPENAI_API_KEY chưa được cấu hình"));
            return;
        }

        try {
            JsonObject requestBodyJson = buildRequestBody(base64Image, description);
            RequestBody body = RequestBody.create(
                    requestBodyJson.toString(),
                    MediaType.parse("application/json; charset=utf-8")
            );

            Request request = new Request.Builder()
                    .url(OPENAI_ENDPOINT)
                    .addHeader("Authorization", "Bearer " + apiKey)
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
                            callback.onError(new IOException("OpenAI API lỗi HTTP " + response.code()));
                            return;
                        }
                        String responseBody = response.body() != null ? response.body().string() : "";
                        String extractedContent = extractContentFromOpenAiResponse(responseBody);
                        KetQuaChanDoanAi result = AiResponseParser.parse(extractedContent);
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
        root.addProperty("model", "gpt-4o-mini");
        root.addProperty("temperature", 0.2);

        JsonObject responseFormat = new JsonObject();
        responseFormat.addProperty("type", "json_object");
        root.add("response_format", responseFormat);

        JsonArray messages = new JsonArray();

        // System message
        JsonObject systemMessage = new JsonObject();
        systemMessage.addProperty("role", "system");
        systemMessage.addProperty("content", GeminiVisionClient.SYSTEM_PROMPT);
        messages.add(systemMessage);

        // User message
        JsonObject userMessage = new JsonObject();
        userMessage.addProperty("role", "user");

        JsonArray contentArray = new JsonArray();

        JsonObject textObj = new JsonObject();
        textObj.addProperty("type", "text");
        String userText = "Mô tả sự cố từ người dùng: " + (description != null ? description : "Kiểm tra hình ảnh sự cố");
        textObj.addProperty("text", userText);
        contentArray.add(textObj);

        if (base64Image != null && !base64Image.isEmpty()) {
            JsonObject imageObj = new JsonObject();
            imageObj.addProperty("type", "image_url");
            JsonObject imageUrlObj = new JsonObject();
            imageUrlObj.addProperty("url", "data:image/jpeg;base64," + base64Image);
            imageObj.add("image_url", imageUrlObj);
            contentArray.add(imageObj);
        }

        userMessage.add("content", contentArray);
        messages.add(userMessage);

        root.add("messages", messages);
        return root;
    }

    private String extractContentFromOpenAiResponse(String responseBody) {
        JsonObject json = gson.fromJson(responseBody, JsonObject.class);
        if (json != null && json.has("choices")) {
            JsonArray choices = json.getAsJsonArray("choices");
            if (choices.size() > 0) {
                JsonObject firstChoice = choices.get(0).getAsJsonObject();
                if (firstChoice.has("message")) {
                    JsonObject message = firstChoice.getAsJsonObject("message");
                    if (message.has("content")) {
                        return message.get("content").getAsString();
                    }
                }
            }
        }
        return responseBody;
    }
}
