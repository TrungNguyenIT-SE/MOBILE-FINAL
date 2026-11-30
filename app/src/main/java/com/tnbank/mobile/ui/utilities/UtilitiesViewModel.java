package com.tnbank.mobile.ui.utilities;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class UtilitiesViewModel extends ViewModel {
    public static final class State {
        public final List<BankAccount> accounts; public final List<UtilityItem> catalog;
        public final List<UtilityOrder> history; public final UtilityOrder quote,order; public final OtpChallenge otp;
        public final boolean loading; public final String error;
        State(List<BankAccount>a,List<UtilityItem>c,List<UtilityOrder>h,UtilityOrder q,UtilityOrder o,OtpChallenge otp,boolean l,String e){
            accounts=a;catalog=c;history=h;quote=q;order=o;this.otp=otp;loading=l;error=e;}
    }
    private final MutableLiveData<State> state=new MutableLiveData<>(new State(new ArrayList<>(),new ArrayList<>(),new ArrayList<>(),null,null,null,false,""));
    public LiveData<State> getState(){return state;}
    public void load(){loading();AppContainer.getTransactionRepository().loadAccounts(new ResultCallback<List<BankAccount>>(){
        @Override public void onSuccess(List<BankAccount>a){AppContainer.getUtilityRepository().loadCatalog(new ResultCallback<List<UtilityItem>>(){
            @Override public void onSuccess(List<UtilityItem>c){AppContainer.getUtilityRepository().history(new ResultCallback<List<UtilityOrder>>(){
                @Override public void onSuccess(List<UtilityOrder>h){state.setValue(new State(a,c,h,null,null,null,false,""));}
                @Override public void onError(AppError e){state.setValue(new State(a,c,new ArrayList<>(),null,null,null,false,e.getUserMessage()));}});}
            @Override public void onError(AppError e){fail(e);}});}
        @Override public void onError(AppError e){fail(e);}});}
    public void lookup(String provider,String customer){loading();AppContainer.getUtilityRepository().lookupBill(provider,customer,new ResultCallback<UtilityOrder>(){
        @Override public void onSuccess(UtilityOrder q){State s=now();state.setValue(new State(s.accounts,s.catalog,s.history,q,null,null,false,""));}
        @Override public void onError(AppError e){fail(e);}});}
    public void prepare(String source,UtilityItem item,String target,long amount){loading();AppContainer.getUtilityRepository().prepare("mobile-util-"+ UUID.randomUUID(),source,item.getCategory(),item.getId(),target,amount,new ResultCallback<UtilityOrder>(){
        @Override public void onSuccess(UtilityOrder order){AppContainer.getUtilityRepository().createOtp(order.getOrderId(),new ResultCallback<OtpChallenge>(){
            @Override public void onSuccess(OtpChallenge otp){State s=now();state.setValue(new State(s.accounts,s.catalog,s.history,s.quote,order,otp,false,""));}
            @Override public void onError(AppError e){fail(e);}});}
        @Override public void onError(AppError e){fail(e);}});}
    public void commit(String code){State before=now();if(before.order==null||before.otp==null)return;loading();AppContainer.getUtilityRepository().commit(before.order.getOrderId(),before.otp.getChallengeId(),code,new ResultCallback<UtilityOrder>(){
        @Override public void onSuccess(UtilityOrder order){State s=now();List<UtilityOrder>h=upsert(s.history,order);
            List<BankAccount>updatedAccounts=applyReceiptBalance(s.accounts,order);
            state.setValue(new State(updatedAccounts,s.catalog,h,s.quote,order,s.otp,false,""));
            refreshAccountsAfterCommit(order,h);}
        @Override public void onError(AppError e){fail(e);}});}
    private void refreshAccountsAfterCommit(UtilityOrder order,List<UtilityOrder>history){
        AppContainer.getTransactionRepository().loadAccounts(new ResultCallback<List<BankAccount>>(){
            @Override public void onSuccess(List<BankAccount>accounts){State s=now();state.setValue(new State(accounts,s.catalog,history,s.quote,order,s.otp,false,""));}
            @Override public void onError(AppError ignored){/* Receipt balance is already applied locally. */}});}
    private static List<UtilityOrder>upsert(List<UtilityOrder>source,UtilityOrder value){List<UtilityOrder>result=new ArrayList<>();result.add(value);
        for(UtilityOrder item:source)if(!item.getOrderId().equals(value.getOrderId()))result.add(item);return result;}
    private static List<BankAccount>applyReceiptBalance(List<BankAccount>source,UtilityOrder order){List<BankAccount>result=new ArrayList<>();
        for(BankAccount account:source)result.add(account.getId().equals(order.getSourceAccountId())&&order.getBalanceAfterMinor()>=0
                ?account.withBalance(order.getBalanceAfterMinor()):account);return result;}
    private State now(){return state.getValue();}private void loading(){State s=now();state.setValue(new State(s.accounts,s.catalog,s.history,s.quote,s.order,s.otp,true,""));}
    private void fail(AppError e){State s=now();state.setValue(new State(s.accounts,s.catalog,s.history,s.quote,s.order,s.otp,false,e.getUserMessage()));}
}
