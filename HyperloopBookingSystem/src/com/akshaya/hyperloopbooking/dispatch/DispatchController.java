package com.akshaya.hyperloopbooking.dispatch;

import com.akshaya.hyperloopbooking.booking.BoardingPass;
import com.akshaya.hyperloopbooking.pod.Pod;
import com.akshaya.hyperloopbooking.pod.PodController;
import com.akshaya.hyperloopbooking.pod.PodReleaseTask;
import java.util.List;

/**
 * Handles START_POD: dispatches pods until the requested count is met, the queue
 * runs dry, or the fleet runs out.
 */
public class DispatchController {

    private final DispatchModel dispatchModel;
    private final DispatchView dispatchView;
    private final PodController podController;

    public DispatchController(DispatchModel dispatchModel, DispatchView dispatchView,
                              PodController podController) {
        this.dispatchModel = dispatchModel;
        this.dispatchView = dispatchView;
        this.podController = podController;
    }

    public void startPods(int count) {
        if (count <= 0) {
            dispatchView.showError("Pod count must be greater than zero.");
            return;
        }
        if (!dispatchModel.isReady()) {
            dispatchView.showError("System is not initialized. Please set INIT and ADD_ROUTES first.");
            return;
        }

        int podsStarted = 0;

        for (int i = 0; i < count; i++) {
            if (dispatchModel.isQueueEmpty()) {
                dispatchView.showMessage(podsStarted == 0
                        ? "No bookings in the queue to dispatch."
                        : "Booking queue is now empty. Dispatched " + podsStarted + " pods.");
                return;
            }

            try {
                List<BoardingPass> passes = dispatchModel.dispatchNextPod();
                if (passes.isEmpty()) {
                    continue;
                }

                Pod pod = passes.get(0).getPod();
                dispatchView.showMessage("Starting Pod " + pod.getPodId() + " with "
                        + passes.size() + " passenger(s) to " + pod.getDestination());

                for (BoardingPass pass : passes) {
                    dispatchView.printBoardingPass(pass);
                }
                podsStarted++;

                new Thread(new PodReleaseTask(podController, pod.getPodId())).start();
            } catch (IllegalStateException e) {
                dispatchView.showError(e.getMessage());
                return;
            }
        }

        if (podsStarted > 0) {
            dispatchView.showMessage("Successfully dispatched " + podsStarted + " pods.");
        }
    }
}
