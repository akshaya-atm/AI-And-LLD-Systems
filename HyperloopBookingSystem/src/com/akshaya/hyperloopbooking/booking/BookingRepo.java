package com.akshaya.hyperloopbooking.booking;

import java.util.PriorityQueue;

/**
 * Singleton repository holding sold tickets, ordered by passenger age descending
 * so the oldest passenger boards first.
 */
public class BookingRepo {

    private final PriorityQueue<Ticket> bookings;
    private static BookingRepo instance;

    private BookingRepo() {
        // Oldest first. Equal ages are ordered arbitrarily - PriorityQueue makes no guarantee for ties.
        this.bookings = new PriorityQueue<>(
                (a, b) -> Integer.compare(b.getPassenger().getAge(), a.getPassenger().getAge()));
    }

    public static BookingRepo getInstance() {
        if (instance == null) {
            instance = new BookingRepo();
        }
        return instance;
    }

    public void add(Ticket ticket) {
        bookings.add(ticket);
    }

    public Ticket peek() {
        return bookings.peek();
    }

    public Ticket poll() {
        return bookings.poll();
    }

    public boolean isEmpty() {
        return bookings.isEmpty();
    }

    public int size() {
        return bookings.size();
    }

    public void clear() {
        bookings.clear();
    }
}
