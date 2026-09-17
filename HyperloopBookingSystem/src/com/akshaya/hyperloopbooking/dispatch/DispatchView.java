package com.akshaya.hyperloopbooking.dispatch;

import com.akshaya.hyperloopbooking.booking.BoardingPass;
import com.akshaya.hyperloopbooking.booking.Ticket;
import com.akshaya.hyperloopbooking.pod.Pod;
import com.akshaya.hyperloopbooking.booking.pricing.FareBreakdown;

/**
 * Console output for dispatching: boarding passes and dispatch progress.
 */
public class DispatchView {

    public void printBoardingPass(BoardingPass boardingPass) {
        Pod pod = boardingPass.getPod();
        Ticket ticket = boardingPass.getTicket();
        FareBreakdown fare = ticket.getFare();
        String routeStr = String.join(" -> ", ticket.getRoute().getStops());

        System.out.println("=============================================================");
        System.out.println("                HYPERLOOP BOARDING PASS                      ");
        System.out.println("=============================================================");
        System.out.printf("  %-15s : %s%n", "POD ID", pod.getPodId());
        System.out.printf("  %-15s : %s%n", "DESTINATION", pod.getDestination());
        System.out.printf("  %-15s : %s (Age: %d)%n", "PASSENGER",
                ticket.getPassenger().getName(), ticket.getPassenger().getAge());
        System.out.printf("  %-15s : %s%n", "ROUTE PATH", routeStr);
        System.out.printf("  %-15s : %.1f km%n", "TOTAL DISTANCE", ticket.getRoute().getTotalDistance());
        System.out.println("-------------------------------------------------------------");
        System.out.println("  FARE DETAIL:");
        System.out.printf("    %-15s : $%-8.2f%n", "Base Fare", fare.getBaseFare());
        System.out.printf("    %-15s : %s (%.0f%%)%n", "Discount applied",
                fare.getDiscountName(), fare.getDiscountPercent());
        System.out.printf("    %-15s : -$%-8.2f%n", "Savings", fare.getDiscountAmount());
        System.out.printf("    %-15s : $%-8.2f%n", "Total Paid", fare.getFinalFare());
        System.out.println("=============================================================");
        System.out.println();
    }

    public void showMessage(String message) {
        System.out.println(message);
    }

    public void showError(String message) {
        System.out.println("Error: " + message);
    }
}
