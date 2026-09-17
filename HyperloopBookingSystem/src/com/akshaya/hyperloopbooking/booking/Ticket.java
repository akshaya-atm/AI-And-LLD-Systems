package com.akshaya.hyperloopbooking.booking;

import com.akshaya.hyperloopbooking.booking.pricing.FareBreakdown;
import com.akshaya.hyperloopbooking.passenger.Passenger;
import com.akshaya.hyperloopbooking.route.RouteResult;

/**
 * A journey sold to a passenger: where they are going, the route as priced at the
 * time of purchase, and what they paid. A ticket becomes a boarding pass once the
 * dispatcher assigns it a pod.
 */
public class Ticket {

    private final Passenger passenger;
    private final RouteResult route;
    private final FareBreakdown fare;

    public Ticket(Passenger passenger, RouteResult route, FareBreakdown fare) {
        this.passenger = passenger;
        this.route = route;
        this.fare = fare;
    }

    public Passenger getPassenger() {
        return passenger;
    }

    public RouteResult getRoute() {
        return route;
    }

    public FareBreakdown getFare() {
        return fare;
    }

    public String getDestination() {
        return passenger.getDestination();
    }
}
