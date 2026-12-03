package com.tnbank.mobile.ui.utilities;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.MovieSeat;
import com.tnbank.mobile.domain.model.MovieSeatHold;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import com.tnbank.mobile.domain.model.VnPayPayment;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class UtilityFeatureViewModel extends ViewModel {
    private final SavedStateHandle savedState;
    public static final class State {
        public final List<BankAccount> accounts;
        public final List<UtilityItem> items;
        public final List<MovieSeat> seats;
        public final UtilityOrder billQuote;
        public final UtilityOrder order;
        public final OtpChallenge otp;
        public final MovieSeatHold seatHold;
        public final VnPayPayment vnPayPayment;
        public final boolean loading;
        public final String error;

        State(List<BankAccount> accounts,List<UtilityItem> items,List<MovieSeat> seats,
              UtilityOrder billQuote,UtilityOrder order,OtpChallenge otp,MovieSeatHold seatHold,
              VnPayPayment vnPayPayment,boolean loading,String error){
            this.accounts=accounts;this.items=items;this.seats=seats;this.billQuote=billQuote;
            this.order=order;this.otp=otp;this.seatHold=seatHold;this.vnPayPayment=vnPayPayment;
            this.loading=loading;this.error=error;
        }
    }

    private final MutableLiveData<State> state=new MutableLiveData<>(empty());
    private final MutableLiveData<Boolean> faceRequired=new MutableLiveData<>(false);
    private String stagedOtpProofId="";
    private String category="";
    public UtilityFeatureViewModel(SavedStateHandle savedState){this.savedState=savedState;}
    public LiveData<State> getState(){return state;}
    public LiveData<Boolean> getFaceRequired(){return faceRequired;}
    public void saveDraft(String itemId,String reference,int units,String date,String endDate,String paymentMethod,
                          List<String> selectedSeats){
        savedState.set("itemId",itemId);savedState.set("reference",reference);savedState.set("units",units);
        savedState.set("date",date);savedState.set("endDate",endDate);savedState.set("paymentMethod",paymentMethod);
        savedState.set("selectedSeats",new ArrayList<>(selectedSeats));
    }
    public String savedItemId(){String value=savedState.get("itemId");return value==null?"":value;}
    public String savedReference(){String value=savedState.get("reference");return value==null?"":value;}
    public String savedDate(){String value=savedState.get("date");return value==null?"":value;}
    public String savedEndDate(){String value=savedState.get("endDate");return value==null?"":value;}
    public String savedPayment(){String value=savedState.get("paymentMethod");return value==null?"TNBANK_ACCOUNT":value;}
    public int savedUnits(){Integer value=savedState.get("units");return value==null?1:value;}
    public void saveOption(String key,String value){savedState.set("option_"+key,value==null?"":value);}
    public String savedOption(String key){String value=savedState.get("option_"+key);return value==null?"":value;}
    public List<String> savedSeats(){
        ArrayList<String> value=savedState.get("selectedSeats");
        return value==null?new ArrayList<>():new ArrayList<>(value);
    }

    public void load(String requestedCategory){
        category=requestedCategory;loading();
        AppContainer.getTransactionRepository().loadAccounts(new ResultCallback<List<BankAccount>>(){
            @Override public void onSuccess(List<BankAccount> accounts){
                AppContainer.getUtilityRepository().loadCatalog(new ResultCallback<List<UtilityItem>>(){
                    @Override public void onSuccess(List<UtilityItem> catalog){
                        List<UtilityItem> filtered=new ArrayList<>();
                        for(UtilityItem item:catalog)if(category.equals(item.getCategory()))filtered.add(item);
                        restoreOrder(accounts,filtered);
                    }
                    @Override public void onError(AppError error){fail(error);}
                });
            }
            @Override public void onError(AppError error){fail(error);}
        });
    }

    private void restoreOrder(List<BankAccount> accounts,List<UtilityItem> items){
        String orderId=savedState.get("orderId");
        if(orderId==null||orderId.isEmpty()){
            State s=now();state.setValue(new State(accounts,items,s.seats,s.billQuote,null,
                    null,s.seatHold,null,false,""));return;
        }
        AppContainer.getUtilityRepository().getOrder(orderId,new ResultCallback<UtilityOrder>(){
            @Override public void onSuccess(UtilityOrder order){
                State s=now();state.setValue(new State(accounts,items,s.seats,s.billQuote,order,
                        null,s.seatHold,null,false,""));
                if("PENDING_2FA".equals(order.getStatus()))createOtpForRestoredOrder(order);
                else if("PAYMENT_PENDING".equals(order.getStatus()) && "VNPAY".equals(order.getPaymentMethod())) {
                    reconcileVnPay();
                }
            }
            @Override public void onError(AppError error){savedState.set("orderId","");fail(error);}
        });
    }

    private void createOtpForRestoredOrder(UtilityOrder order){
        AppContainer.getUtilityRepository().createOtp(order.getOrderId(),new ResultCallback<OtpChallenge>(){
            @Override public void onSuccess(OtpChallenge otp){State s=now();state.setValue(new State(
                    s.accounts,s.items,s.seats,s.billQuote,order,otp,s.seatHold,null,false,""));}
            @Override public void onError(AppError error){fail(error);}
        });
    }

    public void lookupBill(String providerId,String customerCode){
        loading();AppContainer.getUtilityRepository().lookupBill(providerId,customerCode,
                new ResultCallback<UtilityOrder>(){
                    @Override public void onSuccess(UtilityOrder quote){State s=now();state.setValue(new State(
                            s.accounts,s.items,s.seats,quote,null,null,null,null,false,""));}
                    @Override public void onError(AppError error){fail(error);}
                });
    }

    public void loadMovieSeats(String showId){
        loading();AppContainer.getUtilityRepository().loadMovieSeats(showId,new ResultCallback<List<MovieSeat>>(){
            @Override public void onSuccess(List<MovieSeat> seats){State s=now();state.setValue(new State(
                    s.accounts,s.items,seats,s.billQuote,s.order,s.otp,null,s.vnPayPayment,false,""));}
            @Override public void onError(AppError error){fail(error);}
        });
    }

    public void prepare(String sourceAccountId,UtilityItem item,String targetReference,long amountMinor,
                        String paymentMethod,List<String> movieSeats){
        if(item==null)return;
        if("MOVIE".equals(item.getCategory())){
            loading();String requestId="mobile-seat-"+UUID.randomUUID();
            AppContainer.getUtilityRepository().holdMovieSeats(requestId,item.getId(),movieSeats,
                    new ResultCallback<MovieSeatHold>(){
                        @Override public void onSuccess(MovieSeatHold hold){
                            String target="HOLD:"+hold.getHoldId()+";SEATS:"+String.join(",",hold.getSeats());
                            prepareOrder(sourceAccountId,item,target,amountMinor,paymentMethod,hold);
                        }
                        @Override public void onError(AppError error){fail(error);}
                    });
            return;
        }
        prepareOrder(sourceAccountId,item,targetReference,amountMinor,paymentMethod,null);
    }

    private void prepareOrder(String sourceAccountId,UtilityItem item,String targetReference,long amountMinor,
                              String paymentMethod,MovieSeatHold hold){
        loading();AppContainer.getUtilityRepository().prepare("mobile-util-"+UUID.randomUUID(),sourceAccountId,
                item.getCategory(),item.getId(),targetReference,amountMinor,paymentMethod,
                new ResultCallback<UtilityOrder>(){
                    @Override public void onSuccess(UtilityOrder order){
                        savedState.set("orderId",order.getOrderId());
                        AppContainer.getUtilityRepository().createOtp(order.getOrderId(),new ResultCallback<OtpChallenge>(){
                            @Override public void onSuccess(OtpChallenge otp){State s=now();state.setValue(new State(
                                    s.accounts,s.items,s.seats,s.billQuote,order,otp,hold,null,false,""));}
                            @Override public void onError(AppError error){fail(error);}
                        });
                    }
                    @Override public void onError(AppError error){fail(error);}
                });
    }

    public void confirm(String code){
        State before=now();if(before.order==null||before.otp==null)return;loading();
        if(before.order.getAmountMinor()>=10_000_000L){
            AppContainer.getUtilityRepository().verifyHighValueOtp(before.order.getOrderId(),
                    before.otp.getChallengeId(),code,new ResultCallback<String>(){
                @Override public void onSuccess(String proofId){stagedOtpProofId=proofId;State s=now();
                    state.setValue(new State(s.accounts,s.items,s.seats,s.billQuote,s.order,s.otp,s.seatHold,
                            s.vnPayPayment,false,""));faceRequired.setValue(true);}
                @Override public void onError(AppError error){fail(error);}
            });
            return;
        }
        if("VNPAY".equals(before.order.getPaymentMethod())){
            AppContainer.getUtilityRepository().startVnPay(before.order.getOrderId(),before.otp.getChallengeId(),code,
                    new ResultCallback<VnPayPayment>(){
                        @Override public void onSuccess(VnPayPayment payment){State s=now();state.setValue(new State(
                                s.accounts,s.items,s.seats,s.billQuote,s.order,s.otp,s.seatHold,payment,false,""));}
                        @Override public void onError(AppError error){fail(error);}
                    });
        }else{
            AppContainer.getUtilityRepository().commit(before.order.getOrderId(),before.otp.getChallengeId(),code,
                    new ResultCallback<UtilityOrder>(){
                        @Override public void onSuccess(UtilityOrder order){State s=now();state.setValue(new State(
                                applyBalance(s.accounts,order),s.items,s.seats,s.billQuote,order,s.otp,s.seatHold,
                                null,false,""));}
                        @Override public void onError(AppError error){fail(error);}
                    });
        }
    }

    public void verifyFace(float[] embedding){
        State before=now();if(before.order==null||stagedOtpProofId.isEmpty()||embedding==null||embedding.length!=128)return;
        loading();AppContainer.getUtilityRepository().verifyHighValueFace(before.order.getOrderId(),stagedOtpProofId,
                embedding,new ResultCallback<String>(){
            @Override public void onSuccess(String faceProofId){finishHighValue(stagedOtpProofId,faceProofId);}
            @Override public void onError(AppError error){fail(error);}
        });
    }

    private void finishHighValue(String otpProofId,String faceProofId){
        State before=now();if("VNPAY".equals(before.order.getPaymentMethod())){
            AppContainer.getUtilityRepository().startVnPayAuthorized(before.order.getOrderId(),otpProofId,faceProofId,
                    new ResultCallback<VnPayPayment>(){
                @Override public void onSuccess(VnPayPayment payment){State s=now();state.setValue(new State(
                        s.accounts,s.items,s.seats,s.billQuote,s.order,s.otp,s.seatHold,payment,false,""));faceRequired.setValue(false);}
                @Override public void onError(AppError error){fail(error);}
            });
        }else AppContainer.getUtilityRepository().commitAuthorized(before.order.getOrderId(),otpProofId,faceProofId,
                new ResultCallback<UtilityOrder>(){
            @Override public void onSuccess(UtilityOrder order){State s=now();state.setValue(new State(
                    applyBalance(s.accounts,order),s.items,s.seats,s.billQuote,order,s.otp,s.seatHold,null,false,""));faceRequired.setValue(false);}
            @Override public void onError(AppError error){fail(error);}
        });
    }

    public void refreshOrder(){
        State before=now();if(before.order==null)return;loading();
        AppContainer.getUtilityRepository().getOrder(before.order.getOrderId(),new ResultCallback<UtilityOrder>(){
            @Override public void onSuccess(UtilityOrder order){State s=now();state.setValue(new State(
                    s.accounts,s.items,s.seats,s.billQuote,order,s.otp,s.seatHold,s.vnPayPayment,false,""));}
            @Override public void onError(AppError error){fail(error);}
        });
    }

    public void reconcileVnPay(){
        State before=now();if(before.order==null||!"VNPAY".equals(before.order.getPaymentMethod()))return;loading();
        AppContainer.getUtilityRepository().reconcileVnPay(before.order.getOrderId(),new ResultCallback<UtilityOrder>(){
            @Override public void onSuccess(UtilityOrder order){State s=now();state.setValue(new State(
                    s.accounts,s.items,s.seats,s.billQuote,order,s.otp,s.seatHold,s.vnPayPayment,false,""));}
            @Override public void onError(AppError error){fail(error);}
        });
    }

    private static List<BankAccount> applyBalance(List<BankAccount> source,UtilityOrder order){
        List<BankAccount> result=new ArrayList<>();for(BankAccount account:source){
            result.add(account.getId().equals(order.getSourceAccountId())&&order.getBalanceAfterMinor()>=0
                    ?account.withBalance(order.getBalanceAfterMinor()):account);}
        return result;
    }
    private void loading(){State s=now();state.setValue(new State(s.accounts,s.items,s.seats,s.billQuote,s.order,
            s.otp,s.seatHold,s.vnPayPayment,true,""));}
    private void fail(AppError error){State s=now();state.setValue(new State(s.accounts,s.items,s.seats,s.billQuote,
            s.order,s.otp,s.seatHold,s.vnPayPayment,false,error.getUserMessage()));}
    private State now(){State value=state.getValue();return value==null?empty():value;}
    private static State empty(){return new State(new ArrayList<>(),new ArrayList<>(),new ArrayList<>(),
            null,null,null,null,null,false,"");}
}
