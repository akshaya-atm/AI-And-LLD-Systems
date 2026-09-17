package com.akshaya.hyperloopbooking.pod;

/**
 * Console output for pod fleet lifecycle events: provisioning and release.
 */
public class PodView {

    public void showMessage(String message) {
        System.out.println(message);
    }

    public void showError(String message) {
        System.out.println("Error: " + message);
    }
}
