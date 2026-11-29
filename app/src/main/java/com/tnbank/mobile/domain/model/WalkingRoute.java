package com.tnbank.mobile.domain.model;
import java.util.List;
public final class WalkingRoute {
    private final Branch branch;private final long distanceMeters,durationSeconds;private final List<RoutePoint>polyline;
    public WalkingRoute(Branch branch,long distanceMeters,long durationSeconds,List<RoutePoint>polyline){this.branch=branch;
        this.distanceMeters=distanceMeters;this.durationSeconds=durationSeconds;this.polyline=polyline;}
    public Branch getBranch(){return branch;}public long getDistanceMeters(){return distanceMeters;}
    public long getDurationSeconds(){return durationSeconds;}public List<RoutePoint>getPolyline(){return polyline;}
}
