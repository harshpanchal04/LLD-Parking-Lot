# 🅿️ Parking Lot System — Low Level Design (LLD)

A multi-floor parking lot management system implemented in pure Java.  
Built to demonstrate **6 Gang-of-Four design patterns**, all **5 SOLID principles**, and modern **OOP best practices** — with zero class inheritance and full composition-over-inheritance architecture.

> **20 Java files · 6 design patterns · 0 inheritance · Pure Java (no frameworks)**

---

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Design Patterns](#design-patterns)
- [System Architecture Diagram](#system-architecture-diagram)
- [Class Reference](#class-reference)
- [SOLID Principles](#solid-principles)
- [OOP Principles](#oop-principles)
- [Thread Safety Analysis](#thread-safety-analysis)
- [How It Works](#how-it-works)
- [How to Run](#how-to-run)
- [Sample Output](#sample-output)
- [Project Structure](#project-structure)
- [Possible Extensions](#possible-extensions)

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         ParkingLotDemo (Client)                        │
└────────────────────────────────┬────────────────────────────────────────┘
                                 │ uses
                                 ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                    ParkingLotSystem  (Façade + Builder)                 │
│                                                                         │
│  ┌──────────────┐  ┌──────────────────────┐  ┌───────────────────────┐  │
│  │ floorSlots   │  │ activeTickets        │  │ observers             │  │
│  │ ConcurrentMap│  │ ConcurrentHashMap    │  │ List<Observer>        │  │
│  └──────┬───────┘  └──────────┬───────────┘  └───────────┬───────────┘  │
│         │                     │                           │              │
│  ┌──────▼───────┐  ┌─────────▼──────────┐  ┌────────────▼──────────┐  │
│  │ Allocation   │  │ Pricing            │  │ Event Notification    │  │
│  │ Strategy  ◄──┤  │ Strategy  ◄────────┤  │ Consumer<Observer>    │  │
│  └──────────────┘  └───────────────────┘  └─────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────────┘
         │                     │                           │
         ▼                     ▼                           ▼
┌─────────────────┐  ┌──────────────────┐  ┌─────────────────────────┐
│  ParkingSlot    │  │ ParkingTicket    │  │ ParkingEventObserver    │
│  ┌────────────┐ │  │  (immutable)     │  │  ├─ MetricsObserver     │
│  │ SlotState  │ │  └──────────────────┘  └─────────────────────────┘
│  │  ◄─────────┤ │
│  │ Available  │ │
│  │ Occupied   │ │
│  └────────────┘ │
└─────────────────┘
```

The system is organized around a central **`ParkingLotSystem`** façade that coordinates three pluggable subsystems:

| Subsystem | Responsibility | Pattern |
|-----------|----------------|---------|
| **Slot Management** | Floor/slot topology, state transitions | State, Factory |
| **Allocation Engine** | Determines which slot a vehicle receives | Strategy |
| **Pricing Engine** | Computes exit fees, supports surge pricing | Strategy, Decorator |
| **Event Bus** | Notifies observers of park/exit/full/available events | Observer |
| **Construction** | Fluent multi-floor lot assembly | Builder |

---

## Design Patterns

Six design patterns are implemented across the codebase:

| # | Pattern | Role | Interface / Class | Concrete Implementations |
|---|---------|------|--------------------|--------------------------|
| 1 | **State** | Slot lifecycle transitions | `SlotState` | `AvailableState`, `OccupiedState` |
| 2 | **Strategy** (Pricing) | Pluggable fee calculation | `PricingStrategy` | `StandardPricingStrategy`, `DynamicPricingStrategy` |
| 3 | **Strategy** (Allocation) | Pluggable slot selection | `SlotAllocationStrategy` | `NearestSlotStrategy` |
| 4 | **Observer** | Event-driven metrics & alerts | `ParkingEventObserver` | `MetricsObserver` |
| 5 | **Factory** | Encapsulated slot creation | `ParkingSlotFactory` | `createSlot()`, `createEVSlot()`, `createRegularSlot()` |
| 6 | **Builder** | Fluent multi-floor construction | `ParkingLotSystem.Builder` | `addFloor()`, `addSlot()`, `withPricingStrategy()`, etc. |

> **Decorator sub-pattern:** `DynamicPricingStrategy` wraps any `PricingStrategy` and applies a surge multiplier — classic decorator composition.

### Pattern Deep Dive

<details>
<summary><b>① State Pattern — SlotState lifecycle</b></summary>

`ParkingSlot` never contains `if/else` logic for its state. Instead, it delegates every operation to its current `SlotState`:

```
SlotState (interface)
├── canAccommodate(slot, vehicle)
├── tryOccupy(slot, vehicle)        ← CAS transition, true if won
├── tryRelease(slot)                ← CAS transition, Optional.empty if lost
└── isAvailable()

AvailableState                           OccupiedState
├── canAccommodate → size+EV check       ├── canAccommodate → false
├── tryOccupy → CAS(this, Occupied)      ├── tryOccupy → false
├── tryRelease → Optional.empty()        ├── tryRelease → CAS(this, Available)
└── isAvailable → true                   └── isAvailable → false
```

State transitions are **self-managing**: `AvailableState.tryOccupy()` creates a new `OccupiedState(vehicle)` and installs it via `slot.compareAndSetState(this, next)`, which only succeeds if the slot is still in the state the caller observed. No external coordinator required.

</details>

<details>
<summary><b>② Strategy Pattern — Runtime-swappable algorithms</b></summary>

Two strategy families are independently pluggable:

```java
// Swap pricing at runtime — no code change needed
parkingLot.setPricingStrategy(new DynamicPricingStrategy(1.5, new StandardPricingStrategy()));

// Swap allocation at runtime
parkingLot.setAllocationStrategy(new NearestSlotStrategy());
```

Both strategies are injected via the Builder at construction time **and** swappable via setters during operation, enabling real-time behavioral changes (e.g., surge pricing during peak hours).

</details>

<details>
<summary><b>③ Observer Pattern — Event-driven architecture</b></summary>

Four events are published through a functional `Consumer<ParkingEventObserver>` dispatch:

```java
private void notifyObservers(Consumer<ParkingEventObserver> action) {
    observers.forEach(action);  // Clean, lambda-friendly iteration
}
```

| Event | Trigger Condition |
|-------|-------------------|
| `onVehicleParked(ticket)` | Vehicle successfully assigned a slot |
| `onVehicleExited(ticket, fee)` | Vehicle exits and fee is calculated |
| `onParkingFull()` | No available slots remain for a parking request |
| `onParkingAvailable()` | Lot transitions from full → has availability |

</details>

<details>
<summary><b>④ Factory Pattern — Slot construction</b></summary>

```java
ParkingSlotFactory.createSlot(address, SlotType.CAR, SlotFeature.EV_CHARGING);
ParkingSlotFactory.createEVSlot(address, SlotType.LARGE);     // Convenience
ParkingSlotFactory.createRegularSlot(address, SlotType.CAR);  // Convenience
```

The factory encapsulates `EnumSet` construction for `SlotFeature` varargs, shielding callers from the `features.length > 0` guard logic.

</details>

<details>
<summary><b>⑤ Builder Pattern — Fluent lot assembly</b></summary>

```java
ParkingLotSystem lot = new ParkingLotSystem.Builder()
    .addFloor(0)
    .addFloor(1)
    .addSlot(0, new SlotAddress(0, "A1"), SlotType.CAR)
    .addSlot(0, new SlotAddress(0, "A2"), SlotType.CAR, SlotFeature.EV_CHARGING)
    .addSlot(1, new SlotAddress(1, "B1"), SlotType.LARGE)
    .withPricingStrategy(new StandardPricingStrategy())
    .withAllocationStrategy(new NearestSlotStrategy())
    .addObserver(new MetricsObserver())
    .build();
```

</details>

<details>
<summary><b>⑥ Decorator Pattern — Surge pricing wrapper</b></summary>

`DynamicPricingStrategy` decorates any `PricingStrategy`:

```java
// Wraps StandardPricingStrategy with a 1.5x multiplier
new DynamicPricingStrategy(1.5, new StandardPricingStrategy());

// Stackable: wrap a dynamic strategy with another
new DynamicPricingStrategy(2.0, new DynamicPricingStrategy(1.5, base));
```

The `calculateFee()` call delegates to the wrapped strategy first, then applies the surge multiplier — a textbook Decorator.

</details>

---

## System Architecture Diagram

```
┌──────────────────────────── PARKING LOT SYSTEM ────────────────────────────┐
│                                                                             │
│  ┌─── Floor 0 ──────────────────────────────────────────────────────────┐   │
│  │  [A1: CAR]  [A2: CAR+EV]  [B1: LARGE]  [B2: LARGE+EV]             │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│  ┌─── Floor 1 ──────────────────────────────────────────────────────────┐   │
│  │  [C1: MOTORCYCLE]  [C2: CAR]  [D1: LARGE+EV]                       │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
│                     ┌─────────────────────┐                                 │
│   Vehicle ─────────►│   parkVehicle()     │──────► ParkingTicket            │
│   (immutable)       │                     │        (immutable)              │
│                     │  1. Find available   │                                 │
│   Gate ID ─────────►│  2. Apply strategy   │──────► Observer notifications   │
│                     │  3. State transition  │                                 │
│                     │  4. Issue ticket      │                                 │
│                     └─────────────────────┘                                 │
│                                                                             │
│                     ┌─────────────────────┐                                 │
│   Ticket ID ───────►│   exitVehicle()     │──────► Fee (double)             │
│                     │                     │                                 │
│                     │  1. Lookup ticket     │──────► Observer notifications   │
│                     │  2. Free slot         │                                 │
│                     │  3. Calculate fee     │                                 │
│                     └─────────────────────┘                                 │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Vehicle → Slot Size Matching

Slot allocation uses a **capacity-based matching** system. A vehicle fits any slot whose capacity ≥ the vehicle's size requirement:

```
VehicleType          Size    Compatible Slot Types
─────────────        ────    ────────────────────────────────
MOTORCYCLE            1     MOTORCYCLE, CAR, LARGE, EXTRA_LARGE
CAR                   2     CAR, LARGE, EXTRA_LARGE
SUV                   3     LARGE, EXTRA_LARGE
TRUCK                 4     EXTRA_LARGE

SlotType             Capacity   Base Rate ($/hr)
─────────────        ────────   ────────────────
MOTORCYCLE             1          $2.00
CAR                    2          $5.00
LARGE                  3          $8.00
EXTRA_LARGE            4         $12.00
```

EV vehicles have an **additional constraint**: they require a slot with `SlotFeature.EV_CHARGING`. Non-EV vehicles can park in any compatible slot regardless of features.

---

## Class Reference

### Core System

| Class | Type | Lines | Responsibility |
|-------|------|-------|----------------|
| `ParkingLotSystem` | Class | 153 | Central façade — orchestrates parking, exit, strategy delegation, and observer notification |
| `ParkingLotSystem.Builder` | Inner Class | 33 | Fluent builder for multi-floor lot construction |
| `ParkingLotDemo` | Class | 68 | Entry point demonstrating full system capabilities |

### Domain Model (Immutable Value Objects)

| Class | Type | Lines | Immutability | Key Fields |
|-------|------|-------|--------------|------------|
| `Vehicle` | `final` Class | 22 | ✅ All `final` fields | `vehicleNumber`, `VehicleType`, `isElectric` |
| `ParkingTicket` | `final` Class | 32 | ✅ All `final` fields | `ticketId`, `Vehicle`, `SlotAddress`, `entryTime`, `entryGate` |
| `SlotAddress` | `final` Class | 37 | ✅ All `final` fields + `equals`/`hashCode` | `floor`, `slotId`, `distanceFromEntrance()` |

### State Machine

| Class | Type | Lines | Role |
|-------|------|-------|------|
| `SlotState` | Interface | 6 | Defines `canAccommodate`, `tryOccupy`, `tryRelease`, `isAvailable` |
| `AvailableState` | Class | 27 | Handles size+EV matching, transitions to `OccupiedState` |
| `OccupiedState` | Class | 34 | Blocks double-parking, transitions to `AvailableState` on removal |
| `ParkingSlot` | Class | 43 | Context — delegates all behavior to current `SlotState` |

### Strategy Interfaces & Implementations

| Class | Type | Lines | Strategy Family |
|-------|------|-------|-----------------|
| `PricingStrategy` | Interface | 6 | `calculateFee(ticket, exitTime)` + `getStrategyName()` |
| `StandardPricingStrategy` | Class | 21 | Flat $5/hr with 1-hour minimum, rounded to 2 decimals |
| `DynamicPricingStrategy` | Class | 23 | Decorator — wraps base strategy, applies surge multiplier (min 1.0×) |
| `SlotAllocationStrategy` | Interface | 6 | `findSlot(availableSlots, vehicle)` + `getStrategyName()` |
| `NearestSlotStrategy` | Class | 15 | Selects slot with lowest `distanceFromEntrance()` score |

### Observer System

| Class | Type | Lines | Events |
|-------|------|-------|--------|
| `ParkingEventObserver` | Interface | 6 | `onVehicleParked`, `onVehicleExited`, `onParkingFull`, `onParkingAvailable` |
| `MetricsObserver` | Class | 21 | Console logging implementation for all 4 events |

### Enums & Factory

| Class | Type | Lines | Purpose |
|-------|------|-------|---------|
| `VehicleType` | Enum | 11 | `MOTORCYCLE(1)`, `CAR(2)`, `SUV(3)`, `TRUCK(4)` — size hierarchy |
| `SlotType` | Enum | 18 | `MOTORCYCLE(1,$2)`, `CAR(2,$5)`, `LARGE(3,$8)`, `EXTRA_LARGE(4,$12)` — capacity + rate |
| `SlotFeature` | Enum | 11 | `EV_CHARGING($5 surcharge)` — extensible feature flags |
| `ParkingSlotFactory` | Class | 17 | Static factory methods: `createSlot()`, `createEVSlot()`, `createRegularSlot()` |

---

## SOLID Principles

| Principle | Where Applied | Evidence |
|-----------|---------------|----------|
| **S** — Single Responsibility | Every class | `ParkingSlot` manages state only; `SlotAddress` handles addressing only; `ParkingSlotFactory` handles creation only |
| **O** — Open/Closed | Strategy + State interfaces | Add `VIPPricingStrategy` or `ReservedState` without modifying existing code — extend via new classes |
| **L** — Liskov Substitution | All interface implementations | `DynamicPricingStrategy` is a drop-in replacement for any `PricingStrategy`; both `SlotState` implementations are fully substitutable |
| **I** — Interface Segregation | Small, focused interfaces | `SlotState` (4 methods), `PricingStrategy` (2 methods), `SlotAllocationStrategy` (2 methods), `ParkingEventObserver` (4 methods) — no fat interfaces |
| **D** — Dependency Inversion | `ParkingLotSystem` | Depends on `PricingStrategy` and `SlotAllocationStrategy` abstractions, never on `StandardPricingStrategy` or `NearestSlotStrategy` directly |

---

## OOP Principles

| Principle | Implementation |
|-----------|----------------|
| **Encapsulation** | `ParkingSlot.compareAndSetState()` is package-private — only `SlotState` implementations can trigger transitions. `ParkingSlot.getFeatures()` returns a defensive copy via `EnumSet.copyOf()` |
| **Abstraction** | Clients interact with `PricingStrategy` and `SlotAllocationStrategy` — implementation details are hidden behind interfaces |
| **Polymorphism** | `ParkingSlot.tryOccupy()` invokes `currentState.get().tryOccupy()` — behavior changes entirely based on the runtime state object |
| **Composition over Inheritance** | **Zero `extends` on any concrete class.** `DynamicPricingStrategy` wraps `PricingStrategy` via composition, not inheritance. `ParkingSlot` composes `SlotState`, not extends it |
| **Immutability** | `Vehicle`, `ParkingTicket`, and `SlotAddress` are all declared `final` with exclusively `final` fields and no setters |

---

## Thread Safety Analysis

### ✅ What's Thread-Safe

| Mechanism | Where | Protection |
|-----------|-------|------------|
| `ConcurrentHashMap` | `floorSlots`, `activeTickets` | Concurrent read/write on map operations |
| `AtomicLong` | `ticketCounter` | Lock-free atomic ticket ID generation via `getAndIncrement()` |
| `Objects.requireNonNull()` | All constructors | Fail-fast null protection (6 classes) |
| `EnumSet.copyOf()` | `ParkingSlot.getFeatures()` | Defensive copy prevents external mutation |
| Immutable value objects | `Vehicle`, `ParkingTicket`, `SlotAddress` | Inherently thread-safe — no mutable state |

### ✅ Fixed: `parkVehicle()` check-then-act race

Originally two threads could pick the same slot from the same snapshot of available slots. On the pre-fix code this surfaced as `IllegalStateException: Slot is already occupied`, or as two tickets issued for one slot.

Fix (lock-free, no `synchronized`):

- `ParkingSlot` holds its `SlotState` in an `AtomicReference<SlotState>`.
- `ParkingSlot.tryOccupy(vehicle)` does `compareAndSet(AvailableState, OccupiedState)` and returns `false` if the slot is taken, lost the race, or does not fit the vehicle.
- `ParkingSlot.release()` does `compareAndSet(OccupiedState, AvailableState)` and returns `Optional.empty()` on a double release, so state cannot be corrupted.
- `parkVehicle()` asks the allocation strategy for a candidate and calls `tryOccupy`. On CAS failure it drops that candidate and retries with the next one; the loop is bounded by the initial candidate count. When none is left, or the strategy finds nothing after at least one lost CAS, it notifies `onParkingFull()` and returns `Optional.empty()` (existing "lot full" contract). A vehicle that never fit any slot returns empty without a full event.
- No ticket without a won CAS: the ticket is built and registered only after a successful CAS. If anything after the CAS throws (e.g. an observer), the slot is released and the ticket removed before the exception propagates. `vehicle` and `entryGate` are null-checked up front.
- `onParkingAvailable()` fires on the 0 -> 1 transition of an `AtomicInteger` free-slot counter, so two concurrent exits from a full lot fire it exactly once.
- `Builder.build()` is one-shot (later builder calls throw `IllegalStateException`) and the lot copies floors and observers into unmodifiable lists. `pricingStrategy` and `allocationStrategy` are `volatile`.
- `exitVehicle()` removes the ticket from `activeTickets` (atomic) and only then releases the slot; a failed release returns `Optional.empty()`.

`SlotState.parkVehicle/removeVehicle` became `tryOccupy` (boolean) / `tryRelease` (Optional). `ParkingSlot.parkVehicle()/removeVehicle()` were replaced by `tryOccupy()/release()`.


### 🔒 Thread Safety Verdict

| Aspect | Status |
|--------|--------|
| Ticket ID generation | ✅ Atomic |
| Map operations | ✅ Concurrent |
| Value objects | ✅ Immutable |
| `parkVehicle()` atomicity | ✅ CAS on slot state, retry next candidate |
| Observer list | ⚠️ Not synchronized (add-during-iterate) |
| `onParkingAvailable` trigger | ✅ Atomic free-slot counter, fires on 0 -> 1 |
| Observer list / floor lists | ✅ Unmodifiable copies made at one-shot `build()` |
| `pricingStrategy`, `allocationStrategy` | ✅ `volatile` |
| Observer callbacks | ⚠️ Run on the calling thread; observers must be thread-safe themselves |

> Not handled: the same `Vehicle` can be parked twice (no vehicle -> ticket index). `getAvailableSlots()` is a point-in-time scan, not a transactional view. Slots cannot be added after `build()`.

### Tests

```bash
mvn test        # JUnit 5; sources stay in the repo root, tests in src/test/java
```

- `ParkVehicleConcurrencyTest`: 50 threads released by a `CountDownLatch` against 10 slots (`@RepeatedTest(100)`): exactly 10 tickets, 40 rejections, 10 distinct slots. A second test (50 repeats) runs concurrent exits (including double exit of the same ticket) and parks and checks occupied count against live tickets.
- `ParkingLotSystemTest`: null gate and throwing observer leave no leaked slot or ticket; one-shot builder; full event semantics; 10 threads on 10 slots must all get tickets (guards the retry path); concurrent exits fire `onParkingAvailable` exactly once.
- `ParkingSlotTest`: CAS fails on an occupied slot, double release is safe.
- Result on the fixed code: 358 tests (including repeats), 0 failures (Docker, `maven:3.9-eclipse-temurin-21`).
- Result on the pre-fix code (concurrency test only, 3 runs of 150 repetitions): 61, 72 and 64 failed or errored. Most were `IllegalStateException: Slot is already occupied`; a few were 11 tickets issued for 10 slots.
- Mutation check: replacing the retry with an immediate `return Optional.empty()` on CAS failure makes the 10-thread/10-slot test fail (72 and 76 failed repetitions in 2 runs of `ParkingLotSystemTest`); the original 50-thread test alone caught that mutation only about 1 in 100.

---

## How It Works

### Parking Flow

```
Vehicle arrives at Gate
        │
        ▼
┌─────────────────────┐
│ Get available slots  │◄── floorSlots.values().stream().filter(isAvailable)
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ Apply allocation     │◄── SlotAllocationStrategy.findSlot()
│ strategy             │    (NearestSlotStrategy: min distanceFromEntrance)
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ State transition     │◄── AvailableState → OccupiedState(vehicle)
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ Issue ticket         │◄── TKT000001, TKT000002, ... (AtomicLong)
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ Notify observers     │◄── onVehicleParked(ticket)
└─────────────────────┘
```

### Exit Flow

```
Ticket ID presented
        │
        ▼
┌─────────────────────┐
│ Remove from active   │◄── activeTickets.remove(ticketId)
│ tickets              │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ State transition     │◄── OccupiedState → AvailableState
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ Calculate fee        │◄── PricingStrategy.calculateFee(ticket, exitTime)
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ Notify observers     │◄── onVehicleExited(ticket, fee)
└─────────────────────┘
```

---

## How to Run

### Prerequisites

- **Java 11+** (uses `Optional.isEmpty()`, lambdas, streams)

### Compile & Run

```bash
# Navigate to the project directory
cd "LLD-Parking-Lot"

# Compile all Java files (or `mvn test` to run the tests)
javac *.java

# Run the demo
java ParkingLotDemo
```

### Expected Behavior

The demo creates a 3-floor parking lot (7 slots), parks 3 vehicles (Car, EV Car, Motorcycle), exercises the exit flow with fee calculation, then switches to dynamic surge pricing (1.5×) and exits the EV car to demonstrate runtime strategy swapping.

---

## Sample Output

```
=== Parking Lot System Demo ===
Total slots: 7
Available slots: 7
[METRICS] Vehicle parked: ABC-123
[METRICS] Vehicle parked: EV-456
[METRICS] Vehicle parked: BIKE-789

Ticket: TKT000001
Vehicle: ABC-123 (CAR)
Slot: Floor 0, Slot A1
Entry: 2026-06-24T23:30:00 via Gate-A

Ticket: TKT000002
Vehicle: EV-456 (CAR, EV)
Slot: Floor 0, Slot A2
Entry: 2026-06-24T23:30:00 via Gate-B

Ticket: TKT000003
Vehicle: BIKE-789 (MOTORCYCLE)
Slot: Floor 1, Slot C1
Entry: 2026-06-24T23:30:00 via Gate-A

Occupied slots: 3
Available slots: 4
[METRICS] Vehicle exited, fee collected: $5.0

Fee for ABC-123: $5.0

=== Testing Dynamic Pricing ===
[METRICS] Vehicle exited, fee collected: $7.5
Fee with surge pricing: $7.5

Final available slots: 6
```

---

## Project Structure

```
LLD-Parking-Lot/
│
├── ParkingLotDemo.java              ← Entry point & integration test
├── ParkingLotSystem.java            ← Central façade + Builder
│
├── Vehicle.java                     ← Immutable value object
├── VehicleType.java                 ← Enum: MOTORCYCLE, CAR, SUV, TRUCK
│
├── ParkingSlot.java                 ← State pattern context
├── ParkingSlotFactory.java          ← Factory pattern
├── SlotAddress.java                 ← Immutable value object + distance calc
├── SlotType.java                    ← Enum: capacity + base rate
├── SlotFeature.java                 ← Enum: EV_CHARGING (extensible)
│
├── SlotState.java                   ← State interface
├── AvailableState.java              ← Concrete state: accepts vehicles
├── OccupiedState.java               ← Concrete state: holds vehicle
│
├── PricingStrategy.java             ← Strategy interface (pricing)
├── StandardPricingStrategy.java     ← Flat hourly rate
├── DynamicPricingStrategy.java      ← Decorator: surge multiplier
│
├── SlotAllocationStrategy.java      ← Strategy interface (allocation)
├── NearestSlotStrategy.java         ← Nearest-to-entrance algorithm
│
├── ParkingEventObserver.java        ← Observer interface
├── MetricsObserver.java             ← Console metrics logger
│
├── ParkingTicket.java               ← Immutable value object
└── .gitignore
```

---

## Possible Extensions

| Extension | Pattern Leverage | Complexity |
|-----------|-----------------|------------|
| `VIPPricingStrategy` | Add new `PricingStrategy` — **O**pen/Closed | Low |
| `RandomSlotStrategy` | Add new `SlotAllocationStrategy` | Low |
| `ReservedState` / `MaintenanceState` | Add new `SlotState` | Medium |
| `SlotFeature.HANDICAP_ACCESSIBLE` | Extend enum | Low |
| `SMSNotificationObserver` | Add new `ParkingEventObserver` | Low |
| Thread-safe observers / volatile strategies | `CopyOnWriteArrayList`, `volatile` | Low |
| Persistent storage | DAO layer beneath `ParkingLotSystem` | High |
| REST API layer | Spring Boot controller wrapping the façade | High |

---

<p align="center">
  <b>Designed as a Low Level Design (LLD) interview reference.</b><br>
  <sub>Demonstrates design patterns, SOLID, and OOP — not production deployment.</sub>
</p>
