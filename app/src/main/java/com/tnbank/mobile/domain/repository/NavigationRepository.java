package com.tnbank.mobile.domain.repository;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.Branch;
import com.tnbank.mobile.domain.model.WalkingRoute;
import java.util.List;
public interface NavigationRepository {
    void loadBranches(ResultCallback<List<Branch>> callback);
    void walkingRoute(double latitude,double longitude,ResultCallback<WalkingRoute> callback);
}
