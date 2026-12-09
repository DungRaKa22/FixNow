package com.fixnow.app;

import android.app.Application;

import com.cloudinary.android.MediaManager;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.utils.ThemePreferenceHelper;
import com.google.firebase.FirebaseApp;

import org.osmdroid.config.Configuration;

import java.util.HashMap;
import java.util.Map;

public class FixNowApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        // Áp dụng chế độ Sáng/Tối đã lưu trước khi khởi tạo UI
        ThemePreferenceHelper.applySavedMode(this);

        // Khởi tạo Firebase SDK
        FirebaseApp.initializeApp(this);

        // Cấu hình User-Agent cho OpenStreetMap (osmdroid) tuân thủ chính sách sử dụng
        Configuration.getInstance().setUserAgentValue(getPackageName());

        // Khởi tạo Cloudinary uploader (OkHttp trực tiếp) & SDK dự phòng
        CloudinaryUploader.init(this);
        initCloudinary();
    }

    private void initCloudinary() {
        try {
            Map<String, Object> config = new HashMap<>();
            String cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME;
            if (cloudName == null || cloudName.trim().isEmpty()) {
                cloudName = "fixnow";
            }
            config.put("cloud_name", cloudName);
            config.put("secure", true);
            MediaManager.init(this, config);
        } catch (IllegalStateException e) {
            // MediaManager đã được khởi tạo trước đó (ví dụ trong môi trường test)
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
