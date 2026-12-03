package com.tnbank.mobile.ui.utilities;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentUtilityFeatureBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.common.DateInputRules;
import com.tnbank.mobile.domain.common.UtilityInputRules;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.MovieSeat;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.domain.payment.VnPayUrlRules;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.security.FaceLivenessDialogFragment;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Shared secure checkout shell; subclasses only supply domain-specific presentation. */
public abstract class PremiumUtilityFragment extends Fragment {
    private FragmentUtilityFeatureBinding binding;
    private UtilityFeatureViewModel viewModel;
    private final List<BankAccount> accounts = new ArrayList<>();
    private final List<String> selectedSeats = new ArrayList<>();
    private final List<EditText> otpBoxes = new ArrayList<>();
    private final List<UtilityItem> allItems = new ArrayList<>();
    private final Map<String, EditText> domainInputs = new LinkedHashMap<>();
    private final Map<String, String> domainOptions = new LinkedHashMap<>();
    private UtilityItem selectedItem;
    private String lastItemsSignature = "";
    private boolean billLookedUp;
    private boolean returningFromVnPay;
    private int units = 1;
    private TextView unitsText;
    private TextView itemDetailText;
    private TextView searchResultText;
    private String itemSearchQuery = "";
    private String itemSortMode = "DEFAULT";
    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) showFaceScan(); else if (binding != null)
                    showStatus("Cần quyền camera để xác thực giao dịch từ 10 triệu.", false);
            });

    protected abstract String category();
    protected abstract String title();
    protected abstract String subtitle();
    protected abstract String referenceHint();

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentUtilityFeatureBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(UtilityFeatureViewModel.class);
        units = viewModel.savedUnits();
        selectedSeats.clear();
        selectedSeats.addAll(viewModel.savedSeats());
        binding.eyebrowText.setText("TNBANK • " + categoryLabel());
        binding.titleText.setText(title());
        binding.subtitleText.setText(subtitle());
        binding.referenceLayout.setHint(referenceHint());
        boolean dated = "FLIGHT".equals(category()) || "HOTEL".equals(category());
        binding.dateButton.setVisibility(dated ? View.VISIBLE : View.GONE);
        binding.secondaryDateButton.setVisibility("HOTEL".equals(category()) ? View.VISIBLE : View.GONE);
        binding.seatSection.setVisibility("MOVIE".equals(category()) ? View.VISIBLE : View.GONE);
        setupDomainPanel();
        binding.dateButton.setOnClickListener(v -> pickDate(false));
        binding.secondaryDateButton.setOnClickListener(v -> pickDate(true));
        if (!viewModel.savedDate().isEmpty()) binding.dateButton.setText(viewModel.savedDate());
        if (!viewModel.savedEndDate().isEmpty()) binding.secondaryDateButton.setText(viewModel.savedEndDate());
        if (!viewModel.savedReference().isEmpty()) binding.referenceInput.setText(viewModel.savedReference());
        binding.vnpayPayment.setChecked("VNPAY".equals(viewModel.savedPayment()));
        binding.referenceInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            public void onTextChanged(CharSequence s,int start,int before,int count) { saveDraft(); }
            public void afterTextChanged(android.text.Editable value) { }
        });
        binding.continueButton.setOnClickListener(v -> prepare());
        binding.confirmButton.setOnClickListener(v -> confirm());
        binding.paymentMethodGroup.setOnCheckedChangeListener((group, checked) ->
        { binding.accountSpinner.setVisibility(checked == R.id.internalPayment ? View.VISIBLE : View.GONE); saveDraft(); });
        createOtpBoxes();
        getParentFragmentManager().setFragmentResultListener(FaceLivenessDialogFragment.RESULT_KEY,
                getViewLifecycleOwner(), (key, result) -> {
                    if (result.getBoolean(FaceLivenessDialogFragment.RESULT_PASSED, false)) {
                        viewModel.verifyFace(result.getFloatArray(FaceLivenessDialogFragment.RESULT_EMBEDDING));
                    }
                });
        viewModel.getFaceRequired().observe(getViewLifecycleOwner(), required -> {
            if (Boolean.TRUE.equals(required)) requestFaceScan();
        });
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.load(category());
    }

    private void render(UtilityFeatureViewModel.State state) {
        binding.continueButton.setEnabled(!state.loading);
        binding.confirmButton.setEnabled(!state.loading);
        if (!state.error.isEmpty()) showStatus(state.error, false);
        updateAccounts(state.accounts);
        updateItems(state.items);
        if ("MOVIE".equals(category())) updateSeats(state.seats);
        if (state.billQuote != null && !billLookedUp) {
            billLookedUp = true;
            binding.amountInput.setText(String.valueOf(state.billQuote.getAmountMinor()));
            binding.amountInput.setEnabled(false);
            binding.continueButton.setText("Tiếp tục thanh toán");
            showStatus("Đã xác thực hóa đơn: " + state.billQuote.getItemName() + " • "
                    + money(state.billQuote.getAmountMinor()), true);
        }
        if (state.order != null && state.otp != null) {
            binding.otpCard.setVisibility(View.VISIBLE);
            binding.orderSummary.setText(state.order.getItemName() + "\n"
                    + money(state.order.getAmountMinor()) + " • " + paymentLabel(state.order.getPaymentMethod())
                    + (state.otp.getDemoCode().isEmpty() ? "" : "\nMã OTP Sandbox: " + state.otp.getDemoCode()));
        }
        if (state.vnPayPayment != null && !state.vnPayPayment.getPaymentUrl().isEmpty()) {
            String paymentUrl = state.vnPayPayment.getPaymentUrl();
            if (VnPayUrlRules.isTrustedPaymentUrl(paymentUrl)) {
                binding.openVnPayButton.setVisibility(View.VISIBLE);
                binding.openVnPayButton.setOnClickListener(v -> {
                    returningFromVnPay = true;
                    new CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(
                            requireContext(), android.net.Uri.parse(paymentUrl));
                });
                showStatus("Đơn đã được ký an toàn. Mở VNPay Sandbox để hoàn tất.", true);
            } else {
                binding.openVnPayButton.setVisibility(View.GONE);
                showStatus("TNBANK đã chặn URL thanh toán không thuộc VNPay Sandbox.", false);
            }
        }
        if (state.order != null && "COMPLETED".equals(state.order.getStatus())) {
            binding.otpCard.setVisibility(View.GONE);
            showStatus("Thanh toán thành công\n" + money(state.order.getAmountMinor())
                    + "\nMã giao dịch: " + state.order.getTransactionId(), true);
        }
        if (state.order != null && "PAYMENT_PENDING".equals(state.order.getStatus())) {
            showStatus("VNPay đang xử lý. TNBANK sẽ đối soát trạng thái từ máy chủ.", true);
        }
        if (state.order != null && "REFUND_PENDING".equals(state.order.getStatus())) {
            binding.otpCard.setVisibility(View.GONE);
            showStatus("Giao dịch cần đối soát/hoàn tiền. TNBANK chưa ghi nhận dịch vụ hoàn tất.", false);
        }
    }

    private void updateAccounts(List<BankAccount> next) {
        if (next.size() == accounts.size() && !accounts.isEmpty()) return;
        accounts.clear();
        List<String> labels = new ArrayList<>();
        for (BankAccount account : next) if ("ACTIVE".equals(account.getStatus())) {
            accounts.add(account);
            labels.add(AccountDisplayRules.maskAccountNumber(account.getAccountNumber()) + "  •  "
                    + AccountDisplayRules.formatVnd(account.getBalanceMinor()));
        }
        binding.accountSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, labels));
    }

    private void updateItems(List<UtilityItem> items) {
        StringBuilder signature = new StringBuilder();
        for (UtilityItem item : items) signature.append(item.getId()).append('|');
        if (signature.toString().equals(lastItemsSignature)) return;
        lastItemsSignature = signature.toString();
        allItems.clear();
        allItems.addAll(items);
        renderItems();
    }

    private void renderItems() {
        List<UtilityItem> visible = new ArrayList<>();
        String query = normalizeSearch(itemSearchQuery);
        for (UtilityItem item : allItems) {
            String searchable = normalizeSearch(item.getName() + " " + item.getProvider() + " " + item.getDetail());
            if (query.isEmpty() || searchable.contains(query)) visible.add(item);
        }
        if ("PRICE".equals(itemSortMode)) {
            visible.sort(Comparator.comparingLong(UtilityItem::getPriceMinor));
        } else if ("NAME".equals(itemSortMode)) {
            visible.sort(Comparator.comparing(UtilityItem::getName));
        }
        binding.itemGroup.removeAllViews();
        for (UtilityItem item : visible) {
            Chip chip = new Chip(requireContext());
            chip.setCheckable(true);
            chip.setText(item.getName() + (item.getBadge().isEmpty() ? "" : "  • " + item.getBadge()));
            chip.setContentDescription(item.getName() + ", " + item.getDetail());
            chip.setOnCheckedChangeListener((button, checked) -> { if (checked) selectItem(item); });
            binding.itemGroup.addView(chip);
            if (item.getId().equals(viewModel.savedItemId())) chip.setChecked(true);
        }
        if (searchResultText != null) {
            searchResultText.setText(visible.isEmpty() ? "Không tìm thấy kết quả phù hợp"
                    : "Tìm thấy " + visible.size() + " kết quả");
        }
    }

    private static String normalizeSearch(String value) {
        String normalized = java.text.Normalizer.normalize(value == null ? "" : value,
                java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return normalized.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT).trim();
    }

    private void selectItem(UtilityItem item) {
        boolean restoreMovieSelection = selectedItem == null
                && item.getId().equals(viewModel.savedItemId()) && !selectedSeats.isEmpty();
        selectedItem = item;
        if (itemDetailText != null) {
            itemDetailText.setVisibility(View.VISIBLE);
            itemDetailText.setText(item.getProvider() + "\n" + item.getName()
                    + (item.getDetail().isEmpty() ? "" : "\n" + item.getDetail())
                    + "\nGiá máy chủ: " + money(item.getPriceMinor()));
        }
        saveDraft();
        billLookedUp = false;
        binding.continueButton.setText("Kiểm tra và tiếp tục");
        binding.amountInput.setEnabled(item.getPriceMinor() == 0 && !"BILL".equals(category()));
        refreshAmount();
        if ("MOVIE".equals(category())) {
            if (!restoreMovieSelection) selectedSeats.clear();
            saveDraft();
            binding.seatGrid.removeAllViews();
            binding.seatSummary.setText("Đang tải sơ đồ ghế…");
            viewModel.loadMovieSeats(item.getId());
        }
    }

    private void updateSeats(List<MovieSeat> seats) {
        if (seats.isEmpty() || binding.seatGrid.getChildCount() > 0) return;
        for (MovieSeat seat : seats) {
            com.google.android.material.button.MaterialButton button =
                    new com.google.android.material.button.MaterialButton(requireContext());
            button.setText(seat.getCode());
            button.setTextSize(10f);
            button.setCheckable(true);
            button.setMinWidth(0); button.setMinimumWidth(0); button.setMinHeight(dp(44));
            button.setPadding(2, 0, 2, 0);
            button.setEnabled(seat.isSelectable());
            button.setContentDescription("Ghế " + seat.getCode() + ", " + seat.getType() + ", " + seat.getStatus());
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0; params.height = dp(48); params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(dp(2), dp(2), dp(2), dp(2)); button.setLayoutParams(params);
            button.setOnClickListener(v -> toggleSeat(seat.getCode(), button));
            button.setChecked(selectedSeats.contains(seat.getCode()));
            binding.seatGrid.addView(button);
        }
        if (!selectedSeats.isEmpty()) {
            binding.seatSummary.setText("Đã chọn: " + String.join(", ", selectedSeats));
            refreshAmount();
        }
    }

    private void toggleSeat(String code, com.google.android.material.button.MaterialButton button) {
        if (selectedSeats.remove(code)) {
            button.setChecked(false);
        } else if (selectedSeats.size() >= 8) {
            button.setChecked(false);
            showStatus("Mỗi đơn chỉ được chọn tối đa 8 ghế.", false);
            return;
        } else {
            selectedSeats.add(code);
            button.setChecked(true);
        }
        binding.seatSummary.setText(selectedSeats.isEmpty() ? "Chưa chọn ghế"
                : "Đã chọn: " + String.join(", ", selectedSeats));
        if (selectedItem != null) {
            binding.amountInput.setText(String.valueOf(selectedItem.getPriceMinor() * selectedSeats.size()));
        }
        saveDraft();
    }

    private void prepare() {
        if (selectedItem == null) { showStatus("Vui lòng chọn dịch vụ.", false); return; }
        String reference = text(binding.referenceInput);
        if (reference.isEmpty()) { binding.referenceLayout.setError("Vui lòng nhập " + referenceHint().toLowerCase()); return; }
        if (("HOTEL".equals(category()) && reference.length() > 24)
                || ("ECOMMERCE".equals(category()) && reference.length() > 40)) {
            binding.referenceLayout.setError("Thông tin quá dài"); return;
        }
        if (("HOTEL".equals(category()) || "ECOMMERCE".equals(category()))
                && reference.contains(";")) {
            binding.referenceLayout.setError("Thông tin không được chứa dấu chấm phẩy"); return;
        }
        if ("BILL".equals(category()) && !UtilityInputRules.isBillReference(reference)) {
            binding.referenceLayout.setError("Mã khách hàng không hợp lệ");
            return;
        }
        if ("MOBILE_TOPUP".equals(category())) {
            reference = UtilityInputRules.normalizePhone(reference);
            if (reference.isEmpty()) {
                binding.referenceLayout.setError("Số điện thoại Việt Nam không hợp lệ");
                return;
            }
            binding.referenceInput.setText(reference);
        }
        if ("FLIGHT".equals(category())) {
            reference = UtilityInputRules.normalizeRoute(reference);
            if (reference.isEmpty()) {
                binding.referenceLayout.setError("Hành trình phải có hai mã sân bay khác nhau");
                return;
            }
            binding.referenceInput.setText(reference.replace("->", " → "));
            String passengerName = domainInput("passengerName");
            String passengerDocument = domainInput("passengerDocument");
            LocalDate passengerDob;
            try { passengerDob = DateInputRules.parse(domainInput("passengerDob")); }
            catch (IllegalArgumentException error) {
                showStatus("Ngày sinh hành khách phải theo định dạng dd/MM/yyyy.", false); return;
            }
            if (passengerName.length() < 2 || passengerName.length() > 60) {
                showStatus("Vui lòng nhập họ tên hành khách hợp lệ.", false); return;
            }
            if (!passengerDob.isBefore(LocalDate.now())) {
                showStatus("Ngày sinh hành khách phải ở trong quá khứ.", false); return;
            }
            if (!passengerDocument.matches("[A-Za-z0-9-]{6,20}")) {
                showStatus("Giấy tờ phải có 6–20 ký tự chữ/số.", false); return;
            }
        }
        binding.referenceLayout.setError(null);
        if ("BILL".equals(category()) && !billLookedUp) {
            viewModel.lookupBill(selectedItem.getId(), reference);
            return;
        }
        if ("MOVIE".equals(category()) && selectedSeats.isEmpty()) {
            showStatus("Vui lòng chọn ít nhất một ghế còn trống.", false); return;
        }
        if ("MOVIE".equals(category()) && selectedSeats.size() > 8) {
            showStatus("Mỗi đơn chỉ được chọn tối đa 8 ghế.", false);
            return;
        }
        long amount;
        try { amount = Long.parseLong(text(binding.amountInput)); }
        catch (NumberFormatException error) { binding.amountLayout.setError("Số tiền không hợp lệ"); return; }
        binding.amountLayout.setError(null);
        String method = binding.vnpayPayment.isChecked() ? "VNPAY" : "TNBANK_ACCOUNT";
        if ("TNBANK_ACCOUNT".equals(method) && accounts.isEmpty()) {
            showStatus("Bạn chưa có tài khoản thanh toán đang hoạt động.", false); return;
        }
        String source = "TNBANK_ACCOUNT".equals(method)
                ? accounts.get(binding.accountSpinner.getSelectedItemPosition()).getId() : "";
        String datedReference = reference;
        if ("FLIGHT".equals(category()) || "HOTEL".equals(category())) {
            LocalDate start;
            try { start = DateInputRules.parse(binding.dateButton.getText().toString()); }
            catch (IllegalArgumentException error) { showStatus("Vui lòng chọn ngày hợp lệ.", false); return; }
            if (start.isBefore(LocalDate.now())) { showStatus("Ngày dịch vụ không được trong quá khứ.", false); return; }
            if ("FLIGHT".equals(category())) {
                datedReference += ";PASSENGERS:" + units + ";DATE:" + DateInputRules.formatDisplay(start)
                        + ";TRIP:" + optionCode("tripType") + ";CABIN:" + optionCode("cabin");
            } else {
                LocalDate end;
                try { end = DateInputRules.parse(binding.secondaryDateButton.getText().toString()); }
                catch (IllegalArgumentException error) { showStatus("Vui lòng chọn ngày trả phòng.", false); return; }
                if (!end.isAfter(start)) { showStatus("Ngày trả phòng phải sau ngày nhận phòng.", false); return; }
                units = Math.toIntExact(ChronoUnit.DAYS.between(start, end));
                amount = selectedItem.getPriceMinor() * units;
                binding.amountInput.setText(String.valueOf(amount));
                datedReference += ";NIGHTS:" + units + ";GUESTS:" + optionCode("guestCount")
                        + ";DEST:" + optionCode("hotelLocation") + ";CHECKIN:"
                        + DateInputRules.formatDisplay(start) + ";CHECKOUT:" + DateInputRules.formatDisplay(end);
            }
        }
        else if ("ECOMMERCE".equals(category())) datedReference += ";QTY:" + units
                + ";VARIANT:" + optionCode("variant") + ";DELIVERY:" + optionCode("shipping");
        viewModel.prepare(source, selectedItem, datedReference, amount, method, selectedSeats);
    }

    private String domainInput(String key) {
        EditText input = domainInputs.get(key);
        return input == null ? "" : text(input);
    }

    private String optionCode(String key) {
        String value = domainOptions.getOrDefault(key, "");
        String normalized = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
        return normalized.replaceAll("[^A-Z0-9]", "_").replaceAll("_+", "_");
    }

    private void confirm() {
        StringBuilder code = new StringBuilder();
        for (EditText box : otpBoxes) code.append(text(box));
        if (code.length() != 6) { showStatus("Vui lòng nhập đủ 6 chữ số OTP.", false); return; }
        viewModel.confirm(code.toString());
    }

    private void requestFaceScan() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) showFaceScan();
        else cameraPermission.launch(Manifest.permission.CAMERA);
    }

    private void showFaceScan() {
        showStatus("OTP hợp lệ. Hãy nhìn thẳng, trái, phải, lên và xuống để xác thực khuôn mặt.", true);
        new FaceLivenessDialogFragment().show(getParentFragmentManager(), "utility-face-liveness");
    }

    private void createOtpBoxes() {
        for (int i = 0; i < 6; i++) {
            EditText box = new EditText(requireContext());
            box.setGravity(android.view.Gravity.CENTER); box.setTextSize(18f);
            box.setInputType(InputType.TYPE_CLASS_NUMBER); box.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1)});
            box.setBackgroundResource(R.drawable.bg_section_card);
            android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(0, dp(52), 1f);
            params.setMargins(dp(3), 0, dp(3), 0); box.setLayoutParams(params);
            final int index = i;
            box.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == android.view.KeyEvent.KEYCODE_DEL && text(box).isEmpty() && index > 0) otpBoxes.get(index - 1).requestFocus();
                return false;
            });
            box.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s,int st,int c,int a) { }
                public void onTextChanged(CharSequence s,int st,int before,int count) { if (s.length() == 1 && index < 5) otpBoxes.get(index + 1).requestFocus(); }
                public void afterTextChanged(android.text.Editable e) { }
            });
            otpBoxes.add(box); binding.otpBoxes.addView(box);
        }
    }

    private void pickDate(boolean endDate) {
        Calendar now = Calendar.getInstance();
        new DatePickerDialog(requireContext(), (picker, year, month, day) ->
        { String value=String.format(Locale.forLanguageTag("vi-VN"), "%02d/%02d/%04d", day, month + 1, year);
            if(endDate)binding.secondaryDateButton.setText(value);else binding.dateButton.setText(value);saveDraft(); },
                now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void setupDomainPanel() {
        addDomainNote("Giá và tình trạng được xác nhận lại trên máy chủ");
        switch (category()) {
            case "BILL":
                addDomainNote("Nhà cung cấp điện, nước • Tra cứu theo mã khách hàng");
                addChoiceGroup("billType", "Loại hóa đơn", "Điện", "Nước");
                addQuickValue("Mã gần đây: PE123456", "PE123456");
                break;
            case "MOBILE_TOPUP":
                addDomainNote("Chọn mệnh giá và nhập số điện thoại cần nạp");
                addQuickValue("Số gần đây: 0987654321", "0987654321");
                break;
            case "FLIGHT":
                addCatalogSearch("Tìm hãng hoặc chuyến bay");
                addChoiceGroup("tripType", "Hành trình", "Một chiều", "Khứ hồi");
                addChoiceGroup("cabin", "Hạng ghế", "Phổ thông", "Phổ thông đặc biệt", "Thương gia");
                addChoiceGroup("sort", "Sắp xếp", "Mặc định", "Giá thấp nhất", "Tên A-Z");
                addQuickValue("SGN → HAN", "SGN → HAN");
                addQuickValue("SGN → DAD", "SGN → DAD");
                addUnitStepper("Hành khách", 1, 9);
                addDomainInput("passengerName", "Họ tên hành khách", InputType.TYPE_CLASS_TEXT);
                addDomainInput("passengerDob", "Ngày sinh dd/MM/yyyy", InputType.TYPE_CLASS_DATETIME);
                addDomainInput("passengerDocument", "Giấy tờ", InputType.TYPE_CLASS_TEXT);
                break;
            case "MOVIE":
                addCatalogSearch("Tìm phim hoặc rạp");
                addChoiceGroup("cinemaCity", "Thành phố", "TP.HCM", "Hà Nội", "Đà Nẵng");
                addChoiceGroup("movieFormat", "Định dạng", "2D", "3D");
                addChoiceGroup("movieLanguage", "Ngôn ngữ", "Phụ đề", "Lồng tiếng");
                addDomainNote("TP.HCM • 2D/3D • Phụ đề/Lồng tiếng\n"
                        + "Ghế thường □  VIP ◇  Ghế đôi ▭  Tiếp cận ♿  Đã giữ ×");
                break;
            case "HOTEL":
                addCatalogSearch("Tìm khách sạn hoặc tiện nghi");
                addChoiceGroup("hotelLocation", "Điểm đến", "Đà Nẵng", "TP.HCM", "Hà Nội");
                addChoiceGroup("roomType", "Loại phòng", "Deluxe", "Suite", "Family");
                addChoiceGroup("hotelFilter", "Bộ lọc", "Có bữa sáng", "Hủy linh hoạt", "Đánh giá cao");
                addChoiceGroup("guestCount", "Số khách", "1", "2", "3", "4");
                addDomainNote("1 phòng • 2 khách • Có bữa sáng • Hủy theo chính sách đã công bố");
                break;
            default:
                addCatalogSearch("Tìm sản phẩm");
                addChoiceGroup("shopCategory", "Danh mục", "Nổi bật", "Điện tử", "Phụ kiện");
                addChoiceGroup("variant", "Phiên bản", "Tiêu chuẩn", "Cao cấp");
                addChoiceGroup("shipping", "Giao hàng", "Tiêu chuẩn", "Nhanh");
                addChoiceGroup("sort", "Sắp xếp", "Mặc định", "Giá thấp nhất", "Tên A-Z");
                addDomainNote("Giao tiêu chuẩn • Kiểm tra tồn kho • Chọn phiên bản mặc định");
                addUnitStepper("Số lượng", 1, 10);
                break;
        }
        itemDetailText = new TextView(requireContext());
        itemDetailText.setVisibility(View.GONE);
        itemDetailText.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text));
        itemDetailText.setPadding(dp(16), dp(14), dp(16), dp(14));
        itemDetailText.setBackgroundResource(R.drawable.bg_section_card);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(8);
        binding.domainContent.addView(itemDetailText, detailParams);
    }

    private void addCatalogSearch(String hint) {
        addDomainInput("catalogSearch", hint, InputType.TYPE_CLASS_TEXT);
        EditText search = domainInputs.get("catalogSearch");
        if (search == null) return;
        searchResultText = new TextView(requireContext());
        searchResultText.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text_secondary));
        searchResultText.setTextSize(13f);
        searchResultText.setPadding(dp(4), 0, dp(4), dp(8));
        binding.domainContent.addView(searchResultText, new LinearLayout.LayoutParams(-1, -2));
        itemSearchQuery = text(search);
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                itemSearchQuery = s == null ? "" : s.toString().trim();
                renderItems();
            }
            public void afterTextChanged(android.text.Editable value) { }
        });
    }

    private void addDomainInput(String key, String hint, int inputType) {
        TextInputLayout layout = new TextInputLayout(requireContext());
        layout.setHint(hint);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText input = new TextInputEditText(layout.getContext());
        input.setInputType(inputType);
        input.setSingleLine(true);
        input.setText(viewModel.savedOption(key));
        layout.addView(input, new TextInputLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(8);
        binding.domainContent.addView(layout, params);
        domainInputs.put(key, input);
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.saveOption(key, s == null ? "" : s.toString().trim());
            }
            public void afterTextChanged(android.text.Editable value) { }
        });
    }

    private void addChoiceGroup(String key, String label, String... options) {
        TextView title = new TextView(requireContext());
        title.setText(label);
        title.setTextAppearance(R.style.TextAppearance_TNBank_SectionTitle);
        title.setPadding(0, dp(4), 0, dp(2));
        binding.domainContent.addView(title, new LinearLayout.LayoutParams(-1, -2));
        ChipGroup group = new ChipGroup(requireContext());
        group.setSingleSelection(true);
        String saved = viewModel.savedOption(key);
        String initial = saved.isEmpty() && options.length > 0 ? options[0] : saved;
        for (String option : options) {
            Chip chip = new Chip(requireContext());
            chip.setText(option);
            chip.setCheckable(true);
            chip.setChecked(option.equals(initial));
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (!checked) return;
                domainOptions.put(key, option);
                viewModel.saveOption(key, option);
                if ("sort".equals(key)) {
                    itemSortMode = "Giá thấp nhất".equals(option) ? "PRICE"
                            : ("Tên A-Z".equals(option) ? "NAME" : "DEFAULT");
                    renderItems();
                }
            });
            group.addView(chip);
        }
        domainOptions.put(key, initial);
        if ("sort".equals(key)) {
            itemSortMode = "Giá thấp nhất".equals(initial) ? "PRICE"
                    : ("Tên A-Z".equals(initial) ? "NAME" : "DEFAULT");
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(6);
        binding.domainContent.addView(group, params);
    }

    private void addDomainNote(String value) {
        TextView text = new TextView(requireContext());
        text.setText(value); text.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text_secondary));
        text.setTextSize(13f); text.setPadding(dp(14), dp(12), dp(14), dp(12));
        text.setBackgroundResource(R.drawable.bg_section_card);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = dp(8);
        text.setLayoutParams(params); binding.domainContent.addView(text);
    }

    private void addQuickValue(String label, String value) {
        com.google.android.material.button.MaterialButton button = new com.google.android.material.button.MaterialButton(
                requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(label); button.setOnClickListener(v -> binding.referenceInput.setText(value));
        binding.domainContent.addView(button, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addUnitStepper(String label, int minimum, int maximum) {
        LinearLayout row = new LinearLayout(requireContext()); row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = new TextView(requireContext()); title.setText(label); title.setTextAppearance(R.style.TextAppearance_TNBank_SectionTitle);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        com.google.android.material.button.MaterialButton minus = compactButton("−");
        unitsText = new TextView(requireContext()); unitsText.setText(String.valueOf(units)); unitsText.setGravity(android.view.Gravity.CENTER);
        com.google.android.material.button.MaterialButton plus = compactButton("+");
        minus.setOnClickListener(v -> { if (units > minimum) { units--; updateUnits(); } });
        plus.setOnClickListener(v -> { if (units < maximum) { units++; updateUnits(); } });
        row.addView(minus, new LinearLayout.LayoutParams(dp(52), dp(48)));
        row.addView(unitsText, new LinearLayout.LayoutParams(dp(48), dp(48)));
        row.addView(plus, new LinearLayout.LayoutParams(dp(52), dp(48)));
        binding.domainContent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private com.google.android.material.button.MaterialButton compactButton(String label) {
        com.google.android.material.button.MaterialButton button = new com.google.android.material.button.MaterialButton(requireContext());
        button.setText(label); button.setTextSize(20f); button.setContentDescription(("+".equals(label) ? "Tăng" : "Giảm") + " số lượng");
        button.setMinWidth(0); button.setMinimumWidth(0); return button;
    }

    private void updateUnits() { unitsText.setText(String.valueOf(units)); refreshAmount(); saveDraft(); }
    private void refreshAmount() {
        if (selectedItem != null && selectedItem.getPriceMinor() > 0) {
            binding.amountInput.setText(String.valueOf(selectedItem.getPriceMinor() * units));
        }
    }
    private void saveDraft() {
        if (viewModel == null || binding == null) return;
        viewModel.saveDraft(selectedItem == null ? viewModel.savedItemId() : selectedItem.getId(),
                text(binding.referenceInput), units, binding.dateButton.getText().toString(),
                binding.secondaryDateButton.getText().toString(),
                binding.vnpayPayment.isChecked() ? "VNPAY" : "TNBANK_ACCOUNT", selectedSeats);
    }

    private void showStatus(String message, boolean success) {
        binding.statusText.setVisibility(View.VISIBLE); binding.statusText.setText(message);
        binding.statusText.setBackgroundResource(success ? R.drawable.bg_feedback_success : R.drawable.bg_feedback_error);
        binding.statusText.setCompoundDrawablesRelativeWithIntrinsicBounds(success
                ? R.drawable.ic_feedback_success : R.drawable.ic_feedback_error, 0, 0, 0);
    }

    private String categoryLabel() {
        switch (category()) { case "BILL": return "HÓA ĐƠN"; case "MOBILE_TOPUP": return "DI ĐỘNG";
            case "FLIGHT": return "DU LỊCH"; case "MOVIE": return "GIẢI TRÍ";
            case "HOTEL": return "LƯU TRÚ"; default: return "MUA SẮM"; }
    }
    private static String paymentLabel(String value) { return "VNPAY".equals(value) ? "VNPay Sandbox" : "Tài khoản TNBANK"; }
    private static String money(long amount) { return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN")).format(amount); }
    private static String text(android.widget.TextView input) { return input.getText() == null ? "" : input.getText().toString().trim(); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onResume() {
        super.onResume();
        if (returningFromVnPay && viewModel != null) {
            returningFromVnPay = false;
            viewModel.reconcileVnPay();
        }
    }

    @Override public void onDestroyView() { binding = null; super.onDestroyView(); }
}
