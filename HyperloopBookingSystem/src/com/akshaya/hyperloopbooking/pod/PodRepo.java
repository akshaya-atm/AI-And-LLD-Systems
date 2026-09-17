package com.akshaya.hyperloopbooking.pod;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Singleton repository storing the pod inventory and each pod's current status.
 */
public class PodRepo {

    private final Map<String, PodStatus> podInventory = Collections.synchronizedMap(new LinkedHashMap<>());
    private int podCapacity;
    private static PodRepo instance;

    private PodRepo() {
    }

    public static PodRepo getInstance() {
        if (instance == null) {
            instance = new PodRepo();
        }
        return instance;
    }

    public void clear() {
        podInventory.clear();
        podCapacity = 0;
    }

    public void setPodCapacity(int podCapacity) {
        this.podCapacity = podCapacity;
    }

    public int getPodCapacity() {
        return podCapacity;
    }

    public void addPod(String podId, PodStatus status) {
        podInventory.put(podId, status);
    }

    public boolean isEmpty() {
        return podInventory.isEmpty();
    }

    public boolean containsPod(String podId) {
        return podInventory.containsKey(podId);
    }

    public PodStatus getStatus(String podId) {
        return podInventory.get(podId);
    }

    public void setStatus(String podId, PodStatus status) {
        podInventory.put(podId, status);
    }

    /**
     * Returns the id of the first pod currently AVAILABLE, or null if none are free.
     */
    public String findFirstAvailablePodId() {
        synchronized (podInventory) {
            for (Map.Entry<String, PodStatus> entry : podInventory.entrySet()) {
                if (entry.getValue() == PodStatus.AVAILABLE) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }
}
