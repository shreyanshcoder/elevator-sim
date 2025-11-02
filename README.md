# Elevator Simulation (Bluestaq Take-Home)

Minimal, runnable **single-file Java** MVP that simulates multiple elevators.
- Floors: `1..F`
- Requests: **Hall** (floor + direction) and **Car** (target floor)
- Scheduler: **Directional nearest-car** heuristic
- Time model: **1 tick per floor**, **2 ticks** door open/close at a stop

## Run
```bash
javac ElevatorSim.java
java ElevatorSim [floors] [cars] [ticks]
# examples
java ElevatorSim            # 20 floors, 2 cars, 60 ticks
java ElevatorSim 25 3 120   # 25 floors, 3 cars, 120 ticks
