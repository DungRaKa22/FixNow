package com.fixnow.app.ui.common;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.fixnow.app.R;
import com.fixnow.app.databinding.BottomSheetNotificationsBinding;
import com.fixnow.app.databinding.ItemInAppNotificationBinding;
import com.fixnow.app.ui.customer.RequestTrackingActivity;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Branded Notification Center BottomSheet showing persisted FixNow notifications,
 * relative timestamps, unread dot indicators, Mark All Read, and deep links into
 * RequestTrackingActivity when targetRequestId is available.
 */
public class NotificationCenterBottomSheet extends BottomSheetDialogFragment {

    public interface OnInboxChangedListener {
        void onNotificationInboxChanged();
    }

    private BottomSheetNotificationsBinding binding;
    private NotificationListAdapter adapter;

    public static NotificationCenterBottomSheet newInstance() {
        return new NotificationCenterBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = BottomSheetNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new NotificationListAdapter(this::handleItemClick);
        binding.rvNotifications.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvNotifications.setAdapter(adapter);

        int maxListHeight = Math.round(getResources().getDisplayMetrics().heightPixels * 0.56f);
        binding.rvNotifications.addOnLayoutChangeListener((v, left, top, right, bottom, oldL, oldT, oldR, oldB) -> {
            if (v.getHeight() > maxListHeight) {
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                if (lp != null && lp.height != maxListHeight) {
                    lp.height = maxListHeight;
                    v.setLayoutParams(lp);
                }
            }
        });

        binding.btnMarkAllRead.setOnClickListener(v -> {
            Context context = getContext();
            if (context == null) {
                return;
            }
            NotificationInboxStore.markAllRead(context);
            reloadItems();
            notifyInboxChanged();
        });

        reloadItems();
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetDialog bottomSheetDialog = (BottomSheetDialog) dialog;
            FrameLayout bottomSheet = bottomSheetDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundColor(Color.TRANSPARENT);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void reloadItems() {
        Context context = getContext();
        if (context == null || binding == null) {
            return;
        }
        List<NotificationInboxStore.NotificationItem> items = NotificationInboxStore.getNotifications(context);
        int unreadCount = 0;
        for (NotificationInboxStore.NotificationItem item : items) {
            if (!item.read) {
                unreadCount++;
            }
        }

        if (items.isEmpty()) {
            binding.rvNotifications.setVisibility(View.GONE);
            binding.layoutEmptyNotifications.setVisibility(View.VISIBLE);
            binding.btnMarkAllRead.setVisibility(View.GONE);
            binding.tvNotificationsSubtitle.setText(R.string.notify_center_empty_title);
        } else {
            binding.rvNotifications.setVisibility(View.VISIBLE);
            binding.layoutEmptyNotifications.setVisibility(View.GONE);
            binding.btnMarkAllRead.setVisibility(unreadCount > 0 ? View.VISIBLE : View.GONE);
            if (unreadCount > 0) {
                binding.tvNotificationsSubtitle.setText(
                        getString(R.string.notify_center_unread_count, unreadCount)
                );
            } else {
                binding.tvNotificationsSubtitle.setText(R.string.notify_center_all_read);
            }
        }

        adapter.submitList(items);
    }

    private void handleItemClick(@NonNull NotificationInboxStore.NotificationItem item) {
        Context context = getContext();
        if (context == null) {
            return;
        }
        if (!item.read) {
            NotificationInboxStore.markRead(context, item.id);
            notifyInboxChanged();
        }
        if (item.targetRequestId != null && !item.targetRequestId.trim().isEmpty()) {
            Intent intent = new Intent(context, RequestTrackingActivity.class);
            intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, item.targetRequestId.trim());
            startActivity(intent);
            dismissAllowingStateLoss();
        } else {
            reloadItems();
        }
    }

    private void notifyInboxChanged() {
        if (getActivity() instanceof OnInboxChangedListener) {
            ((OnInboxChangedListener) getActivity()).onNotificationInboxChanged();
        }
    }

    @NonNull
    static String formatRelativeTime(@NonNull Context context, long timestamp, long nowMs) {
        if (timestamp <= 0L) {
            return context.getString(R.string.notify_time_just_now);
        }
        long diffMs = Math.max(0L, nowMs - timestamp);
        long minutes = diffMs / 60_000L;
        if (minutes < 1L) {
            return context.getString(R.string.notify_time_just_now);
        }
        if (minutes < 60L) {
            return context.getString(R.string.notify_time_minutes_ago, (int) minutes);
        }
        long hours = minutes / 60L;
        if (hours < 24L) {
            return context.getString(R.string.notify_time_hours_ago, (int) hours);
        }
        long days = hours / 24L;
        return context.getString(R.string.notify_time_days_ago, (int) days);
    }

    private interface OnItemClickListener {
        void onItemClick(@NonNull NotificationInboxStore.NotificationItem item);
    }

    private static final class NotificationListAdapter
            extends RecyclerView.Adapter<NotificationListAdapter.NotificationViewHolder> {

        private final List<NotificationInboxStore.NotificationItem> items = new ArrayList<>();
        private final OnItemClickListener listener;

        NotificationListAdapter(@NonNull OnItemClickListener listener) {
            this.listener = listener;
        }

        void submitList(@NonNull List<NotificationInboxStore.NotificationItem> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public NotificationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemInAppNotificationBinding itemBinding = ItemInAppNotificationBinding.inflate(
                    LayoutInflater.from(parent.getContext()),
                    parent,
                    false
            );
            return new NotificationViewHolder(itemBinding);
        }

        @Override
        public void onBindViewHolder(@NonNull NotificationViewHolder holder, int position) {
            holder.bind(items.get(position), listener);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static final class NotificationViewHolder extends RecyclerView.ViewHolder {
            private final ItemInAppNotificationBinding binding;

            NotificationViewHolder(@NonNull ItemInAppNotificationBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            void bind(
                    @NonNull NotificationInboxStore.NotificationItem item,
                    @NonNull OnItemClickListener listener
            ) {
                Context context = binding.getRoot().getContext();
                binding.tvItemTitle.setText(item.title);
                binding.tvItemMessage.setText(item.message);
                binding.tvItemTime.setText(formatRelativeTime(context, item.timestamp, System.currentTimeMillis()));

                binding.itemNotificationRoot.setBackgroundResource(
                        item.read ? R.drawable.bg_fixnow_item_read : R.drawable.bg_fixnow_item_unread
                );
                binding.viewUnreadDot.setVisibility(item.read ? View.GONE : View.VISIBLE);

                boolean hasTargetRequest = item.targetRequestId != null && !item.targetRequestId.trim().isEmpty();
                binding.tvItemActionHint.setVisibility(hasTargetRequest ? View.VISIBLE : View.GONE);

                applyTypeIcon(context, item.type);

                binding.itemNotificationRoot.setOnClickListener(v -> listener.onItemClick(item));
            }

            private void applyTypeIcon(@NonNull Context context, @Nullable String rawType) {
                String normalized = rawType == null ? "INFO" : rawType.trim().toUpperCase(Locale.ROOT);
                @DrawableRes int circleRes;
                @DrawableRes int iconRes;
                @ColorRes int tintRes = 0;

                switch (normalized) {
                    case "QUOTE":
                        circleRes = R.drawable.bg_fixnow_icon_circle_quote;
                        iconRes = R.drawable.ic_mascot_fixbot_wave;
                        break;
                    case "JOB":
                        circleRes = R.drawable.bg_fixnow_icon_circle_job;
                        iconRes = R.drawable.ic_mascot_fixbot_radar;
                        break;
                    case "SUCCESS":
                        circleRes = R.drawable.bg_fixnow_icon_circle_success;
                        iconRes = R.drawable.ic_check_circle;
                        tintRes = R.color.pill_success_fg;
                        break;
                    case "WARNING":
                        circleRes = R.drawable.bg_fixnow_icon_circle_warning;
                        iconRes = R.drawable.ic_warning_triangle;
                        tintRes = R.color.pill_warning_fg;
                        break;
                    case "INFO":
                    default:
                        circleRes = R.drawable.bg_fixnow_icon_circle_info;
                        iconRes = R.drawable.ic_bell;
                        tintRes = R.color.primary;
                        break;
                }

                binding.flItemIconBg.setBackgroundResource(circleRes);
                binding.ivItemIcon.setImageResource(iconRes);
                if (tintRes != 0) {
                    ImageViewCompat.setImageTintList(
                            binding.ivItemIcon,
                            ColorStateList.valueOf(ContextCompat.getColor(context, tintRes))
                    );
                } else {
                    ImageViewCompat.setImageTintList(binding.ivItemIcon, null);
                }
            }
        }
    }
}
