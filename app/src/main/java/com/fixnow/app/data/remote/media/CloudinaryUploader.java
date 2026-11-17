package com.fixnow.app.data.remote.media;

import android.net.Uri;

import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.fixnow.app.BuildConfig;

import java.io.File;
import java.util.Map;

public class CloudinaryUploader {

    public interface Callback {
        void onSuccess(String secureUrl, String publicId);
        void onProgress(long bytes, long totalBytes);
        void onError(String error);
    }

    public static String getUploadPreset() {
        String preset = BuildConfig.CLOUDINARY_UPLOAD_PRESET;
        if (preset == null || preset.trim().isEmpty()) {
            return "fixnow_unsigned";
        }
        return preset;
    }

    public static void uploadImage(Uri uri, Callback callback) {
        String preset = getUploadPreset();
        MediaManager.get().upload(uri)
                .unsigned(preset)
                .callback(new UploadCallback() {
                    @Override
                    public void onStart(String requestId) {
                    }

                    @Override
                    public void onProgress(String requestId, long bytes, long totalBytes) {
                        if (callback != null) {
                            callback.onProgress(bytes, totalBytes);
                        }
                    }

                    @Override
                    public void onSuccess(String requestId, Map resultData) {
                        if (callback != null) {
                            String secureUrl = resultData != null && resultData.get("secure_url") != null
                                    ? resultData.get("secure_url").toString()
                                    : "";
                            String publicId = resultData != null && resultData.get("public_id") != null
                                    ? resultData.get("public_id").toString()
                                    : "";
                            callback.onSuccess(secureUrl, publicId);
                        }
                    }

                    @Override
                    public void onError(String requestId, ErrorInfo error) {
                        if (callback != null) {
                            String msg = error != null ? error.getDescription() : "Tải ảnh lên Cloudinary thất bại";
                            callback.onError(msg);
                        }
                    }

                    @Override
                    public void onReschedule(String requestId, ErrorInfo error) {
                    }
                })
                .dispatch();
    }

    public static void uploadFile(File file, Callback callback) {
        String preset = getUploadPreset();
        MediaManager.get().upload(file.getAbsolutePath())
                .unsigned(preset)
                .callback(new UploadCallback() {
                    @Override
                    public void onStart(String requestId) {
                    }

                    @Override
                    public void onProgress(String requestId, long bytes, long totalBytes) {
                        if (callback != null) {
                            callback.onProgress(bytes, totalBytes);
                        }
                    }

                    @Override
                    public void onSuccess(String requestId, Map resultData) {
                        if (callback != null) {
                            String secureUrl = resultData != null && resultData.get("secure_url") != null
                                    ? resultData.get("secure_url").toString()
                                    : "";
                            String publicId = resultData != null && resultData.get("public_id") != null
                                    ? resultData.get("public_id").toString()
                                    : "";
                            callback.onSuccess(secureUrl, publicId);
                        }
                    }

                    @Override
                    public void onError(String requestId, ErrorInfo error) {
                        if (callback != null) {
                            String msg = error != null ? error.getDescription() : "Tải tệp lên Cloudinary thất bại";
                            callback.onError(msg);
                        }
                    }

                    @Override
                    public void onReschedule(String requestId, ErrorInfo error) {
                    }
                })
                .dispatch();
    }
}
