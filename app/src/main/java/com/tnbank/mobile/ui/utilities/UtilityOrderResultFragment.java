package com.tnbank.mobile.ui.utilities;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.databinding.FragmentUtilityOrderResultBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.UtilityOrder;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;

/** Server-authoritative result screen used after the untrusted browser return. */
public final class UtilityOrderResultFragment extends Fragment {
    private FragmentUtilityOrderResultBinding binding;
    private String orderId;
    private final Handler pollHandler = new Handler(Looper.getMainLooper());
    private boolean pending;
    private final Runnable pollTask = new Runnable() {
        @Override public void run() {
            if (binding == null || !pending || !isResumed()) return;
            load(false);
        }
    };

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentUtilityOrderResultBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        orderId = getArguments() == null ? "" : getArguments().getString("orderId", "");
        binding.refreshButton.setOnClickListener(v -> reconcile());
        binding.cancelButton.setOnClickListener(v -> cancel());
        binding.doneButton.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.utilitiesFragment));
        load(true);
    }

    private void cancel() {
        setLoading(true);
        AppContainer.getUtilityRepository().cancel(orderId, new ResultCallback<UtilityOrder>() {
            @Override public void onSuccess(UtilityOrder order) { render(order); }
            @Override public void onError(AppError error) { fail(error); }
        });
    }

    private void load(boolean reconcilePending) {
        setLoading(true);
        AppContainer.getUtilityRepository().getOrder(orderId, new ResultCallback<UtilityOrder>() {
            @Override public void onSuccess(UtilityOrder order) {
                render(order);
                if (reconcilePending && "VNPAY".equals(order.getPaymentMethod())
                        && "PAYMENT_PENDING".equals(order.getStatus())) reconcile();
            }
            @Override public void onError(AppError error) { fail(error); }
        });
    }

    private void reconcile() {
        setLoading(true);
        AppContainer.getUtilityRepository().reconcileVnPay(orderId, new ResultCallback<UtilityOrder>() {
            @Override public void onSuccess(UtilityOrder order) { render(order); }
            @Override public void onError(AppError error) { fail(error); }
        });
    }

    private void render(UtilityOrder order) {
        setLoading(false);
        boolean success = "COMPLETED".equals(order.getStatus());
        boolean failed = "FAILED".equals(order.getStatus());
        boolean refundPending = "REFUND_PENDING".equals(order.getStatus());
        boolean cancelled = "CANCELLED".equals(order.getStatus());
        pending = "PAYMENT_PENDING".equals(order.getStatus()) || "PENDING_2FA".equals(order.getStatus());
        binding.resultTitle.setText(success ? "Thanh toán thành công" : refundPending
                ? "Đã thanh toán • Đang chờ hoàn tiền" : cancelled ? "Đơn đã hủy" : failed
                ? "Thanh toán chưa thành công" : "Giao dịch đang được xác nhận");
        binding.resultAmount.setText(AccountDisplayRules.formatVnd(order.getAmountMinor()));
        binding.resultIcon.setImageResource(success ? R.drawable.ic_feedback_success
                : failed ? R.drawable.ic_feedback_error : R.drawable.ic_feedback_info);
        binding.resultDetail.setText("Dịch vụ: " + order.getItemName() + "\nNhà cung cấp: "
                + order.getProviderName() + "\nPhương thức: " + ("VNPAY".equals(order.getPaymentMethod())
                ? "VNPay Sandbox" : "Tài khoản TNBANK") + "\nMã đơn: " + order.getOrderId()
                + (order.getProviderTransactionNo().isEmpty() ? "" : "\nMã VNPay: " + order.getProviderTransactionNo()));
        binding.refreshButton.setVisibility(success || failed || cancelled ? View.GONE : View.VISIBLE);
        binding.cancelButton.setVisibility("PENDING_2FA".equals(order.getStatus()) ? View.VISIBLE : View.GONE);
        binding.sandboxBadge.setVisibility(success ? View.VISIBLE : View.GONE);
        binding.orderQr.setVisibility(success ? View.VISIBLE : View.GONE);
        binding.orderTimeline.setVisibility(success && "ECOMMERCE".equals(order.getCategory())
                ? View.VISIBLE : View.GONE);
        if (success) {
            try {
                binding.orderQr.setImageBitmap(QrCodeRenderer.render(
                        "tnbank://utilities/order/" + order.getOrderId(), 440));
                binding.sandboxBadge.setText(sandboxLabel(order.getCategory()));
            } catch (com.google.zxing.WriterException error) {
                binding.orderQr.setVisibility(View.GONE);
            }
        }
        schedulePoll();
    }

    private void schedulePoll() {
        pollHandler.removeCallbacks(pollTask);
        if (pending && isResumed()) pollHandler.postDelayed(pollTask, 4_000L);
    }

    @Override public void onResume() { super.onResume(); schedulePoll(); }
    @Override public void onPause() { pollHandler.removeCallbacks(pollTask); super.onPause(); }

    private static String sandboxLabel(String category) {
        switch (category) {
            case "FLIGHT": return "SANDBOX • PNR / BOARDING PASS";
            case "MOVIE": return "SANDBOX • VÉ XEM PHIM";
            case "HOTEL": return "SANDBOX • VOUCHER LƯU TRÚ";
            case "ECOMMERCE": return "SANDBOX • MÃ THEO DÕI ĐƠN";
            default: return "SANDBOX • BIÊN NHẬN";
        }
    }

    private void fail(AppError error) {
        setLoading(false); binding.errorText.setVisibility(View.VISIBLE);
        binding.errorText.setText(error.getUserMessage());
    }
    private void setLoading(boolean value) { binding.progress.setVisibility(value ? View.VISIBLE : View.GONE); }
    @Override public void onDestroyView() {
        pollHandler.removeCallbacks(pollTask); binding = null; super.onDestroyView();
    }
}
