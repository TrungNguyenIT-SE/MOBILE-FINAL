package com.tnbank.mobile.ui.accounts;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.tnbank.mobile.R;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.BankAccount;

/** Creates one consistent, premium account card for Home and the Accounts screen. */
public final class AccountCardFactory {
    private AccountCardFactory() { }

    @NonNull
    public static MaterialCardView create(
            @NonNull Context context,
            @NonNull BankAccount account,
            @NonNull String accountNumber,
            @NonNull String formattedAmount
    ) {
        int background = backgroundFor(account.getType());
        int icon = iconFor(account.getType());
        boolean mortgage = "MORTGAGE".equals(account.getType());

        MaterialCardView card = new MaterialCardView(context);
        card.setRadius(dp(context, 24));
        card.setCardElevation(dp(context, 5));
        card.setCardBackgroundColor(Color.TRANSPARENT);
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(context.getString(R.string.account_accessibility_summary,
                AccountDisplayRules.typeLabel(account.getType()),
                AccountDisplayRules.statusLabel(account.getStatus()),
                accountNumber,
                mortgage ? context.getString(R.string.mortgage_card_action) : formattedAmount));

        FrameLayout canvas = new FrameLayout(context);
        canvas.setBackground(ContextCompat.getDrawable(context, background));
        canvas.setPadding(dp(context, 20), dp(context, 18), dp(context, 20), dp(context, 18));

        ImageView watermark = new ImageView(context);
        watermark.setImageResource(icon);
        watermark.setAlpha(0.10f);
        watermark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams watermarkParams = new FrameLayout.LayoutParams(
                dp(context, 132), dp(context, 132), Gravity.END | Gravity.BOTTOM);
        watermarkParams.rightMargin = -dp(context, 22);
        watermarkParams.bottomMargin = -dp(context, 28);
        watermark.setLayoutParams(watermarkParams);
        canvas.addView(watermark);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout iconPlate = new FrameLayout(context);
        iconPlate.setBackground(translucentRounded(0x30FFFFFF, dp(context, 14)));
        LinearLayout.LayoutParams iconPlateParams = new LinearLayout.LayoutParams(
                dp(context, 46), dp(context, 46));
        iconPlate.setLayoutParams(iconPlateParams);
        ImageView iconView = new ImageView(context);
        iconView.setImageResource(icon);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                dp(context, 25), dp(context, 25), Gravity.CENTER);
        iconView.setLayoutParams(iconParams);
        iconPlate.addView(iconView);
        header.addView(iconPlate);

        LinearLayout titles = new LinearLayout(context);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(context, 12);
        titles.setLayoutParams(titleParams);
        TextView bank = label(context, context.getString(R.string.account_card_bank_label), 11, 0xBFFFFFFF, true);
        bank.setLetterSpacing(0.12f);
        titles.addView(bank);
        TextView type = label(context, AccountDisplayRules.typeLabel(account.getType()), 17, Color.WHITE, true);
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typeParams.topMargin = dp(context, 2);
        type.setLayoutParams(typeParams);
        titles.addView(type);
        header.addView(titles);

        TextView status = label(context, AccountDisplayRules.statusLabel(account.getStatus()),
                11, Color.WHITE, true);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(context, 10), dp(context, 6), dp(context, 10), dp(context, 6));
        status.setBackground(translucentRounded(0x26FFFFFF, dp(context, 20)));
        header.addView(status);
        content.addView(header);

        TextView caption = label(context, context.getString(mortgage
                ? R.string.mortgage_card_caption : balanceCaptionFor(account.getType())),
                12, 0xCFFFFFFF, false);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        captionParams.topMargin = dp(context, 24);
        caption.setLayoutParams(captionParams);
        content.addView(caption);

        TextView primary = label(context, mortgage
                ? context.getString(R.string.mortgage_card_action) : formattedAmount,
                mortgage ? 19 : 27, Color.WHITE, true);
        LinearLayout.LayoutParams primaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        primaryParams.topMargin = dp(context, 3);
        primary.setLayoutParams(primaryParams);
        content.addView(primary);

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(context, 22);
        footer.setLayoutParams(footerParams);
        TextView number = label(context, accountNumber, 13, 0xD9FFFFFF, false);
        number.setLetterSpacing(0.08f);
        footer.addView(number, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView action = label(context, context.getString(R.string.account_card_detail_action),
                12, Color.WHITE, true);
        footer.addView(action);
        content.addView(footer);

        canvas.addView(content);
        card.addView(canvas);
        return card;
    }

    private static TextView label(Context context, String value, int sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        if (bold) view.setTypeface(view.getTypeface(), Typeface.BOLD);
        return view;
    }

    private static GradientDrawable translucentRounded(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    static int backgroundFor(String type) {
        if ("SAVING".equals(type)) return R.drawable.bg_account_card_saving;
        if ("MORTGAGE".equals(type)) return R.drawable.bg_account_card_mortgage;
        return R.drawable.bg_account_card_checking;
    }

    private static int iconFor(String type) {
        if ("SAVING".equals(type)) return R.drawable.ic_account_saving;
        if ("MORTGAGE".equals(type)) return R.drawable.ic_account_mortgage;
        return R.drawable.ic_account_checking;
    }

    private static int balanceCaptionFor(String type) {
        return "SAVING".equals(type) ? R.string.saving_card_balance : R.string.checking_card_balance;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
