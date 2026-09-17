package com.akshaya.hyperloopbooking.booking;

import com.akshaya.hyperloopbooking.util.ConsoleScanner;
import java.util.List;
import java.util.Scanner;

/**
 * Console input and output for selling journeys: passenger prompts and the list of
 * current bookings. Boarding passes belong to the dispatcher, which is the only
 * place a pod is known.
 */
public class BookingView {

    private final Scanner scanner;

    public BookingView() {
        this.scanner = ConsoleScanner.getInstance().getScanner();
    }

    public void showPassengerPrompt(int index) {
        System.out.print("Enter passenger " + index + " details (NAME AGE DESTINATION): ");
    }

    public String getPassengerInput() {
        return scanner.nextLine().trim();
    }

    public void printBookings(List<Ticket> bookings) {
        if (bookings.isEmpty()) {
            System.out.println("No bookings in the queue.");
            return;
        }
        System.out.println("Current Bookings (ordered by boarding priority):");
        for (Ticket ticket : bookings) {
            System.out.printf("  - %s (Age: %d) -> %s | %.1f km | $%.2f%n",
                    ticket.getPassenger().getName(),
                    ticket.getPassenger().getAge(),
                    ticket.getDestination(),
                    ticket.getRoute().getTotalDistance(),
                    ticket.getFare().getFinalFare());
        }
    }

    public void showMessage(String message) {
        System.out.println(message);
    }

    public void showError(String message) {
        System.out.println("Error: " + message);
    }
}
