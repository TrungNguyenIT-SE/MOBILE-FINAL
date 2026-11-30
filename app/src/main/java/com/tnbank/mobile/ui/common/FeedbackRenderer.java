package com.tnbank.mobile.ui.common;

import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.tnbank.mobile.R;

/** Consistent visual and accessible feedback for business and network states. */
public final class FeedbackRenderer {
    private FeedbackRenderer() {}

    public static void error(@NonNull TextView view, CharSequence message) {
        show(view, R.string.feedback_error_title, message, R.drawable.bg_feedback_error,
                R.drawable.ic_feedback_error, R.color.tnbank_on_error_container, true);
    }

    public static void error(@NonNull TextView view, @StringRes int message) {
        error(view, view.getContext().getString(message));
    }

    public static void success(@NonNull TextView view, CharSequence message) {
        show(view, R.string.feedback_success_title, message, R.drawable.bg_feedback_success,
                R.drawable.ic_feedback_success, R.color.tnbank_on_success_container, false);
    }

    public static void success(@NonNull TextView view, @StringRes int message) {
        success(view, view.getContext().getString(message));
    }

    public static void warning(@NonNull TextView view, CharSequence message) {
        show(view, R.string.feedback_warning_title, message, R.drawable.bg_feedback_warning,
                R.drawable.ic_feedback_warning, R.color.tnbank_on_warning_container, false);
    }

    public static void warning(@NonNull TextView view, @StringRes int message) {
        warning(view, view.getContext().getString(message));
    }

    public static void info(@NonNull TextView view, CharSequence message) {
        show(view, R.string.feedback_info_title, message, R.drawable.bg_feedback_info,
                R.drawable.ic_feedback_info, R.color.tnbank_text, false);
    }

    public static void info(@NonNull TextView view, @StringRes int message) {
        info(view, view.getContext().getString(message));
    }

    public static void hide(@NonNull TextView view) {
        view.setText("");
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
        view.setBackground(null);
        view.setVisibility(View.GONE);
    }

    private static void show(TextView view, @StringRes int titleResource, CharSequence rawMessage,
                             int background, int icon, int textColor, boolean assertive) {
        CharSequence message = rawMessage == null ? "" : rawMessage.toString().trim();
        String title = view.getContext().getString(titleResource);
        SpannableStringBuilder text = new SpannableStringBuilder(title);
        text.setSpan(new StyleSpan(Typeface.BOLD), 0, title.length(),
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (message.length() > 0) {
            text.append('\n').append(message);
        }
        int padding = dp(view, 16);
        view.setText(text);
        view.setTextColor(ContextCompat.getColor(view.getContext(), textColor));
        view.setBackgroundResource(background);
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        view.setCompoundDrawablePadding(dp(view, 12));
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(view, 72));
        view.setPadding(padding, padding, padding, padding);
        view.setLineSpacing(dp(view, 2), 1f);
        view.setAccessibilityLiveRegion(assertive
                ? View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE : View.ACCESSIBILITY_LIVE_REGION_POLITE);
        view.setContentDescription(title + (message.length() == 0 ? "" : ". " + message));
        view.setVisibility(View.VISIBLE);
        if (assertive && view.isLaidOut()) {
            view.announceForAccessibility(view.getContentDescription());
        }
    }

    private static int dp(TextView view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }
}
