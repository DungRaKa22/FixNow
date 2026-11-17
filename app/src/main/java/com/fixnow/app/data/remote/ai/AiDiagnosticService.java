package com.fixnow.app.data.remote.ai;

import com.fixnow.app.data.model.KetQuaChanDoanAi;

public interface AiDiagnosticService {

    interface Callback {
        void onSuccess(KetQuaChanDoanAi result);
        void onError(Exception error);
    }

    void diagnoseIssue(String base64Image, String description, Callback callback);
}
