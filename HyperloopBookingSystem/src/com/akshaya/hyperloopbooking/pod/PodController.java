package com.akshaya.hyperloopbooking.pod;

public class PodController {

    private final PodModel podModel;
    private final PodView podView;

    public PodController(PodModel podModel, PodView podView) {
        this.podModel = podModel;
        this.podView = podView;
    }

    public void initPods(int limit, int capacity) {
        podModel.initPods(limit, capacity);
        podView.showMessage("Pod inventory initialized with " + limit
                + " pods, seating " + capacity + " passengers each.");
    }

    public int getPodCapacity() {
        return podModel.getPodCapacity();
    }

    public boolean isInventoryInitialized() {
        return podModel.isInventoryInitialized();
    }

    public String findAvailablePodId() {
        return podModel.findAvailablePodId();
    }

    public void markDispatched(String podId) {
        podModel.markDispatched(podId);
    }

    /**
     * Releases a dispatched pod back to the available pool.
     * Called from a background thread, so failures are reported through the
     * view rather than propagating out and killing the thread silently.
     */
    public void releasePod(String podId) {
        try {
            podModel.releasePod(podId);
        } catch (IllegalArgumentException e) {
            podView.showError(e.getMessage());
        }
    }
}
