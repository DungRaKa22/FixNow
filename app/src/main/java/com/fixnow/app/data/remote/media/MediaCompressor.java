package com.fixnow.app.data.remote.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class MediaCompressor {

    public static final int DEFAULT_MAX_WIDTH = 1024;
    public static final int DEFAULT_MAX_HEIGHT = 1024;
    public static final int DEFAULT_JPEG_QUALITY = 75;

    public static int calculateInSampleSize(int actualWidth, int actualHeight, int reqWidth, int reqHeight) {
        int inSampleSize = 1;
        if (actualHeight > reqHeight || actualWidth > reqWidth) {
            final int halfHeight = actualHeight / 2;
            final int halfWidth = actualWidth / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    public static int[] calculateScaledDimensions(int actualWidth, int actualHeight, int maxWidth, int maxHeight) {
        if (actualWidth <= maxWidth && actualHeight <= maxHeight) {
            return new int[]{actualWidth, actualHeight};
        }
        double ratio = Math.min((double) maxWidth / actualWidth, (double) maxHeight / actualHeight);
        int targetWidth = (int) Math.round(actualWidth * ratio);
        int targetHeight = (int) Math.round(actualHeight * ratio);
        return new int[]{Math.max(1, targetWidth), Math.max(1, targetHeight)};
    }

    public static String compressImageToBase64(Context context, Uri uri, int maxWidth, int maxHeight, int quality) throws IOException {
        Bitmap bitmap = decodeSampledBitmapFromUri(context, uri, maxWidth, maxHeight);
        if (bitmap == null) {
            throw new IOException("Không thể đọc và giải mã ảnh từ Uri");
        }
        try {
            return compressBitmapToBase64(bitmap, quality);
        } finally {
            bitmap.recycle();
        }
    }

    public static String compressBitmapToBase64(Bitmap bitmap, int quality) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream);
        byte[] byteArray = outputStream.toByteArray();
        return Base64.encodeToString(byteArray, Base64.NO_WRAP);
    }

    public static File compressImageToFile(Context context, Uri uri, File outputFile, int maxWidth, int maxHeight, int quality) throws IOException {
        Bitmap bitmap = decodeSampledBitmapFromUri(context, uri, maxWidth, maxHeight);
        if (bitmap == null) {
            throw new IOException("Không thể đọc và giải mã ảnh từ Uri");
        }
        try {
            try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos);
                fos.flush();
            }
            return outputFile;
        } finally {
            bitmap.recycle();
        }
    }

    private static Bitmap decodeSampledBitmapFromUri(Context context, Uri uri, int reqWidth, int reqHeight) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;

        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(is, null, options);
        }

        options.inSampleSize = calculateInSampleSize(options.outWidth, options.outHeight, reqWidth, reqHeight);
        options.inJustDecodeBounds = false;

        Bitmap sampledBitmap;
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            sampledBitmap = BitmapFactory.decodeStream(is, null, options);
        }

        if (sampledBitmap == null) {
            return null;
        }

        int[] targetDims = calculateScaledDimensions(sampledBitmap.getWidth(), sampledBitmap.getHeight(), reqWidth, reqHeight);
        if (sampledBitmap.getWidth() == targetDims[0] && sampledBitmap.getHeight() == targetDims[1]) {
            return sampledBitmap;
        }

        Bitmap scaledBitmap = Bitmap.createScaledBitmap(sampledBitmap, targetDims[0], targetDims[1], true);
        if (scaledBitmap != sampledBitmap) {
            sampledBitmap.recycle();
        }
        return scaledBitmap;
    }
}
