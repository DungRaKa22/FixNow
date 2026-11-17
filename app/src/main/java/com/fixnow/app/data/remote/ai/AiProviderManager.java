package com.fixnow.app.data.remote.ai;

import com.fixnow.app.data.model.KetQuaChanDoanAi;

public class AiProviderManager implements AiDiagnosticService {

    private static final String TAG = "AiProviderManager";
    private static volatile AiProviderManager INSTANCE;

    private final AiDiagnosticService geminiClient;
    private final AiDiagnosticService openAiClient;

    public AiProviderManager() {
        this(new GeminiVisionClient(), new OpenAiVisionClient());
    }

    public AiProviderManager(AiDiagnosticService geminiClient, AiDiagnosticService openAiClient) {
        this.geminiClient = geminiClient;
        this.openAiClient = openAiClient;
    }

    public static AiProviderManager getInstance() {
        if (INSTANCE == null) {
            synchronized (AiProviderManager.class) {
                if (INSTANCE == null) {
                    INSTANCE = new AiProviderManager();
                }
            }
        }
        return INSTANCE;
    }

    private void logInfo(String message) {
        try {
            android.util.Log.d(TAG, message);
        } catch (Throwable ignored) {
            System.out.println(TAG + ": " + message);
        }
    }

    private void logWarn(String message) {
        try {
            android.util.Log.w(TAG, message);
        } catch (Throwable ignored) {
            System.out.println(TAG + " [WARN]: " + message);
        }
    }

    private void logError(String message) {
        try {
            android.util.Log.e(TAG, message);
        } catch (Throwable ignored) {
            System.err.println(TAG + " [ERROR]: " + message);
        }
    }

    @Override
    public void diagnoseIssue(String base64Image, String description, Callback callback) {
        // Ưu tiên số 1: Gọi Google Gemini 2.5 Flash (100% Zero-Cost Spark & Google AI Studio)
        geminiClient.diagnoseIssue(base64Image, description, new Callback() {
            @Override
            public void onSuccess(KetQuaChanDoanAi result) {
                logInfo("Chẩn đoán thành công bằng Google Gemini 2.5 Flash");
                if (callback != null) {
                    callback.onSuccess(result);
                }
            }

            @Override
            public void onError(Exception geminiError) {
                logWarn("Gemini gặp sự cố (" + geminiError.getMessage() + "), đang chuyển sang OpenAI fallback...");
                // Dự phòng số 2: Gọi OpenAI gpt-4o-mini Vision
                openAiClient.diagnoseIssue(base64Image, description, new Callback() {
                    @Override
                    public void onSuccess(KetQuaChanDoanAi openAiResult) {
                        logInfo("Chẩn đoán thành công qua OpenAI fallback");
                        if (callback != null) {
                            callback.onSuccess(openAiResult);
                        }
                    }

                    @Override
                    public void onError(Exception openAiError) {
                        logError("Cả Gemini và OpenAI đều lỗi. Áp dụng quy tắc neo giá chuẩn nội bộ.");
                        // Không để ứng dụng crash hoặc gián đoạn luồng người dùng: Tạo chẩn đoán tham chiếu an toàn
                        KetQuaChanDoanAi safeFallback = AiResponseParser.createFallbackResult(description);
                        if (callback != null) {
                            callback.onSuccess(safeFallback);
                        }
                    }
                });
            }
        });
    }
}
