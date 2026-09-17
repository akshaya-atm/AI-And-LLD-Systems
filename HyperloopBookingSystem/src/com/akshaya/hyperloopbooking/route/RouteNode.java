package com.akshaya.hyperloopbooking.route;

/**
 * A node in the shortest-path search: a station and the best known
 * distance to it from the start location.
 */
public class RouteNode implements Comparable<RouteNode> {

    private final String station;
    private final double distance;

    public RouteNode(String station, double distance) {
        this.station = station;
        this.distance = distance;
    }

    public String getStation() {
        return station;
    }

    public double getDistance() {
        return distance;
    }

    @Override
    public int compareTo(RouteNode other) {
        return Double.compare(this.distance, other.distance);
    }
}
