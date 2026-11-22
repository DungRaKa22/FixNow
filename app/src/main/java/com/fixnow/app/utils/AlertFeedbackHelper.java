package com.fixnow.app.utils;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import androidx.annotation.NonNull;

import com.fixnow.app.R;

/**
 * Plays custom FixNow chime sound effects and gentle haptic feedback
 * while respecting the device ringer mode (normal / vibrate / silent).
 */
public class AlertFeedbackHelper {

    private static final float SOUND_VOLUME = 0.85f;
    private static final long VIBRATE_QUOTE_MS = 75L;
    private static final long VIBRATE_SUCCESS_MS = 110L;

    private final Context appContext;
    private SoundPool soundPool;
    private int quoteSoundId = 0;
    private int successSoundId = 0;
    private boolean quoteLoaded = false;
    private boolean successLoaded = false;
    private int pendingSoundId = 0;
    private boolean released = false;

    public AlertFeedbackHelper(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        initSoundPool();
    }

    private void initSoundPool() {
        try {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();

            soundPool = new SoundPool.Builder()
                    .setMaxStreams(2)
                    .setAudioAttributes(attributes)
                    .build();

            soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
                if (released || status != 0) {
                    return;
                }
                if (sampleId == quoteSoundId) {
                    quoteLoaded = true;
                } else if (sampleId == successSoundId) {
                    successLoaded = true;
                }
                if (pendingSoundId == sampleId) {
                    pendingSoundId = 0;
                    if (getRingerMode() == AudioManager.RINGER_MODE_NORMAL) {
                        playLoadedSound(sampleId);
                    }
                }
            });

            quoteSoundId = soundPool.load(appContext, R.raw.sfx_fixnow_quote, 1);
            successSoundId = soundPool.load(appContext, R.raw.sfx_fixnow_success, 1);
        } catch (Exception ignored) {
            soundPool = null;
        }
    }

    public void playQuoteAlert() {
        playAlert(quoteSoundId, quoteLoaded, VIBRATE_QUOTE_MS);
    }

    public void playSuccessAlert() {
        playAlert(successSoundId, successLoaded, VIBRATE_SUCCESS_MS);
    }

    private void playAlert(int soundId, boolean isLoaded, long vibrateDurationMs) {
        if (released) {
            return;
        }
        int ringerMode = getRingerMode();
        if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
            return;
        }
        if (ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            triggerSound(soundId, isLoaded);
            vibrateGently(vibrateDurationMs);
        } else if (ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
            vibrateGently(vibrateDurationMs);
        }
    }

    private int getRingerMode() {
        try {
            AudioManager audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager != null) {
                return audioManager.getRingerMode();
            }
        } catch (Exception ignored) {
            // Fall back to normal mode if AudioManager is unavailable
        }
        return AudioManager.RINGER_MODE_NORMAL;
    }

    private void triggerSound(int soundId, boolean isLoaded) {
        if (soundPool == null || soundId == 0) {
            return;
        }
        if (isLoaded) {
            playLoadedSound(soundId);
        } else {
            pendingSoundId = soundId;
        }
    }

    private void playLoadedSound(int soundId) {
        if (released || soundPool == null || soundId == 0) {
            return;
        }
        try {
            soundPool.play(soundId, SOUND_VOLUME, SOUND_VOLUME, 1, 0, 1.0f);
        } catch (Exception ignored) {
            // Ignore audio playback errors on devices without audio output
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrateGently(long durationMs) {
        try {
            Vibrator vibrator = getVibrator();
            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(durationMs);
            }
        } catch (Exception ignored) {
            // Defensively ignore permission or hardware vibration failures
        }
    }

    @SuppressWarnings("deprecation")
    private Vibrator getVibrator() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vibratorManager =
                    (VibratorManager) appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return vibratorManager != null ? vibratorManager.getDefaultVibrator() : null;
        }
        return (Vibrator) appContext.getSystemService(Context.VIBRATOR_SERVICE);
    }

    public void release() {
        if (released) {
            return;
        }
        released = true;
        pendingSoundId = 0;
        quoteLoaded = false;
        successLoaded = false;
        if (soundPool != null) {
            try {
                soundPool.release();
            } catch (Exception ignored) {
                // Ignore release errors
            }
            soundPool = null;
        }
    }
}
