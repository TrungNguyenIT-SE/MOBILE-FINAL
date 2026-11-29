package com.tnbank.mobile.data.remote;

import android.os.Handler;import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;import com.google.firebase.auth.FirebaseUser;
import com.tnbank.mobile.core.model.AppError;import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.Branch;import com.tnbank.mobile.domain.model.RoutePoint;
import com.tnbank.mobile.domain.model.WalkingRoute;import com.tnbank.mobile.domain.repository.NavigationRepository;
import org.json.JSONArray;import org.json.JSONObject;
import java.io.BufferedReader;import java.io.InputStream;import java.io.InputStreamReader;import java.io.OutputStream;
import java.net.HttpURLConnection;import java.net.URI;import java.nio.charset.StandardCharsets;
import java.util.ArrayList;import java.util.HashMap;import java.util.List;import java.util.Map;
import java.util.concurrent.ExecutorService;import java.util.concurrent.Executors;

public final class CloudflareNavigationRepository implements NavigationRepository {
    private final FirebaseAuth auth;private final String baseUrl;private final ExecutorService executor= Executors.newFixedThreadPool(2);
    private final Handler main=new Handler(Looper.getMainLooper());
    public CloudflareNavigationRepository(FirebaseAuth auth,String baseUrl){this.auth=auth;String v=baseUrl==null?"":baseUrl.trim();baseUrl=v.endsWith("/")?v.substring(0,v.length()-1):v;this.baseUrl=baseUrl;}
    @Override public void loadBranches(ResultCallback<List<Branch>>callback){request("GET","/v1/navigation/branches",null,callback,value->{JSONArray a=(JSONArray)value;List<Branch>out=new ArrayList<>();for(int i=0;i<a.length();i++)out.add(branch(a.getJSONObject(i)));return out;});}
    @Override public void walkingRoute(double latitude,double longitude,ResultCallback<WalkingRoute>callback){Map<String,Object>b=new HashMap<>();b.put("latitude",latitude);b.put("longitude",longitude);
        request("POST","/v1/navigation/walking-route",b,callback,value->{JSONObject v=(JSONObject)value;Branch selected=branch(v.getJSONObject("selectedBranch"));List<RoutePoint>points=new ArrayList<>();JSONArray p=v.optJSONArray("polyline");
            for(int i=0;p!=null&&i<p.length();i++){JSONObject item=p.getJSONObject(i);points.add(new RoutePoint(item.optDouble("latitude"),item.optDouble("longitude")));}
            return new WalkingRoute(selected,v.optLong("distanceMeters"),v.optLong("durationSeconds"),points);});}
    private<T>void request(String method,String path,Map<String,Object>body,ResultCallback<T>cb,Mapper<T>mapper){FirebaseUser user=auth.getCurrentUser();if(user==null||baseUrl.isEmpty()){fail(cb,"UNAUTHENTICATED","Vui lòng đăng nhập lại.",false);return;}
        user.getIdToken(true).addOnSuccessListener(token->executor.execute(()->{try{T result=mapper.map(execute(method,path,body,token.getToken()));main.post(()->cb.onSuccess(result));}catch(ApiFailure e){fail(cb,e.code,e.getMessage(),e.retryable);}catch(Exception e){fail(cb,"ROUTE_NETWORK_ERROR","Không thể tải bản đồ hoặc tuyến đi bộ.",true);}}));}
    private Object execute(String method,String path,Map<String,Object>body,String token)throws Exception{HttpURLConnection c=(HttpURLConnection) URI.create(baseUrl+path).toURL().openConnection();c.setRequestMethod(method);c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/json");
        if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream o=c.getOutputStream()){o.write(new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8));}}
        int status=c.getResponseCode();InputStream stream=status<300?c.getInputStream():c.getErrorStream();StringBuilder text=new StringBuilder();if(stream!=null)try(BufferedReader r=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)text.append(line);}JSONObject envelope=new JSONObject(text.toString());
        if(status<200||status>=300){JSONObject e=envelope.optJSONObject("error");throw new ApiFailure(e==null?"HTTP_"+status:e.optString("code"),e==null?"Dịch vụ route bận.":e.optString("message"),status>=500||status==429);}return envelope.opt("data");}
    private void fail(ResultCallback<?>cb,String code,String message,boolean retry){main.post(()->cb.onError(new AppError(code,message,code,retry)));}
    private static Branch branch(JSONObject v){return new Branch(v.optString("id"),v.optString("name"),v.optString("address"),v.optDouble("latitude"),v.optDouble("longitude"),v.optString("openingHours"));}
    private interface Mapper<T>{T map(Object value)throws Exception;}private static final class ApiFailure extends Exception{final String code;final boolean retryable;ApiFailure(String c,String m,boolean r){super(m);code=c;retryable=r;}}
}
