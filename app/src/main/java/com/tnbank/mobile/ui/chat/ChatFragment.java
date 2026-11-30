package com.tnbank.mobile.ui.chat;

import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.util.TypedValue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.button.MaterialButton;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentChatBinding;
import com.tnbank.mobile.domain.model.ChatMessage;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;

public final class ChatFragment extends Fragment {
    private FragmentChatBinding binding;
    private ChatViewModel viewModel;
    private int renderedMessageCount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentChatBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        binding.chatSend.setOnClickListener(ignored -> send());
        binding.chatRetry.setOnClickListener(ignored -> viewModel.retry());
        binding.suggestTransfer.setOnClickListener(ignored -> sendSuggestion(R.string.chat_suggestion_transfer));
        binding.suggestBills.setOnClickListener(ignored -> sendSuggestion(R.string.chat_suggestion_bills));
        binding.suggestBranches.setOnClickListener(ignored -> sendSuggestion(R.string.chat_suggestion_branches));
        binding.chatInput.setOnEditorActionListener((input, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                send();
                return true;
            }
            return false;
        });
        binding.chatInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                binding.chatSend.setEnabled(s != null && !s.toString().trim().isEmpty());
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    }

    private void send() {
        String message = binding.chatInput.getText() == null
                ? "" : binding.chatInput.getText().toString().trim();
        if (message.isEmpty()) return;
        binding.chatInput.setText("");
        viewModel.send(message);
    }

    private void sendSuggestion(int stringId) {
        binding.chatInput.setText("");
        viewModel.send(getString(stringId));
    }

    private void render(ChatViewModel.State state) {
        binding.chatProgress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
        binding.chatSend.setEnabled(!state.loading && binding.chatInput.getText() != null
                && !binding.chatInput.getText().toString().trim().isEmpty());
        binding.chatError.setText(state.error.isEmpty() ? ""
                : getString(R.string.error_message_format, state.error));
        binding.chatError.setVisibility(state.error.isEmpty() ? View.GONE : View.VISIBLE);
        binding.chatRetry.setVisibility(state.error.isEmpty() ? View.GONE : View.VISIBLE);
        binding.chatMessages.removeAllViews();
        if (state.messages.isEmpty()) binding.chatMessages.addView(binding.chatEmpty);
        for (ChatMessage message : state.messages) addMessage(message);

        if (state.messages.size() > renderedMessageCount) {
            ChatMessage latest = state.messages.get(state.messages.size() - 1);
            if (!"USER".equals(latest.getRole())) {
                binding.chatMessages.announceForAccessibility(getString(
                        R.string.chat_assistant_message_description, latest.getContent()));
            }
            binding.chatScroll.post(() -> binding.chatScroll.fullScroll(View.FOCUS_DOWN));
        }
        renderedMessageCount = state.messages.size();
    }

    private void addMessage(ChatMessage message) {
        boolean user = "USER".equals(message.getRole());
        LinearLayout messageBlock = new LinearLayout(requireContext());
        messageBlock.setOrientation(LinearLayout.VERTICAL);
        messageBlock.setGravity(user ? Gravity.END : Gravity.START);

        TextView speakerLabel = new TextView(requireContext());
        speakerLabel.setText(user ? R.string.chat_you : R.string.chat_assistant);
        speakerLabel.setTextColor(ContextCompat.getColor(requireContext(),
                user ? R.color.tnbank_teal_dark : R.color.tnbank_navy));
        speakerLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        speakerLabel.setTypeface(speakerLabel.getTypeface(), android.graphics.Typeface.BOLD);
        speakerLabel.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams speakerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        speakerParams.setMargins(dp(8), 0, dp(8), dp(5));
        messageBlock.addView(speakerLabel, speakerParams);

        TextView bubble = new TextView(requireContext());
        bubble.setPadding(dp(16), dp(12), dp(16), dp(12));
        bubble.setText(message.getContent());
        bubble.setTextColor(ContextCompat.getColor(requireContext(),
                user ? R.color.tnbank_navy : R.color.tnbank_text));
        bubble.setContentDescription(getString(user ? R.string.chat_user_message_description
                : R.string.chat_assistant_message_description, message.getContent()));
        bubble.setTextIsSelectable(true);
        GradientDrawable background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(requireContext(),
                user ? R.color.tnbank_mint : R.color.tnbank_surface_variant));
        background.setCornerRadius(dp(16));
        bubble.setBackground(background);
        bubble.setMaxWidth(dp(300));
        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageBlock.addView(bubble, bubbleParams);

        if (meaningful(message.getDeepLink()) && meaningful(message.getLabel())) {
            MaterialButton action = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            action.setText(message.getLabel());
            action.setOnClickListener(view -> open(message.getDeepLink()));
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            actionParams.setMargins(0, dp(8), 0, 0);
            messageBlock.addView(action, actionParams);
        }

        LinearLayout.LayoutParams blockParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blockParams.setMargins(user ? dp(44) : 0, dp(8), user ? 0 : dp(44), dp(8));
        binding.chatMessages.addView(messageBlock, blockParams);
    }

    private static boolean meaningful(String value) {
        return value != null && !value.trim().isEmpty() && !"null".equalsIgnoreCase(value.trim());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void open(String deepLink) {
        try {
            NavController nav = NavHostFragment.findNavController(this);
            nav.navigate(Uri.parse(deepLink));
        } catch (IllegalArgumentException error) {
            binding.chatError.setText(R.string.chat_invalid_link);
            binding.chatError.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
