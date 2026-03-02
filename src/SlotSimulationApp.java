import sim.Simulator;
import engine.GameEngine;

public class SlotSimulationApp {

    private static final int DEFAULT_PAID_SPIN_COUNT = 10_000_000;

    public static void main(String[] args) {
        // Optional args: paid spin count at index 0, RNG seed at index 1.
        int paidSpinCount = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PAID_SPIN_COUNT;
        long seed = args.length > 1 ? Long.parseLong(args[1]) : System.currentTimeMillis();
        GameEngine engine = GameEngine.createForSimulation();
        new Simulator(engine, paidSpinCount, seed).run();
    }
}
