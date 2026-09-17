package com.akshaya.hyperloopbooking.booking;

import com.akshaya.hyperloopbooking.pod.Pod;

/**
 * A ticket paired with the pod it has been assigned to. This is the last piece of
 * information a passenger needs, and only exists once a pod has been dispatched.
 */
public class BoardingPass {

    private final Pod pod;
    private final Ticket ticket;

    public BoardingPass(Pod pod, Ticket ticket) {
        this.pod = pod;
        this.ticket = ticket;
    }

    public Pod getPod() {
        return pod;
    }

    public Ticket getTicket() {
        return ticket;
    }
}
