package com.tnbank.mobile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

import android.os.SystemClock;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.accessibility.AccessibilityChecks;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputLayout;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.MovieSeat;
import com.tnbank.mobile.domain.model.MovieSeatHold;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.domain.model.UserSession;
import com.tnbank.mobile.domain.model.UserStatus;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import com.tnbank.mobile.domain.repository.AuthRepository;
import com.tnbank.mobile.domain.repository.TransactionRepository;
import com.tnbank.mobile.domain.repository.UtilityRepository;
import com.tnbank.mobile.ui.MainActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Connected UI contract: authenticated customer completes all six demo flows to a receipt. */
@RunWith(AndroidJUnit4.class)
public final class UtilitiesHappyPathTest {
    private final Map<String, Object> originals = new HashMap<>();
    private UtilityOrder currentOrder;

    @Before public void installFakes() throws Exception {
        AppContainer.initialize(InstrumentationRegistry.getInstrumentation().getTargetContext());
        replace("authRepository", authProxy());
        replace("transactionRepository", transactionProxy());
        replace("utilityRepository", utilityProxy());
    }

    @After public void restoreRepositories() throws Exception {
        for (Map.Entry<String, Object> entry : originals.entrySet()) setField(entry.getKey(), entry.getValue());
    }

    @Test public void authenticatedCustomerCompletesAllSixUtilityReceipts() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForDestination(scenario, R.id.customerDashboardFragment);
            complete(scenario, R.id.billPaymentFragment, "PE123456", null);
            complete(scenario, R.id.mobileTopUpFragment, "0987654321", null);
            complete(scenario, R.id.flightBookingFragment, "SGN → HAN", "FLIGHT");
            complete(scenario, R.id.movieBookingFragment, "NGUYEN VAN A", "MOVIE");
            complete(scenario, R.id.hotelBookingFragment, "NGUYEN VAN A", "HOTEL");
            complete(scenario, R.id.shoppingFragment, "12 NGUYEN HUE", null);
        }
    }

    @Test public void utilityHubPassesAutomatedAccessibilityChecks() {
        AccessibilityChecks.enable().setRunChecksFromRootView(true);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForDestination(scenario, R.id.customerDashboardFragment);
            scenario.onActivity(activity -> Navigation.findNavController(activity, R.id.nav_host_fragment)
                    .navigate(R.id.utilitiesFragment));
            waitForDestination(scenario, R.id.utilitiesFragment);
            captureEvidence("utilities-hub");
            onView(withId(R.id.billsButton)).perform(scrollTo()).check(matches(isDisplayed())).perform(click());
            waitForDestination(scenario, R.id.billPaymentFragment);
            onView(withId(R.id.continueButton)).perform(scrollTo()).check(matches(isDisplayed()));
            captureEvidence("bill-form");
        }
    }

    private static void captureEvidence(String screen) {
        String matrix = InstrumentationRegistry.getArguments().getString("evidence", "default")
                .replaceAll("[^A-Za-z0-9_-]", "_");
        File directory = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getExternalFilesDir("epic5b-evidence");
        if (directory == null) return;
        directory.mkdirs();
        Bitmap screenshot = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        try (FileOutputStream output = new FileOutputStream(new File(directory, screen + "-" + matrix + ".png"))) {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, output);
        } catch (java.io.IOException error) {
            throw new AssertionError("Cannot save accessibility evidence", error);
        } finally {
            screenshot.recycle();
        }
    }

    private void complete(ActivityScenario<MainActivity> scenario, int destination,
                          String reference, String special) {
        scenario.onActivity(activity -> Navigation.findNavController(activity, R.id.nav_host_fragment)
                .navigate(destination));
        waitForDestination(scenario, destination);
        scenario.onActivity(activity -> {
            ChipGroup items = activity.findViewById(R.id.itemGroup);
            assertTrue(items.getChildCount() > 0);
            items.getChildAt(0).performClick();
            ((EditText) activity.findViewById(R.id.referenceInput)).setText(reference);
            if ("FLIGHT".equals(special)) {
                ((TextView) activity.findViewById(R.id.dateButton)).setText("20/12/2030");
                setDomainInput(activity.findViewById(android.R.id.content), "Họ tên hành khách (demo)", "NGUYEN VAN A");
                setDomainInput(activity.findViewById(android.R.id.content), "Ngày sinh dd/MM/yyyy", "01/01/2000");
                setDomainInput(activity.findViewById(android.R.id.content), "Giấy tờ demo", "DEMO123456");
            } else if ("HOTEL".equals(special)) {
                ((TextView) activity.findViewById(R.id.dateButton)).setText("20/12/2030");
                ((TextView) activity.findViewById(R.id.secondaryDateButton)).setText("22/12/2030");
            } else if ("MOVIE".equals(special)) {
                GridLayout seats = activity.findViewById(R.id.seatGrid);
                assertTrue(seats.getChildCount() > 0);
                seats.getChildAt(0).performClick();
            }
            activity.findViewById(R.id.continueButton).performClick();
            if (destination == R.id.billPaymentFragment) activity.findViewById(R.id.continueButton).performClick();
            LinearLayout otp = activity.findViewById(R.id.otpBoxes);
            assertEquals(6, otp.getChildCount());
            for (int i = 0; i < otp.getChildCount(); i++) ((EditText) otp.getChildAt(i)).setText("1");
            activity.findViewById(R.id.confirmButton).performClick();
            TextView status = activity.findViewById(R.id.statusText);
            assertTrue(status.getText().toString().contains("thành công"));
        });
    }

    private Object authProxy() {
        UserSession session = new UserSession("connected-customer", "customer@tnbank.test",
                UserRole.CUSTOMER, UserStatus.ACTIVE);
        return Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{AuthRepository.class},
                (proxy, method, args) -> {
                    if ("getCachedSession".equals(method.getName())) return session;
                    if (("restoreSession".equals(method.getName()) || "signIn".equals(method.getName()))) {
                        success(args[args.length - 1], session);
                    }
                    return null;
                });
    }

    private Object transactionProxy() {
        List<BankAccount> accounts = Collections.singletonList(new BankAccount(
                "checking-connected", "9704000000001234", "CHECKING", "VND", "ACTIVE", 50_000_000L));
        return Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{TransactionRepository.class},
                (proxy, method, args) -> {
                    if ("loadAccounts".equals(method.getName())) success(args[0], accounts);
                    return null;
                });
    }

    private Object utilityProxy() {
        List<UtilityItem> catalog = Arrays.asList(
                item("BILL", "EVNHCMC", "EVN HCMC", 0),
                item("MOBILE_TOPUP", "topup-100", "Viettel 100.000đ", 100_000),
                item("FLIGHT", "flight-demo", "VN123 SGN-HAN", 900_000),
                item("MOVIE", "movie-demo", "Phim Demo 20:00", 120_000),
                item("HOTEL", "hotel-demo", "TNBANK Riverside", 1_100_000),
                item("ECOMMERCE", "shop-demo", "Tai nghe Demo", 650_000));
        return Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{UtilityRepository.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "loadCatalog": success(args[0], catalog); break;
                        case "lookupBill": success(args[2], new UtilityOrder("", "", "UNPAID", "BILL",
                                "EVN HCMC 12/2030", "EVN HCMC", String.valueOf(args[1]), "",
                                175_000, -1, "")); break;
                        case "loadMovieSeats": success(args[1], Arrays.asList(
                                new MovieSeat("A1", "ACCESSIBLE", "AVAILABLE"),
                                new MovieSeat("E7", "VIP", "AVAILABLE"))); break;
                        case "holdMovieSeats": success(args[3], new MovieSeatHold(
                                "hold-connected-1234", castList(args[2]), "2030-12-20T12:00:00Z")); break;
                        case "prepare":
                            currentOrder = new UtilityOrder("order-connected-" + args[2], "tx-connected",
                                    "PENDING_2FA", String.valueOf(args[2]), "Dịch vụ demo", "TNBANK Sandbox",
                                    String.valueOf(args[4]), String.valueOf(args[1]), (Long) args[5], -1, "",
                                    "2030-12-20T12:00:00Z", String.valueOf(args[6]), "", "");
                            success(args[7], currentOrder); break;
                        case "createOtp": success(args[1], new OtpChallenge(
                                "otp-connected", "UTILITY_ORDER", "2030-12-20T12:00:00Z", "", "111111", 5)); break;
                        case "commit":
                            UtilityOrder completed = new UtilityOrder(currentOrder.getOrderId(), "tx-connected",
                                    "COMPLETED", currentOrder.getCategory(), currentOrder.getItemName(),
                                    currentOrder.getProviderName(), currentOrder.getTargetReference(),
                                    currentOrder.getSourceAccountId(), currentOrder.getAmountMinor(), 49_000_000,
                                    "2030-12-20T12:00:00Z", "", "TNBANK_ACCOUNT", "", "");
                            currentOrder = completed; success(args[3], completed); break;
                        default: break;
                    }
                    return null;
                });
    }

    private static UtilityItem item(String category, String id, String name, long price) {
        return new UtilityItem(category, id, name, "TNBANK Sandbox", price, "Dữ liệu demo", "SANDBOX");
    }

    @SuppressWarnings("unchecked") private static List<String> castList(Object value) {
        return new ArrayList<>((List<String>) value);
    }

    @SuppressWarnings("unchecked") private static void success(Object callback, Object value) {
        ((ResultCallback<Object>) callback).onSuccess(value);
    }

    private void replace(String name, Object value) throws Exception {
        Field field = AppContainer.class.getDeclaredField(name);
        field.setAccessible(true);
        originals.put(name, field.get(null));
        field.set(null, value);
    }

    private static void setField(String name, Object value) throws Exception {
        Field field = AppContainer.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static void setDomainInput(View view, String hint, String value) {
        if (view instanceof TextInputLayout && hint.contentEquals(((TextInputLayout) view).getHint())) {
            ((TextInputLayout) view).getEditText().setText(value);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) setDomainInput(group.getChildAt(i), hint, value);
        }
    }

    private static void waitForDestination(ActivityScenario<MainActivity> scenario, int expectedId) {
        int[] destination = {View.NO_ID};
        for (int attempt = 0; attempt < 50; attempt++) {
            scenario.onActivity(activity -> {
                NavController controller = Navigation.findNavController(activity, R.id.nav_host_fragment);
                if (controller.getCurrentDestination() != null) {
                    destination[0] = controller.getCurrentDestination().getId();
                }
            });
            if (destination[0] == expectedId) break;
            SystemClock.sleep(100);
        }
        assertEquals(expectedId, destination[0]);
    }
}
