# Medical Appointment Scheduling and Doctor Allocation (Case Study 203)

A console-based, single-day hospital appointment-scheduling system written in **Java** for Data Structures and Algorithms (DSA II). It assigns patients to doctors within fixed daily working hours (`09:00 AM – 01:00 PM`) based on availability, appointment duration, and clinical priority, while supporting cancellations, rescheduling, and waiting-list management.

---

## Project Files

| File | Description |
|---|---|
| [`MedicalAppointmentSystem.java`](./MedicalAppointmentSystem.java) | Complete Java implementation with interactive 9-option menu and preloaded sample data. |
| [`Psuedocode.txt`](./Psuedocode.txt) | Step-by-step plain-text pseudocode for every module and algorithm. |
| [`.gitignore`](./.gitignore) | Ignores compiled `*.class` files and local helper folders. |

---

## Data Structures & Algorithms Used

| DSA Concept | Role in Project | Complexity |
|---|---|---|
| **Hash Table (`HashMap`)** | `doctors` and `patients` maps for ID lookup and duplicate prevention | $O(1)$ average lookup/insert |
| **Manual AVL Tree (`AVLSchedule`)** | Per-doctor self-balancing BST storing appointments sorted by `start` time (`LL`, `RR`, `LR`, `RL` rotations) | $O(\log n)$ `find`, `insert`, `delete`; $O(n)$ `inOrder` |
| **Interval Processing** | Half-open `[start, end)` intervals allow back-to-back slots and prune `hasOverlap` to one tree path; `earliestFreeSlot` scans gaps | $O(\log n)$ overlap check; $O(n)$ gap scan |
| **Priority Queue (`urgentPQ`)** | Min-heap ordered by `priority` (`1 = Emergency`, `2 = Urgent`), breaking equal-priority ties with `arrivalOrder` | $O(\log w_u)$ `offer`/`poll`; $O(1)$ `peek` |
| **FIFO Queue (`normalQueue`)** | `LinkedList` queue for `Normal (3)` patients in arrival order | $O(1)$ `offer`/`poll` |
| **Min-Heap (`findNextAvailable`)** | `PriorityQueue<SlotCandidate>` ordered by `startTime` to pick the earliest open slot across all doctors | $O(D \cdot n + D \log D)$ |

---

## Features & Menu Options

1. **Register Doctor** — Adds a doctor with a unique ID (`09:00 AM – 01:00 PM` working hours).
2. **Register Patient** — Adds a patient with a unique ID.
3. **Book Appointment** — Validates doctor/patient IDs, `"HH:MM"` time, positive duration, priority (`1–3`), and working hours; books if free or routes to `urgentPQ` / `normalQueue` on overlap.
4. **Cancel Appointment** — Removes the appointment from the doctor's AVL tree and allocates the freed slot to the first fitting request (`urgentPQ` checked before `normalQueue`).
5. **Reschedule Appointment** — Validates new working hours, tests `hasOverlap` for the new slot, and rolls back to the original slot if a conflict occurs.
6. **Find Next Available Slot** — Uses a Min-Heap across all doctors to report the earliest open window of the requested duration.
7. **Display Doctor Schedule** — Prints confirmed appointments in chronological order alongside remaining free time slots.
8. **Display Waiting List** — Displays both the Urgent/Emergency PriorityQueue and Normal FIFO Queue for a doctor.
9. **Exit** — Exits the application cleanly.

---

## Preloaded Sample Data

On startup (`loadDummyData()`), the program registers:
- **Doctors:** `D1` (`Dr. Sharma`), `D2` (`Dr. Iyer`), `D3` (`Dr. Verma`)
- **Patients:** `P1`–`P8` (`Rahul`, `Sneha`, `Ananya`, `Vikram`, `Meera`, `Kabir`, `Priya`, `Rohan`)
- **Initial Bookings & Waitlists:** Sample confirmed appointments plus queued entries in `D1` and `D2` (`D3` starts open at `09:00 AM`).

---

## How to Compile & Run

Requires **Java (JDK 8 or later)**.

```bash
javac MedicalAppointmentSystem.java
java MedicalAppointmentSystem
```
