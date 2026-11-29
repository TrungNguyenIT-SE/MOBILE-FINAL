package com.tnbank.mobile.ui.navigation;
import androidx.lifecycle.LiveData;import androidx.lifecycle.MutableLiveData;import androidx.lifecycle.ViewModel;
import com.tnbank.mobile.core.di.AppContainer;import com.tnbank.mobile.core.model.AppError;import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.Branch;import com.tnbank.mobile.domain.model.WalkingRoute;import java.util.ArrayList;import java.util.List;
public final class BranchMapViewModel extends ViewModel{
    public static final class State{public final List<Branch>branches;public final WalkingRoute route;public final boolean loading;public final String error;
        State(List<Branch>b,WalkingRoute r,boolean l,String e){branches=b;route=r;loading=l;error=e;}}
    private final MutableLiveData<State>state=new MutableLiveData<>(new State(new ArrayList<>(),null,false,""));public LiveData<State>getState(){return state;}
    public void load(){State s=state.getValue();state.setValue(new State(s.branches,s.route,true,""));AppContainer.getNavigationRepository().loadBranches(new ResultCallback<List<Branch>>(){
        @Override public void onSuccess(List<Branch>b){state.setValue(new State(b,null,false,b.isEmpty()?"Không có chi nhánh.":""));}@Override public void onError(AppError e){fail(e);}});}
    public void route(double lat,double lon){State s=state.getValue();state.setValue(new State(s.branches,s.route,true,""));AppContainer.getNavigationRepository().walkingRoute(lat,lon,new ResultCallback<WalkingRoute>(){
        @Override public void onSuccess(WalkingRoute r){state.setValue(new State(state.getValue().branches,r,false,""));}@Override public void onError(AppError e){fail(e);}});}
    private void fail(AppError e){State s=state.getValue();state.setValue(new State(s.branches,s.route,false,e.getUserMessage()));}
}
