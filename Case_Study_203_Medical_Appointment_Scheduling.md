# Case Study 203: Medical Appointment Scheduling and Doctor Allocation

## 1. Problem Statement & System Overview

Develop a hospital appointment-scheduling system that assigns patients to doctors based on availability, appointment duration, and priority, while managing cancellations and rescheduling when necessary.

### Objectives Mapping

| Objective | How the System Satisfies It |
|---|---|
| **Maintain doctor schedules** | Each `Doctor` stores a self-balancing `AppointmentAVLTree` ordered by appointment `startTime`. |
| **Register patient appointments** | Doctors, patients, and appointments are indexed in `HashMap` tables (`doctors`, `patients`, `appointments`) and inserted into the doctor's AVL tree after conflict checking. |
| **Identify available time slots** | In-order traversal of a doctor's AVL tree scans gaps between working hours (`workStart` to `workEnd`) for intervals of length $\ge$ `durationMinutes`; a Min Heap selects the earliest slot across matching doctors. |
| **Avoid appointment conflicts** | Before inserting or rescheduling, interval overlap is checked on `[start, end)` in the AVL tree. |
| **Manage appointment cancellations** | Deleting an appointment removes it from the AVL tree and `appointments` map, then immediately offers the freed interval to waiting patients. |
| **Prioritize urgent appointments** | Conflicting or waiting `EMERGENCY` / `URGENT` requests enter a `PriorityQueue`, which is checked before the normal FIFO `Queue` whenever a slot opens. |

---

## 2. DSA Design & Architecture

### Data Flow
1. **Lookup:** A booking, cancellation, or reschedule request resolves the `Doctor`, `Patient`, or `Appointment` in $O(1)$ average time using hash tables.
2. **Conflict Check & Insert:** Under the doctor's lock, the requested `[start, start + duration)` interval is checked against the doctor's `AppointmentAVLTree` in $O(\log n)$ time. If free, it is inserted into the AVL tree and `appointments` map.
3. **Waitlist Routing:** If a conflict occurs, `EMERGENCY` / `URGENT` requests go into `urgentQueue` (`PriorityQueue`), while `NORMAL` requests go into `normalWaitlist` (`Queue`).
4. **Slot Recovery & Next Slot Discovery:** On cancellation or rescheduling, `allocateFreedSlot` checks `urgentQueue` first and `normalWaitlist` second. Cross-doctor queries use a Min Heap (`PriorityQueue` ordered by `startTime`) to return the earliest available slot or next upcoming appointment.

### DSA Mapping & Complexity
Let $n$ be the number of scheduled appointments for a doctor, $D$ be the number of doctors, $P$ be the number of patients, $N$ be total appointments, $w_u$ be urgent queue size, and $w_n$ be normal waitlist size.

| DSA Concept | Application | Time Complexity | Space Complexity |
|---|---|---|---|
| **BST / AVL Tree** (`AppointmentAVLTree`) | Maintain each doctor's appointments sorted by `startTime` | Search / Insert / Delete: $O(\log n)$; Sorted report (`inOrder`): $O(n)$ | $O(n)$ per doctor |
| **Min Heap** (`PriorityQueue` by `startTime`) | Identify the earliest available slot or next upcoming booked appointment | Peek next: $O(1)$; Build across $D$ doctors: $O(D \log D)$ (plus $O(n)$ gap scan per doctor for slots) | $O(D)$ |
| **Interval Processing** | Detect overlapping `[start, end)` intervals and find free gaps | Overlap check in AVL tree: $O(\log n)$; Free-gap scan: $O(n)$ | $O(1)$ extra for overlap; $O(n)$ for gap scan |
| **Hash Table** (`HashMap`) | Search `doctors`, `patients`, and `appointments` by ID | Average $O(1)$ lookup, insert, delete; Worst $O(m)$ on collisions | $O(D + P + N)$ |
| **Priority Queue** (`urgentQueue`) | Manage `EMERGENCY` (1) and `URGENT` (2) waiting requests with FIFO sequence tie-break | Insert / Poll: $O(\log w_u)$; Peek: $O(1)$ | $O(w_u)$ |
| **Queue** (`normalWaitlist` via `LinkedList`) | Maintain FIFO waiting list for `NORMAL` priority patients | Enqueue / Dequeue: $O(1)$ | $O(w_n)$ |

---

## 3. Comparative Study

### 3.1 Array vs. AVL Tree for Appointment Searching

| Criterion | Unsorted Array | Sorted Array | AVL Tree |
|---|---|---|---|
| **Search by time** | $O(n)$ | $O(\log n)$ (Binary Search) | $O(\log n)$ |
| **Insert new booking** | $O(1)$ append | $O(n)$ (element shifting) | $O(\log n)$ (insert + rotations) |
| **Delete / Cancel** | $O(n)$ | $O(n)$ (element shifting) | $O(\log n)$ |
| **Chronological report** | $O(n \log n)$ (requires sorting) | $O(n)$ | $O(n)$ (in-order traversal) |
| **Verdict** | Poor for frequent lookups/reports | Poor for dynamic bookings & cancellations | **Best fit** for dynamic schedules requiring fast search, insert, delete, and sorted output |

### 3.2 Linear Search vs. Hash Table
- **Linear Search:** Scans through doctor/patient lists sequentially in $O(n)$ time. Performance degrades linearly as hospital records grow.
- **Hash Table (`HashMap`):** Maps `doctorId`, `patientId`, and `appointmentId` via a hash function to buckets for $O(1)$ average-case lookup, insertion, and deletion (with $O(n)$ worst case only under severe hash collisions).
- **Verdict:** **Hash Table** is superior for instant ID-based record retrieval, while linear scan is only viable for tiny datasets.

### 3.3 Queue vs. Priority Queue for Waiting-List Management
- **Normal Queue (FIFO):** Enqueues and dequeues in $O(1)$ time strictly in arrival order. Fair for routine patients, but cannot elevate an `EMERGENCY` patient ahead of earlier `NORMAL` bookings.
- **Priority Queue (Heap):** Orders entries by priority level (`EMERGENCY` $\rightarrow$ `URGENT`, breaking ties by arrival sequence) in $O(\log w)$ time.
- **Verdict:** Use a **Priority Queue** for urgent requests and a **FIFO Queue** for normal requests so urgent cases are served first without losing fairness within the same priority tier.

### 3.4 Appointment-Conflict Detection Approaches
1. **Brute-Force Scan over List/Array ($O(n)$):** Checks `startA < endB && startB < endA` against every appointment. Simple, but slows down when schedules grow large.
2. **Discrete Time-Slot Array / Bitset ($O(1)$ per slot, $O(k)$ for duration):** Divides the day into fixed blocks (e.g., 5- or 15-minute slots). Fast, but wastes memory and cannot naturally handle arbitrary durations (e.g., 17 minutes) without rounding.
3. **AVL Tree + Interval Overlap Check ($O(\log n)$):** Since a doctor's booked intervals are non-overlapping and ordered by `startTime`, searching down a single root-to-leaf path detects any overlap in $O(\log n)$ time with exact minute precision.
- **Verdict:** **AVL Tree with Interval Processing** gives the best balance of $O(\log n)$ speed, exact arbitrary-duration support, and memory efficiency.

---

## 4. Java Implementation (Deployment)

Source file: [`MedicalAppointmentSystem.java`](./MedicalAppointmentSystem.java)

### Key Components
- `TimeUtil`: Converts `"HH:MM"` strings to integer minutes from midnight and back.
- `AppointmentAVLTree`: Custom self-balancing AVL tree supporting LL, RR, LR, and RL rotations, $O(\log n)$ interval overlap detection (`hasOverlap`), `insert`, `delete`, `getEarliestAppointment`, and `inOrder` traversal.
- `Doctor`: Holds working hours, `AppointmentAVLTree schedule`, `PriorityQueue<WaitlistRequest> urgentQueue`, `Queue<WaitlistRequest> normalWaitlist`, free-slot gap finders (`findEarliestFreeSlot`, `findFreeSlotInRange`), and a `ReentrantLock lock`.
- `HospitalScheduler`: Uses `HashMap` tables (`doctors`, `patients`, `appointments`) and exposes `registerDoctor`, `registerPatient`, `bookAppointment`, `findNextAvailableSlot`, `getNextUpcomingAppointment`, `cancelAppointment`, `rescheduleAppointment`, and `printScheduleReport`.
- `main`: Runs an automated end-to-end demonstration (and supports `--interactive` for a console menu).

### Full Source Code (`MedicalAppointmentSystem.java`)

```java
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

public class MedicalAppointmentSystem {

    static class TimeUtil {
        static int toMinutes(String hhmm) {
            String[] parts = hhmm.trim().split(":");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Time must be in HH:MM format: " + hhmm);
            }
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            if (h < 0 || h > 23 || m < 0 || m > 59) {
                throw new IllegalArgumentException("Invalid time value: " + hhmm);
            }
            return h * 60 + m;
        }

        static String format(int minutes) {
            int h = minutes / 60;
            int m = minutes % 60;
            return String.format("%02d:%02d", h, m);
        }
    }

    enum Priority {
        EMERGENCY(1),
        URGENT(2),
        NORMAL(3);

        final int level;

        Priority(int level) {
            this.level = level;
        }
    }

    static class Patient {
        final String patientId;
        final String name;

        Patient(String patientId, String name) {
            this.patientId = patientId;
            this.name = name;
        }
    }

    static class Appointment {
        final String appointmentId;
        final String doctorId;
        final String patientId;
        final Priority priority;
        int startTime;
        int endTime;

        Appointment(String appointmentId, String doctorId, String patientId,
                    int startTime, int durationMinutes, Priority priority) {
            this.appointmentId = appointmentId;
            this.doctorId = doctorId;
            this.patientId = patientId;
            this.startTime = startTime;
            this.endTime = startTime + durationMinutes;
            this.priority = priority;
        }

        int getDuration() {
            return endTime - startTime;
        }

        @Override
        public String toString() {
            return String.format("[%s] %s-%s | Patient: %s | Priority: %s",
                    appointmentId, TimeUtil.format(startTime), TimeUtil.format(endTime),
                    patientId, priority);
        }
    }

    static class WaitlistRequest {
        final String patientId;
        final String doctorId;
        final int durationMinutes;
        final Priority priority;
        final long sequenceNumber;

        WaitlistRequest(String patientId, String doctorId, int durationMinutes,
                        Priority priority, long sequenceNumber) {
            this.patientId = patientId;
            this.doctorId = doctorId;
            this.durationMinutes = durationMinutes;
            this.priority = priority;
            this.sequenceNumber = sequenceNumber;
        }
    }

    static class SlotOffer {
        final String doctorId;
        final String doctorName;
        final int startTime;
        final int endTime;

        SlotOffer(String doctorId, String doctorName, int startTime, int endTime) {
            this.doctorId = doctorId;
            this.doctorName = doctorName;
            this.startTime = startTime;
            this.endTime = endTime;
        }
    }

    static class AppointmentAVLTree {
        static class Node {
            Appointment appt;
            int height;
            Node left, right;

            Node(Appointment appt) {
                this.appt = appt;
                this.height = 1;
            }
        }

        private Node root;

        private int height(Node n) {
            return n == null ? 0 : n.height;
        }

        private int balanceFactor(Node n) {
            return n == null ? 0 : height(n.left) - height(n.right);
        }

        private void updateHeight(Node n) {
            n.height = 1 + Math.max(height(n.left), height(n.right));
        }

        private Node rotateRight(Node y) {
            Node x = y.left;
            Node t2 = x.right;
            x.right = y;
            y.left = t2;
            updateHeight(y);
            updateHeight(x);
            return x;
        }

        private Node rotateLeft(Node x) {
            Node y = x.right;
            Node t2 = y.left;
            y.left = x;
            x.right = t2;
            updateHeight(x);
            updateHeight(y);
            return y;
        }

        private Node rebalance(Node node) {
            updateHeight(node);
            int bf = balanceFactor(node);

            if (bf > 1) {
                if (balanceFactor(node.left) < 0) {
                    node.left = rotateLeft(node.left);
                }
                return rotateRight(node);
            }
            if (bf < -1) {
                if (balanceFactor(node.right) > 0) {
                    node.right = rotateRight(node.right);
                }
                return rotateLeft(node);
            }
            return node;
        }

        public boolean hasOverlap(int start, int end) {
            return hasOverlap(root, start, end);
        }

        private boolean hasOverlap(Node node, int start, int end) {
            if (node == null) {
                return false;
            }
            if (end <= node.appt.startTime) {
                return hasOverlap(node.left, start, end);
            }
            if (start >= node.appt.endTime) {
                return hasOverlap(node.right, start, end);
            }
            return true;
        }

        public void insert(Appointment appt) {
            root = insert(root, appt);
        }

        private Node insert(Node node, Appointment appt) {
            if (node == null) {
                return new Node(appt);
            }
            if (appt.startTime < node.appt.startTime) {
                node.left = insert(node.left, appt);
            } else if (appt.startTime > node.appt.startTime) {
                node.right = insert(node.right, appt);
            } else {
                throw new IllegalStateException("Duplicate start time in AVL tree.");
            }
            return rebalance(node);
        }

        public void delete(int startTime) {
            root = delete(root, startTime);
        }

        private Node delete(Node node, int startTime) {
            if (node == null) {
                return null;
            }
            if (startTime < node.appt.startTime) {
                node.left = delete(node.left, startTime);
            } else if (startTime > node.appt.startTime) {
                node.right = delete(node.right, startTime);
            } else {
                if (node.left == null || node.right == null) {
                    node = (node.left != null) ? node.left : node.right;
                } else {
                    Node successor = minNode(node.right);
                    node.appt = successor.appt;
                    node.right = delete(node.right, successor.appt.startTime);
                }
            }
            return node == null ? null : rebalance(node);
        }

        private Node minNode(Node node) {
            while (node.left != null) {
                node = node.left;
            }
            return node;
        }

        public Appointment getEarliestAppointment() {
            if (root == null) {
                return null;
            }
            return minNode(root).appt;
        }

        public List<Appointment> inOrder() {
            List<Appointment> result = new ArrayList<>();
            inOrder(root, result);
            return result;
        }

        private void inOrder(Node node, List<Appointment> result) {
            if (node == null) {
                return;
            }
            inOrder(node.left, result);
            result.add(node.appt);
            inOrder(node.right, result);
        }
    }

    static class Doctor {
        final String doctorId;
        final String name;
        final String specialization;
        final int workStart;
        final int workEnd;

        final AppointmentAVLTree schedule = new AppointmentAVLTree();
        final PriorityQueue<WaitlistRequest> urgentQueue = new PriorityQueue<>(
                Comparator.comparingInt((WaitlistRequest r) -> r.priority.level)
                          .thenComparingLong(r -> r.sequenceNumber)
        );
        final Queue<WaitlistRequest> normalWaitlist = new LinkedList<>();
        final ReentrantLock lock = new ReentrantLock();

        Doctor(String doctorId, String name, String specialization, int workStart, int workEnd) {
            this.doctorId = doctorId;
            this.name = name;
            this.specialization = specialization;
            this.workStart = workStart;
            this.workEnd = workEnd;
        }

        Integer findEarliestFreeSlot(int durationMinutes) {
            int cursor = workStart;
            for (Appointment appt : schedule.inOrder()) {
                if (appt.startTime - cursor >= durationMinutes) {
                    return cursor;
                }
                cursor = Math.max(cursor, appt.endTime);
            }
            if (workEnd - cursor >= durationMinutes) {
                return cursor;
            }
            return null;
        }

        Integer findFreeSlotInRange(int rangeStart, int rangeEnd, int durationMinutes) {
            int cursor = Math.max(workStart, rangeStart);
            int limit = Math.min(workEnd, rangeEnd);
            for (Appointment appt : schedule.inOrder()) {
                if (appt.endTime <= cursor) {
                    continue;
                }
                if (appt.startTime >= limit) {
                    break;
                }
                if (appt.startTime - cursor >= durationMinutes) {
                    return cursor;
                }
                cursor = Math.max(cursor, appt.endTime);
            }
            if (limit - cursor >= durationMinutes) {
                return cursor;
            }
            return null;
        }
    }

    static class HospitalScheduler {
        private final Map<String, Doctor> doctors = new HashMap<>();
        private final Map<String, Patient> patients = new HashMap<>();
        private final Map<String, Appointment> appointments = new HashMap<>();

        private final AtomicInteger appointmentSeq = new AtomicInteger(1);
        private final AtomicInteger waitlistSeq = new AtomicInteger(1);

        public void registerDoctor(String doctorId, String name, String specialization,
                                   String workStartHHMM, String workEndHHMM) {
            int start = TimeUtil.toMinutes(workStartHHMM);
            int end = TimeUtil.toMinutes(workEndHHMM);
            if (start >= end) {
                throw new IllegalArgumentException("Doctor workStart must be before workEnd.");
            }
            doctors.put(doctorId, new Doctor(doctorId, name, specialization, start, end));
        }

        public void registerPatient(String patientId, String name) {
            patients.put(patientId, new Patient(patientId, name));
        }

        public Appointment bookAppointment(String doctorId, String patientId,
                                           String startHHMM, int durationMinutes, Priority priority) {
            Doctor doc = doctors.get(doctorId);
            if (doc == null) {
                throw new IllegalArgumentException("Doctor not found: " + doctorId);
            }
            if (!patients.containsKey(patientId)) {
                throw new IllegalArgumentException("Patient not found: " + patientId);
            }
            if (durationMinutes <= 0) {
                throw new IllegalArgumentException("Duration must be positive.");
            }

            int start = TimeUtil.toMinutes(startHHMM);
            int end = start + durationMinutes;

            doc.lock.lock();
            try {
                if (start < doc.workStart || end > doc.workEnd) {
                    System.out.printf("Booking rejected: %s-%s outside Dr. %s working hours (%s-%s).%n",
                            TimeUtil.format(start), TimeUtil.format(end), doc.name,
                            TimeUtil.format(doc.workStart), TimeUtil.format(doc.workEnd));
                    return null;
                }

                if (!doc.schedule.hasOverlap(start, end)) {
                    String apptId = "APT-" + appointmentSeq.getAndIncrement();
                    Appointment appt = new Appointment(apptId, doctorId, patientId, start, durationMinutes, priority);
                    doc.schedule.insert(appt);
                    appointments.put(apptId, appt);
                    return appt;
                }

                WaitlistRequest req = new WaitlistRequest(
                        patientId, doctorId, durationMinutes, priority, waitlistSeq.getAndIncrement());
                if (priority == Priority.EMERGENCY || priority == Priority.URGENT) {
                    doc.urgentQueue.offer(req);
                    System.out.printf("Conflict at %s for %s. Added to URGENT Priority Queue (%s).%n",
                            startHHMM, patientId, priority);
                } else {
                    doc.normalWaitlist.offer(req);
                    System.out.printf("Conflict at %s for %s. Added to NORMAL FIFO Waiting Queue.%n",
                            startHHMM, patientId);
                }
                return null;
            } finally {
                doc.lock.unlock();
            }
        }

        public SlotOffer findNextAvailableSlot(String specialization, int durationMinutes) {
            PriorityQueue<SlotOffer> minHeap = new PriorityQueue<>(
                    Comparator.comparingInt(o -> o.startTime));

            for (Doctor doc : doctors.values()) {
                if (specialization != null && !doc.specialization.equalsIgnoreCase(specialization)) {
                    continue;
                }
                doc.lock.lock();
                try {
                    Integer freeStart = doc.findEarliestFreeSlot(durationMinutes);
                    if (freeStart != null) {
                        minHeap.offer(new SlotOffer(
                                doc.doctorId, doc.name, freeStart, freeStart + durationMinutes));
                    }
                } finally {
                    doc.lock.unlock();
                }
            }
            return minHeap.peek();
        }

        public Appointment getNextUpcomingAppointment() {
            PriorityQueue<Appointment> minHeap = new PriorityQueue<>(
                    Comparator.comparingInt(a -> a.startTime));

            for (Doctor doc : doctors.values()) {
                doc.lock.lock();
                try {
                    Appointment earliest = doc.schedule.getEarliestAppointment();
                    if (earliest != null) {
                        minHeap.offer(earliest);
                    }
                } finally {
                    doc.lock.unlock();
                }
            }
            return minHeap.peek();
        }

        public boolean cancelAppointment(String appointmentId) {
            Appointment target = appointments.get(appointmentId);
            if (target == null) {
                return false;
            }
            Doctor doc = doctors.get(target.doctorId);
            doc.lock.lock();
            try {
                if (!appointments.containsKey(appointmentId)) {
                    return false;
                }
                int freedStart = target.startTime;
                int freedEnd = target.endTime;

                doc.schedule.delete(freedStart);
                appointments.remove(appointmentId);
                System.out.printf("Cancelled %s (%s-%s with %s).%n",
                        appointmentId, TimeUtil.format(freedStart), TimeUtil.format(freedEnd), doc.name);

                allocateFreedSlot(doc, freedStart, freedEnd);
                return true;
            } finally {
                doc.lock.unlock();
            }
        }

        public boolean rescheduleAppointment(String appointmentId, String newStartHHMM) {
            Appointment target = appointments.get(appointmentId);
            if (target == null) {
                return false;
            }
            Doctor doc = doctors.get(target.doctorId);
            int newStart = TimeUtil.toMinutes(newStartHHMM);
            int duration = target.getDuration();
            int newEnd = newStart + duration;

            doc.lock.lock();
            try {
                if (newStart < doc.workStart || newEnd > doc.workEnd) {
                    System.out.printf("Reschedule failed: %s-%s outside working hours.%n",
                            TimeUtil.format(newStart), TimeUtil.format(newEnd));
                    return false;
                }

                int oldStart = target.startTime;
                int oldEnd = target.endTime;

                doc.schedule.delete(oldStart);
                if (doc.schedule.hasOverlap(newStart, newEnd)) {
                    doc.schedule.insert(target);
                    System.out.printf("Reschedule failed for %s: slot %s-%s conflicts.%n",
                            appointmentId, TimeUtil.format(newStart), TimeUtil.format(newEnd));
                    return false;
                }

                target.startTime = newStart;
                target.endTime = newEnd;
                doc.schedule.insert(target);
                System.out.printf("Rescheduled %s from %s-%s to %s-%s.%n",
                        appointmentId, TimeUtil.format(oldStart), TimeUtil.format(oldEnd),
                        TimeUtil.format(newStart), TimeUtil.format(newEnd));

                allocateFreedSlot(doc, oldStart, oldEnd);
                return true;
            } finally {
                doc.lock.unlock();
            }
        }

        private void allocateFreedSlot(Doctor doc, int freedStart, int freedEnd) {
            int freedDuration = freedEnd - freedStart;

            List<WaitlistRequest> skippedUrgent = new ArrayList<>();
            while (!doc.urgentQueue.isEmpty()) {
                WaitlistRequest req = doc.urgentQueue.poll();
                if (req.durationMinutes <= freedDuration) {
                    Integer slot = doc.findFreeSlotInRange(freedStart, freedEnd, req.durationMinutes);
                    if (slot != null) {
                        Appointment booked = new Appointment(
                                "APT-" + appointmentSeq.getAndIncrement(),
                                doc.doctorId, req.patientId, slot, req.durationMinutes, req.priority);
                        doc.schedule.insert(booked);
                        appointments.put(booked.appointmentId, booked);
                        System.out.printf("  -> Allocated freed slot to URGENT waitlist patient: %s%n", booked);
                        for (WaitlistRequest s : skippedUrgent) {
                            doc.urgentQueue.offer(s);
                        }
                        return;
                    }
                }
                skippedUrgent.add(req);
            }
            for (WaitlistRequest s : skippedUrgent) {
                doc.urgentQueue.offer(s);
            }

            Iterator<WaitlistRequest> it = doc.normalWaitlist.iterator();
            while (it.hasNext()) {
                WaitlistRequest req = it.next();
                if (req.durationMinutes <= freedDuration) {
                    Integer slot = doc.findFreeSlotInRange(freedStart, freedEnd, req.durationMinutes);
                    if (slot != null) {
                        it.remove();
                        Appointment booked = new Appointment(
                                "APT-" + appointmentSeq.getAndIncrement(),
                                doc.doctorId, req.patientId, slot, req.durationMinutes, req.priority);
                        doc.schedule.insert(booked);
                        appointments.put(booked.appointmentId, booked);
                        System.out.printf("  -> Allocated freed slot to NORMAL waitlist patient: %s%n", booked);
                        return;
                    }
                }
            }
        }

        public void printScheduleReport() {
            System.out.println("\n================ HOSPITAL SCHEDULE REPORT ================");
            for (Doctor doc : doctors.values()) {
                doc.lock.lock();
                try {
                    System.out.printf("Doctor %s (%s) | Specialization: %s | Hours: %s-%s%n",
                            doc.name, doc.doctorId, doc.specialization,
                            TimeUtil.format(doc.workStart), TimeUtil.format(doc.workEnd));
                    List<Appointment> list = doc.schedule.inOrder();
                    if (list.isEmpty()) {
                        System.out.println("  (No appointments scheduled)");
                    } else {
                        for (Appointment a : list) {
                            Patient p = patients.get(a.patientId);
                            String pName = (p != null) ? p.name : a.patientId;
                            System.out.printf("  %s (%s)%n", a, pName);
                        }
                    }
                    System.out.printf("  Urgent Priority Queue size: %d | Normal Waitlist Queue size: %d%n",
                            doc.urgentQueue.size(), doc.normalWaitlist.size());
                } finally {
                    doc.lock.unlock();
                }
            }
            System.out.println("==========================================================\n");
        }
    }

    public static void main(String[] args) {
        if (args.length > 0 && "--interactive".equalsIgnoreCase(args[0])) {
            runInteractiveMenu();
            return;
        }
        runAutomatedDemo();
    }

    private static void runAutomatedDemo() {
        HospitalScheduler scheduler = new HospitalScheduler();

        scheduler.registerDoctor("D1", "Dr. A. Sharma", "Cardiology", "09:00", "13:00");
        scheduler.registerDoctor("D2", "Dr. R. Iyer", "Cardiology", "09:30", "14:00");

        scheduler.registerPatient("P1", "Rahul");
        scheduler.registerPatient("P2", "Sneha");
        scheduler.registerPatient("P3", "Vikram");
        scheduler.registerPatient("P4", "Ananya");
        scheduler.registerPatient("P5", "Kabir");

        System.out.println("--- Booking Initial Appointments ---");
        Appointment a1 = scheduler.bookAppointment("D1", "P1", "09:00", 30, Priority.NORMAL);
        Appointment a2 = scheduler.bookAppointment("D1", "P2", "10:00", 30, Priority.NORMAL);
        System.out.println("Booked: " + a1);
        System.out.println("Booked: " + a2);

        System.out.println("\n--- Testing Conflict Detection & Waitlists ---");
        scheduler.bookAppointment("D1", "P3", "09:15", 30, Priority.NORMAL);
        scheduler.bookAppointment("D1", "P4", "09:00", 30, Priority.EMERGENCY);

        System.out.println("\n--- Min Heap Queries ---");
        SlotOffer nextSlot = scheduler.findNextAvailableSlot("Cardiology", 30);
        if (nextSlot != null) {
            System.out.printf("Next available 30-min Cardiology slot: %s (%s-%s)%n",
                    nextSlot.doctorName, TimeUtil.format(nextSlot.startTime), TimeUtil.format(nextSlot.endTime));
        }
        Appointment upcoming = scheduler.getNextUpcomingAppointment();
        System.out.println("Next upcoming booked appointment across hospital: " + upcoming);

        System.out.println("\n--- Cancelling Appointment APT-1 ---");
        scheduler.cancelAppointment(a1.appointmentId);

        System.out.println("\n--- Rescheduling Appointment APT-2 to 11:00 ---");
        scheduler.rescheduleAppointment(a2.appointmentId, "11:00");

        System.out.println("\n--- Simulating Simultaneous Booking Requests at 10:30 ---");
        Runnable task1 = () -> {
            Appointment res = scheduler.bookAppointment("D1", "P5", "10:30", 30, Priority.NORMAL);
            System.out.println("Thread-1 booking result: " + (res != null ? res : "Waitlisted/Rejected"));
        };
        Runnable task2 = () -> {
            Appointment res = scheduler.bookAppointment("D1", "P1", "10:30", 30, Priority.URGENT);
            System.out.println("Thread-2 booking result: " + (res != null ? res : "Waitlisted/Rejected"));
        };
        Thread t1 = new Thread(task1);
        Thread t2 = new Thread(task2);
        t1.start();
        t2.start();
        try {
            t1.join();
            t2.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        scheduler.printScheduleReport();
    }

    private static void runInteractiveMenu() {
        HospitalScheduler scheduler = new HospitalScheduler();
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.println("1. Register Doctor  2. Register Patient  3. Book  4. Cancel  5. Reschedule  6. Report  0. Exit");
            int choice = Integer.parseInt(sc.nextLine().trim());
            if (choice == 0) break;
            switch (choice) {
                case 1 -> {
                    System.out.print("Doctor ID, Name, Specialization, WorkStart(HH:MM), WorkEnd(HH:MM) (comma-separated): ");
                    String[] p = sc.nextLine().split(",");
                    scheduler.registerDoctor(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim());
                }
                case 2 -> {
                    System.out.print("Patient ID, Name (comma-separated): ");
                    String[] p = sc.nextLine().split(",");
                    scheduler.registerPatient(p[0].trim(), p[1].trim());
                }
                case 3 -> {
                    System.out.print("Doctor ID, Patient ID, Start(HH:MM), Duration(min), Priority(EMERGENCY/URGENT/NORMAL): ");
                    String[] p = sc.nextLine().split(",");
                    Appointment a = scheduler.bookAppointment(
                            p[0].trim(), p[1].trim(), p[2].trim(),
                            Integer.parseInt(p[3].trim()), Priority.valueOf(p[4].trim().toUpperCase()));
                    System.out.println(a != null ? "Booked: " + a : "Added to waiting list / rejected.");
                }
                case 4 -> {
                    System.out.print("Appointment ID: ");
                    System.out.println(scheduler.cancelAppointment(sc.nextLine().trim()) ? "Cancelled." : "Not found.");
                }
                case 5 -> {
                    System.out.print("Appointment ID, NewStart(HH:MM) (comma-separated): ");
                    String[] p = sc.nextLine().split(",");
                    scheduler.rescheduleAppointment(p[0].trim(), p[1].trim());
                }
                case 6 -> scheduler.printScheduleReport();
                default -> System.out.println("Invalid option.");
            }
        }
    }
}
```

### Observed Build & Execution Output (`javac 21.0.12`)

```text
--- Booking Initial Appointments ---
Booked: [APT-1] 09:00-09:30 | Patient: P1 | Priority: NORMAL
Booked: [APT-2] 10:00-10:30 | Patient: P2 | Priority: NORMAL

--- Testing Conflict Detection & Waitlists ---
Conflict at 09:15 for P3. Added to NORMAL FIFO Waiting Queue.
Conflict at 09:00 for P4. Added to URGENT Priority Queue (EMERGENCY).

--- Min Heap Queries ---
Next available 30-min Cardiology slot: Dr. A. Sharma (09:30-10:00)
Next upcoming booked appointment across hospital: [APT-1] 09:00-09:30 | Patient: P1 | Priority: NORMAL

--- Cancelling Appointment APT-1 ---
Cancelled APT-1 (09:00-09:30 with Dr. A. Sharma).
  -> Allocated freed slot to URGENT waitlist patient: [APT-3] 09:00-09:30 | Patient: P4 | Priority: EMERGENCY

--- Rescheduling Appointment APT-2 to 11:00 ---
Rescheduled APT-2 from 10:00-10:30 to 11:00-11:30.
  -> Allocated freed slot to NORMAL waitlist patient: [APT-4] 10:00-10:30 | Patient: P3 | Priority: NORMAL

--- Simulating Simultaneous Booking Requests at 10:30 ---
Conflict at 10:30 for P1. Added to URGENT Priority Queue (URGENT).
Thread-1 booking result: [APT-5] 10:30-11:00 | Patient: P5 | Priority: NORMAL
Thread-2 booking result: Waitlisted/Rejected

================ HOSPITAL SCHEDULE REPORT ================
Doctor Dr. A. Sharma (D1) | Specialization: Cardiology | Hours: 09:00-13:00
  [APT-3] 09:00-09:30 | Patient: P4 | Priority: EMERGENCY (Ananya)
  [APT-4] 10:00-10:30 | Patient: P3 | Priority: NORMAL (Vikram)
  [APT-5] 10:30-11:00 | Patient: P5 | Priority: NORMAL (Kabir)
  [APT-2] 11:00-11:30 | Patient: P2 | Priority: NORMAL (Sneha)
  Urgent Priority Queue size: 1 | Normal Waitlist Queue size: 0
Doctor Dr. R. Iyer (D2) | Specialization: Cardiology | Hours: 09:30-14:00
  (No appointments scheduled)
  Urgent Priority Queue size: 0 | Normal Waitlist Queue size: 0
==========================================================
```

---

## 5. Final Analysis

### Efficiency of Appointment Allocation and Conflict Detection
- **Record Lookup:** Using `HashMap` reduces doctor, patient, and appointment retrieval from $O(n)$ to $O(1)$ average time.
- **Conflict Detection:** Because each doctor's booked intervals are non-overlapping and kept balanced in an AVL tree ($\text{height} = O(\log n)$), `hasOverlap` visits only one path from root to leaf, running in $O(\log n)$ worst-case time.
- **Allocation & Schedule Maintenance:** Both booking (`insert`) and cancellation (`delete`) run in $O(\log n)$ time with at most $O(\log n)$ rotations on cancellation (and $O(1)$ rotations on insertion). Finding the earliest slot across $D$ doctors takes $O(D \cdot n + D \log D)$ when scanning gaps per doctor and comparing candidates in a Min Heap.

### Handling Simultaneous Booking Requests (Preventing Double-Booking)
If two patients concurrently request the same slot (e.g., `10:30–11:00` with `D1`), checking `hasOverlap` without synchronization creates a **check-then-act race condition**: both threads could see `hasOverlap == false` and both insert overlapping intervals.

To prevent double-booking:
1. **Per-Doctor Mutual Exclusion (`ReentrantLock`):** Every `Doctor` owns a dedicated `ReentrantLock`. Booking, cancellation, and rescheduling acquire `doc.lock.lock()` before reading or modifying `doc.schedule` and release it in a `finally` block. Overlapping requests for the same doctor are serialized—one succeeds and the second sees the updated AVL tree, detects the conflict, and is routed to the waitlist—while requests for *different* doctors still execute in parallel.
2. **Atomic Rescheduling with Rollback:** When rescheduling, the old slot is temporarily removed, the new interval is verified, and the original slot is restored immediately if a conflict exists—all inside the same lock acquisition.
3. **Production Extension (Database-Backed Systems):** In multi-server deployments, in-memory locks are paired with database row locks (`SELECT ... FOR UPDATE`), optimistic concurrency version checks, or exclusion constraints on `[start_time, end_time)` per `doctor_id`.

---

## 6. Questions to Be Answered Using DSA

1. **How can an AVL tree organize appointments by time?**
   Each node stores an `Appointment` keyed by its `startTime`. Because left subtrees contain earlier start times and right subtrees contain later start times, and rotations keep the height balanced at $O(\log n)$, insertions, deletions, and time lookups run in $O(\log n)$ time, while an in-order traversal outputs the full schedule in chronological order in $O(n)$ time.

2. **What is an interval overlap?**
   An interval overlap occurs when two half-open time intervals $[s_1, e_1)$ and $[s_2, e_2)$ share at least one common instant of time. Mathematically, they overlap if and only if:
   $$s_1 < e_2 \quad \text{and} \quad s_2 < e_1$$
   (Assuming back-to-back appointments like `09:00–09:30` and `09:30–10:00` are valid and non-overlapping.)

3. **How can a priority queue manage urgent appointments?**
   A priority queue (typically implemented as a binary heap) assigns each request a priority key (e.g., `EMERGENCY = 1`, `URGENT = 2`, `NORMAL = 3`, with sequence number as a tie-breaker). Enqueue and dequeue take $O(\log w)$ time, and `peek()` / `poll()` always extracts the highest-urgency request in $O(\log w)$ so critical patients receive freed slots before routine patients.

4. **How can hashing improve doctor lookup?**
   A hash table computes an array index from `doctorId` using a hash function, enabling direct access to the `Doctor` record (and its schedule) in $O(1)$ average time instead of scanning all $D$ doctors linearly in $O(D)$ time.

5. **Why is a normal queue insufficient for priority-based appointments?**
   A normal queue strictly follows First-In, First-Out (FIFO) order. If three routine checkups enter the queue before a critical emergency patient arrives, a normal queue forces the emergency patient to wait behind all routine requests rather than jumping to the front.

6. **How can a system detect two appointments occupying the same time slot?**
   Compare the requested interval $[s, e)$ against existing intervals in the doctor's AVL tree using $s < \text{node.end} \land \text{node.start} < e$:
   - If $e \le \text{node.start}$, search only the left subtree.
   - If $s \ge \text{node.end}$, search only the right subtree.
   - Otherwise, both inequalities $s < \text{node.end}$ and $e > \text{node.start}$ hold, meaning an overlap (conflict) is detected in $O(\log n)$ time.
