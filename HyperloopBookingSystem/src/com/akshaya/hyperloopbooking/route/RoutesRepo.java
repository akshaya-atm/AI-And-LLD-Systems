package com.akshaya.hyperloopbooking.route;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Singleton repository storing the weighted route graph as an adjacency list of RouteEdges.
 */
public class RoutesRepo {

    private String startLocation;
    private Map<String, List<RouteEdge>> adjacencyList;

    private static RoutesRepo instance;

    private RoutesRepo() {
        this.adjacencyList = new HashMap<>();
    }

    public static RoutesRepo getInstance() {
        if (instance == null) {
            instance = new RoutesRepo();
        }
        return instance;
    }

    public void clear() {
        this.adjacencyList.clear();
        this.startLocation = null;
    }

    public void setStartLocation(String location) {
        this.startLocation = location;
    }

    public String getStartLocation() {
        return startLocation;
    }

    public Map<String, List<RouteEdge>> getAdjacencyList() {
        return adjacencyList;
    }

    public void addEdge(String from, String to, double distance) {
        adjacencyList.computeIfAbsent(from, k -> new ArrayList<>()).add(new RouteEdge(to, distance));
        adjacencyList.computeIfAbsent(to, k -> new ArrayList<>()).add(new RouteEdge(from, distance));
    }

    public boolean isValidStation(String station) {
        return adjacencyList.containsKey(station);
    }
}
