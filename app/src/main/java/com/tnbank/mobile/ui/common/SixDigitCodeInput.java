package com.tnbank.mobile.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.InputFilter;
import android.text.InputType;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.core.content.ContextCompat;

import com.tnbank.mobile.R;

/** Accessible single-field OTP/PIN input rendered as six modern code cells. */
public final class SixDigitCodeInput extends AppCompatEditText {
    private static final int DIGITS = 6;
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint digitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SixDigitCodeInput(@NonNull Context context) { this(context, null); }

    public SixDigitCodeInput(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        setFilters(new InputFilter[]{new InputFilter.LengthFilter(DIGITS)});
        setBackground(null);
        setCursorVisible(false);
        setSingleLine(true);
        setTextColor(0x00000000);
        setHintTextColor(0x00000000);
        setPadding(0, dp(4), 0, dp(4));
        setMinHeight(dp(64));
        setContentDescription(context.getString(R.string.six_digit_code_accessibility));
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.5f));
        digitPaint.setTextAlign(Paint.Align.CENTER);
        digitPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    }

    @Override protected void onTextChanged(CharSequence text, int start, int before, int count) {
        super.onTextChanged(text, start, before, count);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        float gap = dp(8);
        float cellWidth = (width - gap * (DIGITS - 1)) / DIGITS;
        float cellHeight = Math.min(dp(56), height - dp(8));
        float top = (height - cellHeight) / 2f;
        int length = getText() == null ? 0 : getText().length();
        for (int index = 0; index < DIGITS; index++) {
            float left = index * (cellWidth + gap);
            RectF cell = new RectF(left, top, left + cellWidth, top + cellHeight);
            boolean active = isFocused() && index == Math.min(length, DIGITS - 1);
            boolean filled = index < length;
            fillPaint.setColor(ContextCompat.getColor(getContext(), filled
                    ? R.color.tnbank_mint : R.color.tnbank_surface_container));
            strokePaint.setColor(ContextCompat.getColor(getContext(), active
                    ? R.color.tnbank_teal : R.color.tnbank_outline_variant));
            canvas.drawRoundRect(cell, dp(12), dp(12), fillPaint);
            canvas.drawRoundRect(cell, dp(12), dp(12), strokePaint);
            if (filled) {
                digitPaint.setColor(ContextCompat.getColor(getContext(), R.color.tnbank_navy));
                digitPaint.setTextSize(dp(22));
                Paint.FontMetrics metrics = digitPaint.getFontMetrics();
                float baseline = cell.centerY() - (metrics.ascent + metrics.descent) / 2f;
                canvas.drawText("•", cell.centerX(), baseline, digitPaint);
            }
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
