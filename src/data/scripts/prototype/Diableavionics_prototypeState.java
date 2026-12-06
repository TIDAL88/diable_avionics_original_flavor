package data.scripts.prototype;

import com.fs.starfarer.api.combat.ShipAPI;

public final class Diableavionics_prototypeState {
    private static final String KEY = "diableavionics_prototype_state";

    private static final class Data {
        ShipAPI drone = null;
        boolean droneAlive = false;
        boolean droneRecalled = false;
        boolean droneDetonated = false;
        boolean shieldPopped = false;
        boolean countermeasuresRequested = false;
        boolean quickBoosting = false;
    }

    private Diableavionics_prototypeState() {
    }

    private static Data data(ShipAPI ship) {
        Object stored = ship.getCustomData().get(KEY);
        if (stored instanceof Data) return (Data) stored;

        Data created = new Data();
        ship.setCustomData(KEY, created);
        return created;
    }

    public static ShipAPI getDrone(ShipAPI ship) {
        return data(ship).drone;
    }

    public static void setDrone(ShipAPI ship, ShipAPI drone) {
        data(ship).drone = drone;
    }

    public static boolean isDroneAlive(ShipAPI ship) {
        return data(ship).droneAlive;
    }

    public static void setDroneAlive(ShipAPI ship, boolean droneAlive) {
        data(ship).droneAlive = droneAlive;
    }

    public static boolean isDroneRecalled(ShipAPI ship) {
        return data(ship).droneRecalled;
    }

    public static void setDroneRecalled(ShipAPI ship, boolean droneRecalled) {
        data(ship).droneRecalled = droneRecalled;
    }

    public static boolean isDroneDetonated(ShipAPI ship) {
        return data(ship).droneDetonated;
    }

    public static void setDroneDetonated(ShipAPI ship, boolean droneDetonated) {
        data(ship).droneDetonated = droneDetonated;
    }

    public static boolean isShieldPopped(ShipAPI ship) {
        return data(ship).shieldPopped;
    }

    public static void setShieldPopped(ShipAPI ship, boolean shieldPopped) {
        data(ship).shieldPopped = shieldPopped;
    }

    public static boolean isCountermeasuresRequested(ShipAPI ship) {
        return data(ship).countermeasuresRequested;
    }

    public static void setCountermeasuresRequested(ShipAPI ship, boolean countermeasuresRequested) {
        data(ship).countermeasuresRequested = countermeasuresRequested;
    }

    public static boolean isQuickBoosting(ShipAPI ship) {
        return data(ship).quickBoosting;
    }

    public static void setQuickBoosting(ShipAPI ship, boolean quickBoosting) {
        data(ship).quickBoosting = quickBoosting;
    }
}
