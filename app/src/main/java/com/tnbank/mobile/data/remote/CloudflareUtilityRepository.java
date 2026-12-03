package com.tnbank.mobile.data.remote;

import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.MovieSeat;
import com.tnbank.mobile.domain.model.MovieSeatHold;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import com.tnbank.mobile.domain.model.VnPayPayment;
import com.tnbank.mobile.domain.repository.UtilityRepository;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CloudflareUtilityRepository implements UtilityRepository {
    private final FirebaseAuth auth; private final String baseUrl;
    private final ExecutorService executor= Executors.newFixedThreadPool(2);
    private final Handler main=new Handler(Looper.getMainLooper());
    public CloudflareUtilityRepository(FirebaseAuth auth,String baseUrl){this.auth=auth;
        String value=baseUrl==null?"":baseUrl.trim();this.baseUrl=value.endsWith("/")?value.substring(0,value.length()-1):value;}

    @Override public void loadCatalog(ResultCallback<List<UtilityItem>> cb){request("GET","/v1/utilities/catalog",null,cb,value->{
        JSONObject root=(JSONObject)value;List<UtilityItem> out=new ArrayList<>();JSONArray providers=root.optJSONArray("billProviders");
        for(int i=0;providers!=null&&i<providers.length();i++){JSONObject p=providers.getJSONObject(i);
            out.add(new UtilityItem("BILL",p.optString("id"),p.optString("name"),p.optString("type"),0));}
        JSONObject catalogs=root.optJSONObject("catalogs");if(catalogs!=null)for(String category:new String[]{"MOBILE_TOPUP","FLIGHT","MOVIE","HOTEL","ECOMMERCE"}){
            JSONArray items=catalogs.optJSONArray(category);for(int i=0;items!=null&&i<items.length();i++){JSONObject item=items.getJSONObject(i);
                String detail=item.optString("duration",item.optString("format",item.optString("amenities",
                        item.has("stock")?"Còn "+item.optInt("stock")+" sản phẩm":"")));
                out.add(new UtilityItem(category,item.optString("id"),item.optString("name"),item.optString("provider"),
                        item.optLong("priceMinor"),detail,item.optString("badge")));}}
        return out;});}
    @Override public void lookupBill(String provider,String code,ResultCallback<UtilityOrder> cb){Map<String,Object>b=new HashMap<>();b.put("providerId",provider);b.put("customerCode",code);
        request("POST","/v1/utilities/bills/lookup",b,cb,value->{JSONObject v=(JSONObject)value;return new UtilityOrder("","","UNPAID","BILL",
                v.optString("providerName")+" "+v.optString("period"),v.optString("providerName"),v.optString("customerCode"),"",
                v.optLong("amountMinor"),-1L,"");});}
    @Override public void prepare(String requestId,String source,String category,String item,String target,long amount,
                                  String paymentMethod,ResultCallback<UtilityOrder> cb){
        Map<String,Object>b=new HashMap<>();b.put("requestId",requestId);b.put("sourceAccountId",source);b.put("category",category);
        b.put("itemId",item);b.put("targetReference",target);b.put("amountMinor",amount);b.put("paymentMethod",paymentMethod);
        request("POST","/v1/utilities/orders",b,cb,value->order((JSONObject)value));}
    @Override public void createOtp(String orderId,ResultCallback<OtpChallenge> cb){Map<String,Object>b=new HashMap<>();b.put("purpose","UTILITY_ORDER");b.put("targetId",orderId);
        request("POST","/v1/2fa/challenges",b,cb,value->{JSONObject v=(JSONObject)value;return new OtpChallenge(v.optString("challengeId"),v.optString("purpose"),
                v.optString("expiresAt"),v.optString("resendAt"),v.optString("demoCode"),v.optInt("attemptsRemaining"));});}
    @Override public void commit(String orderId,String challengeId,String code,ResultCallback<UtilityOrder> cb){Map<String,Object>b=new HashMap<>();b.put("challengeId",challengeId);b.put("code",code);
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/commit",b,cb,value->order((JSONObject)value));}
    @Override public void verifyHighValueOtp(String orderId,String challengeId,String code,ResultCallback<String> cb){
        Map<String,Object>b=new HashMap<>();b.put("challengeId",challengeId);b.put("code",code);
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/otp-verifications",b,cb,
                value->((JSONObject)value).optString("otpProofId"));}
    @Override public void verifyHighValueFace(String orderId,String otpProofId,float[] embedding,ResultCallback<String> cb){
        Map<String,Object>b=new HashMap<>();b.put("otpProofId",otpProofId);List<Double> values=new ArrayList<>();
        for(float item:embedding)values.add((double)item);b.put("faceEmbedding",values);
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/face-verifications",b,cb,
                value->((JSONObject)value).optString("faceProofId"));}
    @Override public void commitAuthorized(String orderId,String otpProofId,String faceProofId,ResultCallback<UtilityOrder> cb){
        Map<String,Object>b=new HashMap<>();b.put("otpProofId",otpProofId);b.put("faceProofId",faceProofId);
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/commit",b,cb,value->order((JSONObject)value));}
    @Override public void loadMovieSeats(String showId,ResultCallback<List<MovieSeat>> cb){
        request("GET","/v1/utilities/movies/"+encode(showId)+"/seats",null,cb,value->{JSONObject root=(JSONObject)value;
            JSONArray a=root.optJSONArray("seats");List<MovieSeat> out=new ArrayList<>();for(int i=0;a!=null&&i<a.length();i++){
                JSONObject seat=a.getJSONObject(i);out.add(new MovieSeat(seat.optString("code"),seat.optString("type"),seat.optString("status")));}
            return out;});}
    @Override public void holdMovieSeats(String requestId,String showId,List<String> seats,ResultCallback<MovieSeatHold> cb){
        Map<String,Object>b=new HashMap<>();b.put("requestId",requestId);b.put("seats",new JSONArray(seats));
        request("POST","/v1/utilities/movies/"+encode(showId)+"/holds",b,cb,value->{JSONObject root=(JSONObject)value;
            JSONArray array=root.optJSONArray("seats");List<String> selected=new ArrayList<>();
            for(int i=0;array!=null&&i<array.length();i++)selected.add(array.optString(i));
            return new MovieSeatHold(root.optString("holdId"),selected,root.optString("expiresAt"));});}
    @Override public void startVnPay(String orderId,String challengeId,String code,ResultCallback<VnPayPayment> cb){
        Map<String,Object>b=new HashMap<>();b.put("challengeId",challengeId);b.put("code",code);
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/payments/vnpay",b,cb,value->{JSONObject root=(JSONObject)value;
            return new VnPayPayment(root.optString("paymentIntentId"),root.optString("orderId"),root.optString("status"),
                    root.optString("paymentUrl"),root.optString("expiresAt"));});}
    @Override public void startVnPayAuthorized(String orderId,String otpProofId,String faceProofId,ResultCallback<VnPayPayment> cb){
        Map<String,Object>b=new HashMap<>();b.put("otpProofId",otpProofId);b.put("faceProofId",faceProofId);
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/payments/vnpay",b,cb,value->{JSONObject root=(JSONObject)value;
            return new VnPayPayment(root.optString("paymentIntentId"),root.optString("orderId"),root.optString("status"),
                    root.optString("paymentUrl"),root.optString("expiresAt"));});}
    @Override public void getOrder(String orderId,ResultCallback<UtilityOrder> cb){
        request("GET","/v1/utilities/orders/"+encode(orderId),null,cb,value->order((JSONObject)value));}
    @Override public void reconcileVnPay(String orderId,ResultCallback<UtilityOrder> cb){
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/payments/vnpay/reconcile",
                new HashMap<>(),cb,value->order((JSONObject)value));}
    @Override public void cancel(String orderId,ResultCallback<UtilityOrder> cb){
        request("POST","/v1/utilities/orders/"+encode(orderId)+"/cancel",
                new HashMap<>(),cb,value->order((JSONObject)value));}
    @Override public void history(ResultCallback<List<UtilityOrder>> cb){request("GET","/v1/utilities/orders",null,cb,value->{JSONArray a=(JSONArray)value;List<UtilityOrder> out=new ArrayList<>();
        for(int i=0;i<a.length();i++)out.add(order(a.getJSONObject(i)));return out;});}

    private <T>void request(String method,String path,Map<String,Object>body,ResultCallback<T>cb,Mapper<T>mapper){FirebaseUser user=auth.getCurrentUser();
        if(user==null||baseUrl.isEmpty()){fail(cb,"UNAUTHENTICATED","Vui lòng đăng nhập lại.",false);return;}
        user.getIdToken(true).addOnSuccessListener(token->executor.execute(()->{try{Object raw=execute(method,path,body,token.getToken());T mapped=mapper.map(raw);main.post(()->cb.onSuccess(mapped));}
        catch(ApiFailure e){fail(cb,e.code,e.getMessage(),e.retryable);}catch(Exception e){fail(cb,"NETWORK_ERROR","Không thể kết nối dịch vụ tiện ích.",true);}}));}
    private Object execute(String method,String path,Map<String,Object>body,String token)throws Exception{HttpURLConnection c=(HttpURLConnection) URI.create(baseUrl+path).toURL().openConnection();
        c.setRequestMethod(method);c.setConnectTimeout(20000);c.setReadTimeout(20000);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/json");
        if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8));}}
        int status=c.getResponseCode();InputStream stream=status<300?c.getInputStream():c.getErrorStream();StringBuilder text=new StringBuilder();if(stream!=null)try(BufferedReader r=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)text.append(line);}
        JSONObject envelope=new JSONObject(text.toString());if(status<200||status>=300){JSONObject e=envelope.optJSONObject("error");throw new ApiFailure(e==null?"HTTP_"+status:e.optString("code"),e==null?"Dịch vụ bận.":e.optString("message"),status>=500||status==429);}return envelope.opt("data");}
    private void fail(ResultCallback<?>cb,String code,String message,boolean retry){main.post(()->cb.onError(new AppError(code,message,code,retry)));}
    private static UtilityOrder order(JSONObject v){return new UtilityOrder(v.optString("orderId",v.optString("id")),v.optString("transactionId"),v.optString("status"),
            v.optString("category"),v.optString("itemName"),v.optString("providerName"),v.optString("targetReference"),
            v.optString("sourceAccountId"),v.optLong("amountMinor"),v.has("balanceAfterMinor")&&!v.isNull("balanceAfterMinor")
            ?v.optLong("balanceAfterMinor"):-1L,v.optString("completedAt"),v.optString("expiresAt"),
            v.optString("paymentMethod","TNBANK_ACCOUNT"),v.optString("paymentIntentId"),v.optString("providerTransactionNo"));}
    private static String encode(String v){try{return URLEncoder.encode(v,StandardCharsets.UTF_8.name()).replace("+","%20");}
        catch(java.io.UnsupportedEncodingException impossible){throw new IllegalStateException(impossible);}}
    private interface Mapper<T>{T map(Object value)throws Exception;}private static final class ApiFailure extends Exception{final String code;final boolean retryable;
        ApiFailure(String code,String message,boolean retryable){super(message);this.code=code;this.retryable=retryable;}}
}
