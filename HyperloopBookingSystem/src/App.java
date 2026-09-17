import com.akshaya.hyperloopbooking.HyperloopController;
import com.akshaya.hyperloopbooking.booking.BookingController;
import com.akshaya.hyperloopbooking.booking.BookingModel;
import com.akshaya.hyperloopbooking.booking.BookingRepo;
import com.akshaya.hyperloopbooking.booking.BookingView;
import com.akshaya.hyperloopbooking.booking.pricing.AgeDiscountPricingStrategy;
import com.akshaya.hyperloopbooking.booking.pricing.PricingStrategy;
import com.akshaya.hyperloopbooking.dispatch.DispatchController;
import com.akshaya.hyperloopbooking.dispatch.DispatchModel;
import com.akshaya.hyperloopbooking.dispatch.DispatchView;
import com.akshaya.hyperloopbooking.pod.PodController;
import com.akshaya.hyperloopbooking.pod.PodModel;
import com.akshaya.hyperloopbooking.pod.PodRepo;
import com.akshaya.hyperloopbooking.pod.PodView;
import com.akshaya.hyperloopbooking.route.RouteController;
import com.akshaya.hyperloopbooking.route.RouteModel;
import com.akshaya.hyperloopbooking.route.RouteView;
import com.akshaya.hyperloopbooking.route.RoutesRepo;

public class App {
    public static void main(String[] args) throws Exception {
        // Route: the network
        RoutesRepo routesRepo = RoutesRepo.getInstance();
        RouteModel routeModel = new RouteModel(routesRepo);
        RouteView routeView = new RouteView();
        RouteController routeController = new RouteController(routeModel, routeView);

        // Pod: the fleet
        PodRepo podRepo = PodRepo.getInstance();
        PodModel podModel = new PodModel(podRepo);
        PodView podView = new PodView();
        PodController podController = new PodController(podModel, podView);

        // Booking: selling journeys
        BookingRepo bookingRepo = BookingRepo.getInstance();
        PricingStrategy pricingStrategy = new AgeDiscountPricingStrategy();
        BookingModel bookingModel = new BookingModel(bookingRepo, routeModel, pricingStrategy);
        BookingView bookingView = new BookingView();
        BookingController bookingController = new BookingController(bookingModel, bookingView);

        // Dispatch: sending pods out
        DispatchModel dispatchModel = new DispatchModel(podModel, bookingModel);
        DispatchView dispatchView = new DispatchView();
        DispatchController dispatchController =
                new DispatchController(dispatchModel, dispatchView, podController);

        HyperloopController hyperloopController = new HyperloopController(
                routeController,
                podController,
                bookingController,
                dispatchController
        );

        hyperloopController.start();
    }
}
