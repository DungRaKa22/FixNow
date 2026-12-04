package com.fixnow.app.ui.technician;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityJobDetailQuoteBinding;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.JobDetailQuoteViewModel;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.UiMotionHelper;

import java.util.Locale;

public class JobDetailQuoteActivity extends AppCompatActivity {

    private static final String KEY_PLAYBACK_POSITION = "key_playback_position";
    private static final String KEY_PLAY_WHEN_READY = "key_play_when_ready";

    private ActivityJobDetailQuoteBinding binding;
    private JobDetailQuoteViewModel viewModel;

    private YeuCauSuaChua job;
    private double distanceKm = 1.0;

    private ExoPlayer exoPlayer;
    private long playbackPosition = 0L;
    private boolean playWhenReady = false;
    private String validVideoUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityJobDetailQuoteBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            playbackPosition = savedInstanceState.getLong(KEY_PLAYBACK_POSITION, 0L);
            playWhenReady = savedInstanceState.getBoolean(KEY_PLAY_WHEN_READY, false);
        }

        job = (YeuCauSuaChua) getIntent().getSerializableExtra("job");
        distanceKm = getIntent().getDoubleExtra("distanceKm", 1.0);

        if (job == null) {
            FixNowToast.showError(this, R.string.tech_quote_job_missing);
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(JobDetailQuoteViewModel.class);

        populateJobDetails();
        observeViewModel();
        setupListeners();
        viewModel.loadTechnicianProfile();

        if (viewModel.getPriceFeedback().getValue() == null) {
            evaluateCurrentPrice("");
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (validVideoUrl != null) {
            initializePlayer();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        releasePlayer();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (exoPlayer != null) {
            playbackPosition = Math.max(0L, exoPlayer.getCurrentPosition());
            playWhenReady = exoPlayer.getPlayWhenReady();
        }
        outState.putLong(KEY_PLAYBACK_POSITION, playbackPosition);
        outState.putBoolean(KEY_PLAY_WHEN_READY, playWhenReady);
    }

    private void initializePlayer() {
        if (exoPlayer != null || validVideoUrl == null || binding == null) {
            return;
        }
        exoPlayer = new ExoPlayer.Builder(this).build();
        binding.playerJobVideo.setPlayer(exoPlayer);
        exoPlayer.setMediaItem(MediaItem.fromUri(validVideoUrl));
        exoPlayer.setPlayWhenReady(playWhenReady);
        exoPlayer.seekTo(playbackPosition);
        exoPlayer.prepare();
    }

    private void releasePlayer() {
        if (exoPlayer != null) {
            playbackPosition = Math.max(0L, exoPlayer.getCurrentPosition());
            playWhenReady = exoPlayer.getPlayWhenReady();
            if (binding != null) {
                binding.playerJobVideo.setPlayer(null);
            }
            exoPlayer.release();
            exoPlayer = null;
        }
    }

    public static boolean isValidVideoUrl(@Nullable String url) {
        if (url == null) {
            return false;
        }
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return (lower.startsWith("https://") && trimmed.length() > "https://".length())
                || (lower.startsWith("http://") && trimmed.length() > "http://".length());
    }

    private void populateJobDetails() {
        NearbyJobAdapter.bindCategoryBadge(
                binding.cardCategoryBadge,
                binding.tvJobCategory,
                binding.ivCategoryIcon,
                job.getChuyenMon()
        );
        binding.tvJobDistance.setText("Cách " + distanceKm + " km");
        binding.tvJobAddress.setText(job.getDiaChiText() != null ? job.getDiaChiText() : "Địa chỉ liên hệ");
        binding.tvJobDesc.setText(job.getMoTaSuCo() != null ? job.getMoTaSuCo() : "");

        if (job.getDanhSachAnh() != null && !job.getDanhSachAnh().isEmpty()) {
            binding.cardJobPhoto.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(job.getDanhSachAnh().get(0))
                    .centerCrop()
                    .into(binding.ivJobDetailImage);
        } else {
            binding.cardJobPhoto.setVisibility(View.GONE);
        }

        if (isValidVideoUrl(job.getVideoUrl())) {
            validVideoUrl = job.getVideoUrl().trim();
            binding.cardJobVideo.setVisibility(View.VISIBLE);
        } else {
            validVideoUrl = null;
            binding.cardJobVideo.setVisibility(View.GONE);
        }

        if (job.getChanDoanAi() != null && job.getChanDoanAi().getEstimatedMaxPrice() > 0) {
            String priceRef = RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMinPrice()) + " – " +
                    RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMaxPrice());
            binding.tvAiPriceRef.setText(priceRef);
            String detected = job.getChanDoanAi().getDetectedIssue();
            if (detected != null && !detected.trim().isEmpty()) {
                binding.tvAiDetectedIssue.setText(detected.trim());
                binding.tvAiDetectedIssue.setVisibility(View.VISIBLE);
            } else {
                binding.tvAiDetectedIssue.setVisibility(View.GONE);
            }
            binding.cardAiRef.setVisibility(View.VISIBLE);
        } else {
            binding.cardAiRef.setVisibility(View.GONE);
        }
    }

    private void observeViewModel() {
        viewModel.getPriceFeedback().observe(this, this::applyPriceFeedback);

        viewModel.getQuotedPriceError().observe(this, error ->
                binding.tilQuotedPrice.setError(error)
        );

        viewModel.getIsSubmitting().observe(this, submitting ->
                setLoading(Boolean.TRUE.equals(submitting))
        );

        viewModel.getToastMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                if (message.contains("thành công") || message.contains("Đã gửi")) {
                    FixNowToast.showSuccess(this, message);
                } else {
                    FixNowToast.showError(this, message);
                }
                viewModel.clearToastMessage();
            }
        });

        viewModel.getSubmitSuccessQuoteId().observe(this, quoteId -> {
            if (quoteId != null) {
                viewModel.clearSubmitSuccessQuoteId();
                finish();
                UiMotionHelper.applyBackTransition(this);
            }
        });
    }

    private void setupListeners() {
        binding.toolbarJobQuote.setNavigationOnClickListener(v -> {
            finish();
            UiMotionHelper.applyBackTransition(this);
        });
        UiMotionHelper.attachPressScale(binding.btnSubmitQuotation);
        binding.btnSubmitQuotation.setOnClickListener(v -> submitQuote());

        binding.chipEta10.setOnClickListener(v -> binding.etEtaMinutes.setText("10"));
        binding.chipEta15.setOnClickListener(v -> binding.etEtaMinutes.setText("15"));
        binding.chipEta25.setOnClickListener(v -> binding.etEtaMinutes.setText("25"));
        binding.chipEta35.setOnClickListener(v -> binding.etEtaMinutes.setText("35"));

        binding.etQuotedPrice.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                evaluateCurrentPrice(s != null ? s.toString() : "");
            }
        });
    }

    private void evaluateCurrentPrice(String rawPrice) {
        long aiMin = (job != null && job.getChanDoanAi() != null)
                ? job.getChanDoanAi().getEstimatedMinPrice()
                : 0L;
        long aiMax = (job != null && job.getChanDoanAi() != null)
                ? job.getChanDoanAi().getEstimatedMaxPrice()
                : 0L;
        viewModel.evaluatePriceInput(rawPrice, aiMin, aiMax);
    }

    private void applyPriceFeedback(FixBotFeedbackHelper.QuotePriceFeedback feedback) {
        if (feedback == null) {
            return;
        }
        binding.tvFixBotAdvice.setText(feedback.message);

        int bgColor;
        int strokeColor;
        int textColor;
        int mascotRes;

        switch (feedback.level) {
            case IN_AI_RANGE:
                bgColor = ContextCompat.getColor(this, R.color.pill_success_bg);
                textColor = ContextCompat.getColor(this, R.color.pill_success_fg);
                strokeColor = ColorUtils.setAlphaComponent(textColor, 96);
                mascotRes = R.drawable.ic_mascot_fixbot_scan;
                break;
            case SLIGHTLY_HIGH:
                bgColor = ContextCompat.getColor(this, R.color.pill_warning_bg);
                textColor = ContextCompat.getColor(this, R.color.pill_warning_fg);
                strokeColor = ColorUtils.setAlphaComponent(textColor, 96);
                mascotRes = R.drawable.ic_mascot_fixbot_alert;
                break;
            case OVER_PRICE_ALERT:
                bgColor = ContextCompat.getColor(this, R.color.pill_danger_bg);
                textColor = ContextCompat.getColor(this, R.color.pill_danger_fg);
                strokeColor = ColorUtils.setAlphaComponent(textColor, 96);
                mascotRes = R.drawable.ic_mascot_fixbot_alert;
                break;
            case NO_AI_REF:
                bgColor = ContextCompat.getColor(this, R.color.surface_container);
                strokeColor = ContextCompat.getColor(this, R.color.outline_variant);
                textColor = ContextCompat.getColor(this, R.color.primary);
                mascotRes = R.drawable.ic_mascot_fixbot_scan;
                break;
            case EMPTY:
            default:
                bgColor = ContextCompat.getColor(this, R.color.surface_container_low);
                strokeColor = ContextCompat.getColor(this, R.color.surface_container_high);
                textColor = ContextCompat.getColor(this, R.color.text_secondary);
                mascotRes = R.drawable.ic_mascot_fixbot_scan;
                break;
        }

        binding.cardFixBotAdvisor.setCardBackgroundColor(bgColor);
        binding.cardFixBotAdvisor.setStrokeColor(strokeColor);
        binding.tvFixBotAdvice.setTextColor(textColor);
        binding.ivFixBotAdviceIcon.setImageResource(mascotRes);
    }

    private void submitQuote() {
        String priceStr = binding.etQuotedPrice.getText() != null
                ? binding.etQuotedPrice.getText().toString().trim()
                : "";
        String costDetails = binding.etCostDetails.getText() != null
                ? binding.etCostDetails.getText().toString().trim()
                : "";
        String etaStr = binding.etEtaMinutes.getText() != null
                ? binding.etEtaMinutes.getText().toString().trim()
                : "15";

        viewModel.submitQuotation(job, distanceKm, priceStr, costDetails, etaStr);
    }

    private void setLoading(boolean isLoading) {
        binding.progressSubmitQuote.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnSubmitQuotation.setEnabled(!isLoading);
        binding.btnSubmitQuotation.setText(isLoading ? "" : getString(R.string.cta_send_quote));
    }
}
