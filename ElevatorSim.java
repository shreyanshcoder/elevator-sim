import java.util.*;

/**
 * Bluestaq Elevator Challenge – 
 * - Floors: 1..F
 * - Requests: Hall (floor + direction) and Car (target floor)
 * - Scheduler: Directional nearest-car heuristic
 * - Time model: 1 tick per floor; door open/close = 2 ticks at a stop
 *
 * How to run:
 *   javac ElevatorSim.java && java ElevatorSim
 *
 * Command-line args (optional):
 *   java ElevatorSim [floors] [cars] [ticks]
 *   e.g., java ElevatorSim 20 3 120
 */
public class ElevatorSim {

    // ===== Enums & Request =====
    enum Direction { UP, DOWN, IDLE }
    enum RequestType { HALL, CAR }

    static final class StopRequest {
        final RequestType type;
        final int floor;
        final Direction hallDir; // only for HALL

        private StopRequest(RequestType t, int f, Direction d) {
            type = t; floor = f; hallDir = d;
        }
        static StopRequest hall(int floor, Direction dir) { return new StopRequest(RequestType.HALL, floor, dir); }
        static StopRequest car(int floor) { return new StopRequest(RequestType.CAR, floor, null); }

        @Override public String toString() {
            return type + "@" + floor + (hallDir != null ? ":" + hallDir : "");
        }
    }

    // ===== Elevator =====
    static final class Elevator {
        final int id;
        final int minFloor, maxFloor;
        int floor = 1;
        Direction dir = Direction.IDLE;
        // two ordered sets for stops in each direction
        final TreeSet<Integer> upStops = new TreeSet<>();
        final TreeSet<Integer> downStops = new TreeSet<>(Comparator.reverseOrder());
        int doorTimer = 0; // counts down while doors are open

        Elevator(int id, int min, int max) {
            this.id = id; this.minFloor = min; this.maxFloor = max;
        }

        boolean isIdle() {
            return dir == Direction.IDLE && upStops.isEmpty() && downStops.isEmpty() && doorTimer == 0;
        }

        void addStop(int target) {
            if (target < minFloor || target > maxFloor) return;
            if (target == floor) { // serve immediately
                doorTimer = Math.max(doorTimer, 2);
                return;
            }
            if (target > floor) upStops.add(target);
            else downStops.add(target);

            if (dir == Direction.IDLE)
                dir = (target > floor) ? Direction.UP : Direction.DOWN;
        }

        // one time step of motion/doors
        void tick() {
            // doors open/close phase
            if (doorTimer > 0) {
                doorTimer--;
                if (doorTimer == 0) afterDoorsClose();
                return;
            }

            if (dir == Direction.UP) {
                floor++;
                if (upStops.remove(floor)) doorTimer = 2;
                if (upStops.isEmpty() && doorTimer == 0) dir = downStops.isEmpty() ? Direction.IDLE : Direction.DOWN;
            } else if (dir == Direction.DOWN) {
                floor--;
                if (downStops.remove(floor)) doorTimer = 2;
                if (downStops.isEmpty() && doorTimer == 0) dir = upStops.isEmpty() ? Direction.IDLE : Direction.UP;
            } // else IDLE: do nothing until a stop arrives
        }

        private void afterDoorsClose() {
            if (dir == Direction.IDLE) {
                if (!upStops.isEmpty()) dir = Direction.UP;
                else if (!downStops.isEmpty()) dir = Direction.DOWN;
            }
        }

        // heuristic “cost” to serve a hall/car floor
        int costToServe(int reqFloor, Direction hallDir) {
            if (isIdle()) return Math.abs(floor - reqFloor);

            if (dir == Direction.UP) {
                // If request is ahead in current direction, cheap
                if (reqFloor >= floor) return reqFloor - floor;
            } else if (dir == Direction.DOWN) {
                if (reqFloor <= floor) return floor - reqFloor;
            }

            // otherwise need to finish current run + turn around
            int tail = (dir == Direction.UP)
                    ? (upStops.isEmpty() ? 0 : upStops.last() - floor)
                    : (downStops.isEmpty() ? 0 : floor - downStops.last());
            int turnFloor = (dir == Direction.UP)
                    ? (upStops.isEmpty() ? floor : upStops.last())
                    : (downStops.isEmpty() ? floor : downStops.last());
            return tail + Math.abs(turnFloor - reqFloor) + 2; // +2 as turnaround penalty
        }

        @Override public String toString() {
            return "Car#" + id + " f=" + floor + " dir=" + dir +
                   " up=" + upStops + " down=" + downStops +
                   (doorTimer>0 ? " (doors:"+doorTimer+")" : "");
        }
    }

    // ===== Controller =====
    static final class Controller {
        final int minFloor, maxFloor;
        final List<Elevator> cars;

        Controller(int carsCount, int minFloor, int maxFloor) {
            this.minFloor = minFloor; this.maxFloor = maxFloor;
            this.cars = new ArrayList<>();
            for (int i = 0; i < carsCount; i++) cars.add(new Elevator(i, minFloor, maxFloor));
        }

        void submit(StopRequest r) {
            // pick car with minimal cost
            Elevator best = cars.get(0);
            int bestCost = Integer.MAX_VALUE;
            for (Elevator e : cars) {
                int c = e.costToServe(r.floor, r.hallDir);
                if (c < bestCost) { bestCost = c; best = e; }
            }
            best.addStop(r.floor);
            System.out.printf("[assign] %-12s -> Car#%d (cost=%d)%n", r, best.id, bestCost);
        }

        void tick(int t) {
            for (Elevator e : cars) e.tick();
            // print state summary
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("[t=%02d] ", t));
            for (Elevator e : cars) sb.append(" | ").append(e);
            System.out.println(sb);
        }
    }

    // ===== Demo driver =====
    public static void main(String[] args) {
        int floors = args.length > 0 ? Integer.parseInt(args[0]) : 20;
        int cars   = args.length > 1 ? Integer.parseInt(args[1]) : 2;
        int ticks  = args.length > 2 ? Integer.parseInt(args[2]) : 60;

        Controller ctl = new Controller(cars, 1, floors);

        // Sample workload: a few hall + car requests staggered in time
        List<Object[]> workload = List.of(
        new Object[]{0,  StopRequest.hall(5, Direction.UP)},
        new Object[]{2,  StopRequest.hall(15, Direction.DOWN)},
        new Object[]{5,  StopRequest.car(10)}
        );


        int next = 0;
        for (int t = 0; t < ticks; t++) {
            // inject requests at their scheduled tick
            while (next < workload.size() && (int)workload.get(next)[0] == t) {
                ctl.submit((StopRequest) workload.get(next)[1]);
                next++;
            }
            ctl.tick(t);
            // Optional: slow logs for readability
            // try { Thread.sleep(20); } catch (InterruptedException ignored) {}
        }

        System.out.println("\nDone. (Edit 'workload' or add metrics/CLI as next steps.)");
    }
}
