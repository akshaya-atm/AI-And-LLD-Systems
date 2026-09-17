package com.akshaya.hyperloopbooking.pod;

public class PodReleaseTask implements Runnable {

    private final PodController podController;
    private final String podId;

    public PodReleaseTask(PodController podController, String podId) {
        this.podController = podController;
        this.podId = podId;
    }

    @Override
    public void run() {
        try {
            Thread.sleep(3000);
            podController.releasePod(podId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
