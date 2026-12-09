package com.fixnow.app.data.remote.media;

import org.junit.Test;

import java.io.File;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class CloudinaryUploaderTest {

    @Test
    public void buildUploadUrl_targetsCorrectResourceEndpoint() {
        assertEquals(
                "https://api.cloudinary.com/v1_1/demo_cloud/image/upload",
                CloudinaryUploader.buildUploadUrl("demo_cloud", "image")
        );
        assertEquals(
                "https://api.cloudinary.com/v1_1/demo_cloud/video/upload",
                CloudinaryUploader.buildUploadUrl("demo_cloud", "video")
        );
        assertEquals(
                "https://api.cloudinary.com/v1_1/fixnow/image/upload",
                CloudinaryUploader.buildUploadUrl("   ", "unknown")
        );
    }

    @Test
    public void parseCloudinaryResponseJson_parsesSuccessErrorAndMalformedPayloads() {
        String okJson = "{\"secure_url\":\"https://res.cloudinary.com/demo/image/upload/v1/test.jpg\",\"public_id\":\"test_id\"}";
        CloudinaryUploader.UploadResult ok = CloudinaryUploader.parseCloudinaryResponseJson(okJson);
        assertTrue(ok.isSuccess());
        assertEquals("https://res.cloudinary.com/demo/image/upload/v1/test.jpg", ok.secureUrl);
        assertEquals("test_id", ok.publicId);

        String errJson = "{\"error\":{\"message\":\"Upload preset not found\"}}";
        CloudinaryUploader.UploadResult err = CloudinaryUploader.parseCloudinaryResponseJson(errJson);
        assertFalse(err.isSuccess());
        assertEquals("Upload preset not found", err.errorMessage);

        CloudinaryUploader.UploadResult bad = CloudinaryUploader.parseCloudinaryResponseJson("not-json");
        assertFalse(bad.isSuccess());
        assertNotNull(bad.errorMessage);
    }

    @Test
    public void uploadFileAndVideo_withMissingInputs_invokesOnErrorImmediatelyWithoutHanging() {
        AtomicReference<String> fileErr = new AtomicReference<>();
        CloudinaryUploader.uploadFile(new File("non_existent_fixnow_file_12345.jpg"), new CloudinaryUploader.Callback() {
            @Override
            public void onSuccess(String secureUrl, String publicId) {
            }

            @Override
            public void onProgress(long bytes, long totalBytes) {
            }

            @Override
            public void onError(String error) {
                fileErr.set(error);
            }
        });
        assertNotNull(fileErr.get());

        AtomicReference<String> videoErr = new AtomicReference<>();
        CloudinaryUploader.uploadVideo(null, new CloudinaryUploader.Callback() {
            @Override
            public void onSuccess(String secureUrl, String publicId) {
            }

            @Override
            public void onProgress(long bytes, long totalBytes) {
            }

            @Override
            public void onError(String error) {
                videoErr.set(error);
            }
        });
        assertNotNull(videoErr.get());
    }
}
