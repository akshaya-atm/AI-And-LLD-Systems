package com.akshaya.hyperloopbooking.route;

import java.util.*;

/**
 * Contains all route business logic:
 * - Setting and validating the start location.
 * - Adding weighted edges to the repository.
 * - Finding the shortest path using Dijkstra's Algorithm.
 * - Validating station names.
 */
public class RouteModel {

    private final RoutesRepo routesRepo;

    public RouteModel(RoutesRepo routesRepo) {
        this.routesRepo = routesRepo;
    }

    /**
     * Sets the start location for the hyperloop network.
     * The start location does not need to be in any route yet at this point.
     *
     * @throws IllegalArgumentException if location is null or empty
     */
    public void setStartLocation(String startLocation) {
        if (startLocation == null || startLocation.trim().isEmpty()) {
            throw new IllegalArgumentException("Start location cannot be empty.");
        }
        routesRepo.clear();
        routesRepo.setStartLocation(startLocation.trim());
    }

    /**
     * Parses and adds a list of raw route strings to the graph.
     * Expected format per entry: "FROM TO DISTANCE" (e.g., "A B 120")
     * Can be called multiple times to keep adding more routes.
     *
     * @throws IllegalStateException    if the start location has not been set
     * @throws IllegalArgumentException if no routes are provided, or if the batch
     *                                  would leave the start location unconnected
     */
    public void addRoutes(List<String> rawRoutes) {
        String start = routesRepo.getStartLocation();

        if (start == null) {
            throw new IllegalStateException("Start location must be set using INIT before adding routes.");
        }
        if (rawRoutes == null || rawRoutes.isEmpty()) {
            throw new IllegalArgumentException("At least one route must be provided.");
        }

        // Pods depart from the start location, so a network where it is stranded
        // can never dispatch anything. Edges are only ever added, so once the hub
        // is connected it stays connected - in practice this only rejects the
        // first batch of routes.
        if (!routesRepo.isValidStation(start) && !connectsToStart(rawRoutes, start)) {
            throw new IllegalArgumentException(
                    "At least one route must connect to the start station '" + start + "'.");
        }

        for (String raw : rawRoutes) {
            String[] tokens = raw.trim().split("\\s+");
            String from = tokens[0];
            String to = tokens[1];
            double distance = Double.parseDouble(tokens[2]);
            routesRepo.addEdge(from, to, distance);
        }
    }

    /**
     * Reports whether any route in the batch has the start location at either end.
     */
    private boolean connectsToStart(List<String> rawRoutes, String start) {
        for (String raw : rawRoutes) {
            String[] tokens = raw.trim().split("\\s+");
            if (tokens[0].equals(start) || tokens[1].equals(start)) {
                return true;
            }
        }
        return false;
    }
    /**
     * Finds if the destination is reachable from the startStation
     */
    /**
     * Finds the shortest path (by total km) from the configured start location
     * to the given destination using Dijkstra's Algorithm.
     *
     * This is where a journey is proved possible: a ticket is only sold if this
     * returns, so every rejection here is a destination that cannot be served.
     *
     * @param destination the target station
     * @return RouteResult containing ordered stops and total distance in km
     * @throws IllegalArgumentException if the destination is empty, is the start
     *                                  location itself, or has no route to it
     */
    public RouteResult findShortestRoute(String destination) {
        String start = routesRepo.getStartLocation();

        if (destination == null || destination.trim().isEmpty()) {
            throw new IllegalArgumentException("Destination cannot be empty.");
        }
        if (destination.equals(start)) {
            throw new IllegalArgumentException("Destination cannot be the same as the start location.");
        }

        Map<String, List<RouteEdge>> adjacencyList = routesRepo.getAdjacencyList();

        PriorityQueue<RouteNode> minHeap = new PriorityQueue<>();
        Map<String, Double> settled = new HashMap<>();
        Map<String, Double> bestDistance = new HashMap<>();
        Map<String, String> parent = new HashMap<>();

        bestDistance.put(start, 0.0);
        minHeap.add(new RouteNode(start, 0.0));

        while (!minHeap.isEmpty()) {
            RouteNode current = minHeap.poll();
            String station = current.getStation();

            // Lazy deletion: a station can be queued more than once, so skip
            // any copy reached after the station was already finalised.
            if (settled.containsKey(station)) {
                continue;
            }
            settled.put(station, current.getDistance());

            if (station.equals(destination)) {
                return new RouteResult(buildPath(parent, destination), current.getDistance());
            }

            List<RouteEdge> edges = adjacencyList.getOrDefault(station, Collections.emptyList());
            for (RouteEdge edge : edges) {
                String neighbour = edge.getDestination();
                if (settled.containsKey(neighbour)) {
                    continue;
                }

                double candidate = current.getDistance() + edge.getDistance();
                if (candidate < bestDistance.getOrDefault(neighbour, Double.MAX_VALUE)) {
                    bestDistance.put(neighbour, candidate);
                    parent.put(neighbour, station);
                    minHeap.add(new RouteNode(neighbour, candidate));
                }
            }
        }

        throw new IllegalArgumentException(
                "No route from '" + start + "' to '" + destination + "'. Ticket not issued.");
    }

    /**
     * Walks the parent chain backwards from the destination to the start,
     * which has no parent, then reverses it into travel order.
     */
    private List<String> buildPath(Map<String, String> parent, String destination) {
        List<String> path = new ArrayList<>();
        for (String at = destination; at != null; at = parent.get(at)) {
            path.add(at);
        }
        Collections.reverse(path);
        return path;
    }

    public boolean isValidStation(String station) {
        return routesRepo.isValidStation(station);
    }

    public String getStartLocation() {
        return routesRepo.getStartLocation();
    }

    public boolean isRoutesEmpty() {
        return routesRepo.getAdjacencyList().isEmpty();
    }

    public boolean isInitialized() {
        return routesRepo.getStartLocation() != null && !routesRepo.getAdjacencyList().isEmpty();
    }
}
