package com.akshaya.hyperloopbooking.dispatch;

import com.akshaya.hyperloopbooking.booking.BoardingPass;
import com.akshaya.hyperloopbooking.booking.BookingModel;
import com.akshaya.hyperloopbooking.booking.Ticket;
import com.akshaya.hyperloopbooking.passenger.Passenger;
import com.akshaya.hyperloopbooking.pod.Pod;
import com.akshaya.hyperloopbooking.pod.PodModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Sends pods out. Routes and fares were settled when the tickets were sold, so this
 * only has to decide which pod carries which group.
 */
public class DispatchModel {

    private final PodModel podModel;
    private final BookingModel bookingModel;

    public DispatchModel(PodModel podModel, BookingModel bookingModel) {
        this.podModel = podModel;
        this.bookingModel = bookingModel;
    }

    public boolean isReady() {
        return bookingModel.isRouteInitialized() && podModel.isInventoryInitialized();
    }

    public boolean isQueueEmpty() {
        return bookingModel.isQueueEmpty();
    }

    /**
     * Fills one pod. The highest-priority booking fixes the destination, and the
     * remaining seats go to anyone else heading there, still in priority order.
     *
     * <p>A pod is located first but only marked dispatched once the group has
     * boarded, so a failure in between cannot strand it as permanently in use.
     *
     * @throws IllegalStateException if no pod is free
     */
    public List<BoardingPass> dispatchNextPod() {
        String destination = bookingModel.nextDestination();
        if (destination == null) {
            return Collections.emptyList();
        }

        String podId = podModel.findAvailablePodId();
        List<Ticket> boarding = bookingModel.takeBookingsFor(destination, podModel.getPodCapacity());
        podModel.markDispatched(podId);

        List<Passenger> passengers = new ArrayList<>();
        for (Ticket ticket : boarding) {
            passengers.add(ticket.getPassenger());
        }
        Pod pod = new Pod(podId, destination, passengers);

        List<BoardingPass> passes = new ArrayList<>();
        for (Ticket ticket : boarding) {
            passes.add(new BoardingPass(pod, ticket));
        }
        return passes;
    }
}
