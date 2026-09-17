package com.akshaya.hyperloopbooking.booking;

import com.akshaya.hyperloopbooking.booking.pricing.FareBreakdown;
import com.akshaya.hyperloopbooking.booking.pricing.PricingStrategy;
import com.akshaya.hyperloopbooking.passenger.Passenger;
import com.akshaya.hyperloopbooking.route.RouteModel;
import com.akshaya.hyperloopbooking.route.RouteResult;
import java.util.ArrayList;
import java.util.List;

/**
 * Sells journeys. A ticket is only issued once a route to the destination has been
 * found, which means a booked passenger can always be dispatched. The fare is fixed
 * at the moment of purchase.
 */
public class BookingModel {

    private final BookingRepo bookingRepo;
    private final RouteModel routeModel;
    private final PricingStrategy pricingStrategy;

    public BookingModel(BookingRepo bookingRepo, RouteModel routeModel, PricingStrategy pricingStrategy) {
        this.bookingRepo = bookingRepo;
        this.routeModel = routeModel;
        this.pricingStrategy = pricingStrategy;
    }

    /**
     * Prices and sells one journey, adding it to the boarding queue.
     *
     * @throws IllegalArgumentException if the destination is unusable - empty, the
     *                                  start location itself, or with no route to it
     */
    public Ticket book(String name, int age, String destination) {
        RouteResult route = routeModel.findShortestRoute(destination);
        FareBreakdown fare = pricingStrategy.calculateFare(route.getTotalDistance(), age);

        Ticket ticket = new Ticket(new Passenger(name, age, destination), route, fare);
        bookingRepo.add(ticket);
        return ticket;
    }

    public boolean isQueueEmpty() {
        return bookingRepo.isEmpty();
    }

    public boolean isRouteInitialized() {
        return routeModel.isInitialized();
    }

    /**
     * The destination of the highest-priority booking, which is the destination the
     * next pod will serve. Null when nothing is queued.
     */
    public String nextDestination() {
        Ticket next = bookingRepo.peek();
        return next != null ? next.getDestination() : null;
    }

    /**
     * Takes up to 'limit' bookings for the given destination off the queue, in
     * priority order. Bookings for other destinations are polled and put back, so
     * passing someone over does not cost them their place.
     */
    public List<Ticket> takeBookingsFor(String destination, int limit) {
        List<Ticket> boarding = new ArrayList<>();
        List<Ticket> passedOver = new ArrayList<>();

        while (!bookingRepo.isEmpty() && boarding.size() < limit) {
            Ticket ticket = bookingRepo.poll();
            if (ticket.getDestination().equals(destination)) {
                boarding.add(ticket);
            } else {
                passedOver.add(ticket);
            }
        }

        for (Ticket ticket : passedOver) {
            bookingRepo.add(ticket);
        }

        return boarding;
    }

    /**
     * A sorted copy of the queue, leaving it untouched: drain it into a list, then
     * restore every booking. A PriorityQueue iterator returns heap order, not
     * priority order, so it cannot simply be iterated.
     */
    public List<Ticket> getBookings() {
        List<Ticket> sorted = new ArrayList<>();
        while (!bookingRepo.isEmpty()) {
            sorted.add(bookingRepo.poll());
        }
        for (Ticket ticket : sorted) {
            bookingRepo.add(ticket);
        }
        return sorted;
    }
}
