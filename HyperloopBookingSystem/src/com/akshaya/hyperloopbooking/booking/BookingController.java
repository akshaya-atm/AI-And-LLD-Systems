package com.akshaya.hyperloopbooking.booking;

import java.util.List;

/**
 * Handles the commands a passenger drives: buying a ticket, and listing what has
 * been sold.
 */
public class BookingController {

    private final BookingModel bookingModel;
    private final BookingView bookingView;

    public BookingController(BookingModel bookingModel, BookingView bookingView) {
        this.bookingModel = bookingModel;
        this.bookingView = bookingView;
    }

    public void bookPassengers(int count) {
        if (count <= 0) {
            bookingView.showError("Passenger count must be greater than zero.");
            return;
        }
        if (!bookingModel.isRouteInitialized()) {
            bookingView.showError("System is not initialized. Please set INIT and ADD_ROUTES first.");
            return;
        }

        for (int i = 0; i < count; i++) {
            while (true) {
                bookingView.showPassengerPrompt(i + 1);
                String input = bookingView.getPassengerInput();
                try {
                    Ticket ticket = parseAndBook(input);
                    bookingView.showMessage(String.format(
                            "  Ticket issued: %s to %s, %.1f km, $%.2f",
                            ticket.getPassenger().getName(),
                            ticket.getDestination(),
                            ticket.getRoute().getTotalDistance(),
                            ticket.getFare().getFinalFare()));
                    break;
                } catch (IllegalArgumentException e) {
                    bookingView.showError(e.getMessage());
                }
            }
        }
        bookingView.showMessage(count + " tickets booked.");
    }

    private Ticket parseAndBook(String input) {
        if (input == null || input.trim().isEmpty()) {
            throw new IllegalArgumentException("Passenger details cannot be empty.");
        }

        String[] tokens = input.trim().split("\\s+");
        if (tokens.length != 3) {
            throw new IllegalArgumentException("Expected format: NAME AGE DESTINATION (e.g., 'Alice 25 C').");
        }

        int age;
        try {
            age = Integer.parseInt(tokens[1]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Age must be a valid integer.");
        }
        if (age <= 0) {
            throw new IllegalArgumentException("Age must be a positive integer.");
        }

        return bookingModel.book(tokens[0], age, tokens[2]);
    }

    public void printBookings() {
        List<Ticket> bookings = bookingModel.getBookings();
        bookingView.printBookings(bookings);
    }
}
