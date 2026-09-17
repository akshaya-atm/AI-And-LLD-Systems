package com.akshaya.hyperloopbooking.pod;

public class PodModel {

    private final PodRepo podRepo;

    public PodModel(PodRepo podRepo) {
        this.podRepo = podRepo;
    }

    /**
     * Provisions the fleet: `limit` pods, each seating `capacity` passengers.
     */
    public void initPods(int limit, int capacity) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Pod limit must be greater than zero.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Pod capacity must be greater than zero.");
        }

        podRepo.clear();
        podRepo.setPodCapacity(capacity);
        for (int i = 1; i <= limit; i++) {
            String podId = String.format("POD-%03d", i);
            podRepo.addPod(podId, PodStatus.AVAILABLE);
        }
    }

    public int getPodCapacity() {
        return podRepo.getPodCapacity();
    }

    public boolean isInventoryInitialized() {
        return !podRepo.isEmpty();
    }

    public String findAvailablePodId() {
        String podId = podRepo.findFirstAvailablePodId();
        if (podId == null) {
            throw new IllegalStateException("No pods available in inventory.");
        }
        return podId;
    }

    public void markDispatched(String podId) {
        podRepo.setStatus(podId, PodStatus.DISPATCHED);
    }

    public void releasePod(String podId) {
        if (!podRepo.containsPod(podId)) {
            throw new IllegalArgumentException("Pod ID '" + podId + "' does not exist in inventory.");
        }
        if (podRepo.getStatus(podId) != PodStatus.DISPATCHED) {
            throw new IllegalArgumentException("Pod ID '" + podId + "' is not currently dispatched.");
        }
        podRepo.setStatus(podId, PodStatus.AVAILABLE);
    }
}
