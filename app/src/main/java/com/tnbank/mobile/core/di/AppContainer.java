package com.tnbank.mobile.core.di;

import android.content.Context;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.tnbank.mobile.BuildConfig;
import com.tnbank.mobile.data.firebase.FirebaseAuthRepository;
import com.tnbank.mobile.data.firebase.FirebaseCustomerRepository;
import com.tnbank.mobile.data.remote.CloudflareOfficerRepository;
import com.tnbank.mobile.data.remote.CloudflareSecurityRepository;
import com.tnbank.mobile.data.remote.CloudflareAccountRepository;
import com.tnbank.mobile.data.remote.CloudflareTransactionRepository;
import com.tnbank.mobile.data.remote.CloudflareUtilityRepository;
import com.tnbank.mobile.data.remote.CloudflareNavigationRepository;
import com.tnbank.mobile.data.remote.CloudflareChatRepository;
import com.tnbank.mobile.core.logging.AndroidAppLogger;
import com.tnbank.mobile.core.logging.AppLogger;
import com.tnbank.mobile.core.network.AndroidNetworkMonitor;
import com.tnbank.mobile.core.network.NetworkMonitor;
import com.tnbank.mobile.domain.repository.AuthRepository;
import com.tnbank.mobile.domain.repository.CustomerRepository;
import com.tnbank.mobile.domain.repository.OfficerRepository;
import com.tnbank.mobile.domain.repository.SecurityRepository;
import com.tnbank.mobile.domain.repository.AccountRepository;
import com.tnbank.mobile.domain.repository.TransactionRepository;
import com.tnbank.mobile.domain.repository.UtilityRepository;
import com.tnbank.mobile.domain.repository.NavigationRepository;
import com.tnbank.mobile.domain.repository.ChatRepository;

public final class AppContainer {
    private static AppLogger logger;
    private static NetworkMonitor networkMonitor;
    private static AuthRepository authRepository;
    private static CustomerRepository customerRepository;
    private static OfficerRepository officerRepository;
    private static SecurityRepository securityRepository;
    private static AccountRepository accountRepository;
    private static TransactionRepository transactionRepository;
    private static UtilityRepository utilityRepository;
    private static NavigationRepository navigationRepository;
    private static ChatRepository chatRepository;

    private AppContainer() {
    }

    public static synchronized void initialize(Context context) {
        if (logger == null) {
            logger = new AndroidAppLogger();
        }
        if (networkMonitor == null) {
            networkMonitor = new AndroidNetworkMonitor(context);
        }
        if (authRepository == null) {
            FirebaseAuth auth = FirebaseAuth.getInstance();
            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            authRepository = new FirebaseAuthRepository(auth, firestore);
            customerRepository = new FirebaseCustomerRepository(auth, firestore);
            officerRepository = new CloudflareOfficerRepository(auth, BuildConfig.API_BASE_URL);
            securityRepository = new CloudflareSecurityRepository(auth, BuildConfig.API_BASE_URL);
            accountRepository = new CloudflareAccountRepository(auth, BuildConfig.API_BASE_URL);
            transactionRepository = new CloudflareTransactionRepository(auth, BuildConfig.API_BASE_URL);
            utilityRepository = new CloudflareUtilityRepository(auth, BuildConfig.API_BASE_URL);
            navigationRepository = new CloudflareNavigationRepository(auth, BuildConfig.API_BASE_URL);
            chatRepository = new CloudflareChatRepository(auth, BuildConfig.API_BASE_URL);
        }
    }

    public static AppLogger getLogger() {
        ensureInitialized();
        return logger;
    }

    public static NetworkMonitor getNetworkMonitor() {
        ensureInitialized();
        return networkMonitor;
    }

    public static AuthRepository getAuthRepository() {
        ensureInitialized();
        return authRepository;
    }

    public static CustomerRepository getCustomerRepository() {
        ensureInitialized();
        return customerRepository;
    }

    public static OfficerRepository getOfficerRepository() {
        ensureInitialized();
        return officerRepository;
    }

    public static SecurityRepository getSecurityRepository() {
        ensureInitialized();
        return securityRepository;
    }

    public static AccountRepository getAccountRepository() {
        ensureInitialized();
        return accountRepository;
    }

    public static TransactionRepository getTransactionRepository() {
        ensureInitialized();
        return transactionRepository;
    }

    public static UtilityRepository getUtilityRepository() { ensureInitialized(); return utilityRepository; }
    public static NavigationRepository getNavigationRepository() { ensureInitialized(); return navigationRepository; }
    public static ChatRepository getChatRepository() { ensureInitialized(); return chatRepository; }

    private static void ensureInitialized() {
        if (logger == null || networkMonitor == null || authRepository == null
                || customerRepository == null || officerRepository == null || securityRepository == null
                || accountRepository == null || transactionRepository == null || utilityRepository == null
                || navigationRepository == null || chatRepository == null) {
            throw new IllegalStateException("AppContainer must be initialized by TnBankApplication");
        }
    }
}
