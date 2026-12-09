import java.util.*;

/*
 * Case Study 203: Medical Appointment Scheduling and Doctor Allocation
 * Undergraduate DSA Implementation in Java (Single-Day Scheduling: 09:00 AM - 01:00 PM)
 *
 * Data Structures Used:
 *  1. HashMap        -> Store and look up Doctor and Patient records in O(1) average time
 *  2. AVL Tree       -> Manually implemented self-balancing BST sorted by start time
 *  3. Interval Logic -> O(log n) overlap detection and linear gap scanning
 *  4. Min-Heap       -> PriorityQueue to find the earliest free slot across all doctors
 *  5. PriorityQueue  -> Urgent/Emergency waiting list (ordered by priority, then arrival order)
 *  6. Queue (FIFO)   -> Normal waiting list (first-come, first-served)
 */
public class MedicalAppointmentSystem {

    // ------------------------- Time & Label Helpers -------------------------

    // Validate "HH:MM" format and convert to minutes from midnight; returns -1 if invalid
    static int parseTime(String timeText) {
        if (timeText == null) return -1;
        String trimmed = timeText.trim();
        String[] parts = trimmed.split(":");
        if (parts.length != 2) return -1;
        try {
            int hours = Integer.parseInt(parts[0]);
            int minutes = Integer.parseInt(parts[1]);
            if (hours < 0 || hours > 23 || minutes < 0 || minutes > 59) {
                return -1;
            }
            return hours * 60 + minutes;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static int toMin(String timeText) {
        return parseTime(timeText);
    }

    static String fmt(int totalMinutes) {
        return String.format("%02d:%02d", totalMinutes / 60, totalMinutes % 60);
    }

    static String fmt12(int totalMinutes) {
        int hours = totalMinutes / 60;
        int minutes = totalMinutes % 60;
        String period = (hours < 12) ? "AM" : "PM";
        int hour12 = (hours % 12 == 0) ? 12 : hours % 12;
        return String.format("%02d:%02d %s", hour12, minutes, period);
    }

    static String priorityText(int priority) {
        if (priority == 1) return "Emergency";
        if (priority == 2) return "Urgent";
        return "Normal";
    }

    // ------------------------- Domain Models -------------------------

    static class Patient {
        String id;
        String name;

        Patient(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String toString() {
            return id + " - " + name;
        }
    }

    // Half-open interval [start, end) allows back-to-back bookings like 09:00-09:30 and 09:30-10:00
    static class Appointment {
        String patientId;
        String patient;
        int start;
        int end;
        int priority; // 1 = Emergency, 2 = Urgent, 3 = Normal

        Appointment(String patientId, String patientName, int start, int duration, int priority) {
            this.patientId = patientId;
            this.patient = patientName;
            this.start = start;
            this.end = start + duration;
            this.priority = priority;
        }

        public String toString() {
            return fmt12(start) + " - " + fmt12(end) + " | "
                    + patient + " [" + patientId + "] (" + priorityText(priority) + ")";
        }
    }

    // Waiting-list entry with an arrival counter to keep FIFO tie-breaking for equal priorities
    static class Request {
        String patientId;
        String patient;
        int duration;
        int priority;
        int arrivalOrder;

        Request(String patientId, String patientName, int duration, int priority, int arrivalOrder) {
            this.patientId = patientId;
            this.patient = patientName;
            this.duration = duration;
            this.priority = priority;
            this.arrivalOrder = arrivalOrder;
        }
    }

    // ------------------------- Manual AVL Tree -------------------------

    static class AVLSchedule {
        static class Node {
            Appointment appt;
            int height = 1;
            Node left;
            Node right;

            Node(Appointment appt) {
                this.appt = appt;
            }
        }

        Node root;

        int height(Node n) {
            return n == null ? 0 : n.height;
        }

        int balanceFactor(Node n) {
            return n == null ? 0 : height(n.left) - height(n.right);
        }

        void updateHeight(Node n) {
            n.height = 1 + Math.max(height(n.left), height(n.right));
        }

        Node rightRotate(Node y) {
            Node x = y.left;
            y.left = x.right;
            x.right = y;
            updateHeight(y);
            updateHeight(x);
            return x;
        }

        Node leftRotate(Node x) {
            Node y = x.right;
            x.right = y.left;
            y.left = x;
            updateHeight(x);
            updateHeight(y);
            return y;
        }

        Node balance(Node n) {
            updateHeight(n);
            int bf = balanceFactor(n);

            // Left heavy
            if (bf > 1) {
                if (balanceFactor(n.left) < 0) {
                    n.left = leftRotate(n.left); // LR case
                }
                return rightRotate(n); // LL case
            }
            // Right heavy
            if (bf < -1) {
                if (balanceFactor(n.right) > 0) {
                    n.right = rightRotate(n.right); // RL case
                }
                return leftRotate(n); // RR case
            }
            return n;
        }

        // Interval overlap check in O(log n) because all stored appointments are disjoint
        boolean hasOverlap(Node n, int start, int end) {
            if (n == null) return false;
            if (end <= n.appt.start) return hasOverlap(n.left, start, end);
            if (start >= n.appt.end) return hasOverlap(n.right, start, end);
            return true; // start < n.appt.end && end > n.appt.start
        }

        Appointment find(Node n, int start) {
            if (n == null) return null;
            if (start < n.appt.start) return find(n.left, start);
            if (start > n.appt.start) return find(n.right, start);
            return n.appt;
        }

        Node insert(Node n, Appointment appt) {
            if (n == null) return new Node(appt);
            if (appt.start < n.appt.start) {
                n.left = insert(n.left, appt);
            } else {
                n.right = insert(n.right, appt);
            }
            return balance(n);
        }

        Node delete(Node n, int start) {
            if (n == null) return null;
            if (start < n.appt.start) {
                n.left = delete(n.left, start);
            } else if (start > n.appt.start) {
                n.right = delete(n.right, start);
            } else {
                // Node with 0 or 1 child
                if (n.left == null || n.right == null) {
                    return (n.left != null) ? n.left : n.right;
                }
                // Node with 2 children: replace with in-order successor
                Node successor = n.right;
                while (successor.left != null) {
                    successor = successor.left;
                }
                n.appt = successor.appt;
                n.right = delete(n.right, successor.appt.start);
            }
            return balance(n);
        }

        void inOrder(Node n, List<Appointment> out) {
            if (n == null) return;
            inOrder(n.left, out);
            out.add(n.appt);
            inOrder(n.right, out);
        }
    }

    // ------------------------- Doctor Record -------------------------

    static class Doctor {
        String id;
        String name;
        int workStart = 9 * 60; // 09:00 AM
        int workEnd = 13 * 60;  // 01:00 PM
        AVLSchedule schedule = new AVLSchedule();

        // PriorityQueue ordered by priority first (1 before 2), then FIFO arrivalOrder
        PriorityQueue<Request> urgentPQ = new PriorityQueue<>(
                Comparator.comparingInt((Request r) -> r.priority)
                        .thenComparingInt(r -> r.arrivalOrder)
        );
        Queue<Request> normalQueue = new LinkedList<>();

        Doctor(String id, String name) {
            this.id = id;
            this.name = name;
        }

        // Scan sorted intervals to find the earliest free gap of at least `duration` minutes
            int earliestFreeSlot(int duration) {
                List<Appointment> list = new ArrayList<>();
                schedule.inOrder(schedule.root, list);
                int cur = workStart;
                for (Appointment a : list) {
                    if (a.start - cur >= duration) {
                        return cur;
                    }
                    cur = Math.max(cur, a.end);
                }
                return (workEnd - cur >= duration) ? cur : -1;
            }
        }

    // ------------------------- System Storage & Operations -------------------------

    static Map<String, Doctor> doctors = new HashMap<>();
    static Map<String, Patient> patients = new HashMap<>();
    static int arrivalCounter = 1;

    static boolean addDoctor(String id, String name) {
        if (id == null || id.trim().isEmpty() || name == null || name.trim().isEmpty()) {
            System.out.println("Error: Doctor ID and name cannot be empty.");
            return false;
        }
        String cleanId = id.trim();
        if (doctors.containsKey(cleanId)) {
            System.out.println("Error: Doctor ID '" + cleanId + "' is already registered.");
            return false;
        }
        doctors.put(cleanId, new Doctor(cleanId, name.trim()));
        System.out.println("Registered Doctor: " + cleanId + " - " + name.trim());
        return true;
    }

    static boolean registerPatient(String id, String name) {
        if (id == null || id.trim().isEmpty() || name == null || name.trim().isEmpty()) {
            System.out.println("Error: Patient ID and name cannot be empty.");
            return false;
        }
        String cleanId = id.trim();
        if (patients.containsKey(cleanId)) {
            System.out.println("Error: Patient ID '" + cleanId + "' is already registered.");
            return false;
        }
        patients.put(cleanId, new Patient(cleanId, name.trim()));
        System.out.println("Registered Patient: " + cleanId + " - " + name.trim());
        return true;
    }

    static boolean book(String docId, String patientId, String time, int duration, int priority) {
        if (docId == null || !doctors.containsKey(docId.trim())) {
            System.out.println("Error: Doctor ID '" + docId + "' does not exist.");
            return false;
        }
        if (patientId == null || !patients.containsKey(patientId.trim())) {
            System.out.println("Error: Patient ID '" + patientId + "' is not registered.");
            return false;
        }
        if (duration <= 0) {
            System.out.println("Error: Appointment duration must be greater than 0 minutes.");
            return false;
        }
        if (priority < 1 || priority > 3) {
            System.out.println("Error: Priority must be 1 (Emergency), 2 (Urgent), or 3 (Normal).");
            return false;
        }

        int start = parseTime(time);
        if (start == -1) {
            System.out.println("Error: Invalid time '" + time + "'. Please use HH:MM format (00:00 to 23:59).");
            return false;
        }

        Doctor d = doctors.get(docId.trim());
        Patient p = patients.get(patientId.trim());
        int end = start + duration;

        if (start < d.workStart || end > d.workEnd) {
            System.out.println("Rejected: Appointment (" + fmt12(start) + " - " + fmt12(end)
                    + ") must fit within working hours (" + fmt12(d.workStart) + " - " + fmt12(d.workEnd) + ").");
            return false;
        }

        if (!d.schedule.hasOverlap(d.schedule.root, start, end)) {
            Appointment appt = new Appointment(p.id, p.name, start, duration, priority);
            d.schedule.root = d.schedule.insert(d.schedule.root, appt);
            System.out.println("Booked with " + d.name + ": " + appt);
            return true;
        }

        // Slot overlaps: place into Urgent PriorityQueue or Normal FIFO Queue
        Request req = new Request(p.id, p.name, duration, priority, arrivalCounter++);
        if (priority <= 2) {
            d.urgentPQ.offer(req);
            System.out.println("Slot busy -> Added " + p.name + " [" + p.id + "] to Urgent PriorityQueue ("
                    + priorityText(priority) + ").");
        } else {
            d.normalQueue.offer(req);
            System.out.println("Slot busy -> Added " + p.name + " [" + p.id + "] to Normal FIFO Queue.");
        }
        return true;
    }

    static boolean cancel(String docId, String time) {
        if (docId == null || !doctors.containsKey(docId.trim())) {
            System.out.println("Error: Doctor ID '" + docId + "' does not exist.");
            return false;
        }
        int start = parseTime(time);
        if (start == -1) {
            System.out.println("Error: Invalid time '" + time + "'. Please use HH:MM format.");
            return false;
        }

        Doctor d = doctors.get(docId.trim());
        Appointment target = d.schedule.find(d.schedule.root, start);
        if (target == null) {
            System.out.println("No appointment found starting at " + fmt12(start) + " for " + d.name + ".");
            return false;
        }

        int freedGap = target.end - target.start;
        d.schedule.root = d.schedule.delete(d.schedule.root, start);
        System.out.println("Cancelled: " + target);

        // Simple waitlist rule: check the first urgent request, else the first normal request
        Request promoted = null;
        if (!d.urgentPQ.isEmpty() && d.urgentPQ.peek().duration <= freedGap) {
            promoted = d.urgentPQ.poll();
        } else if (!d.normalQueue.isEmpty() && d.normalQueue.peek().duration <= freedGap) {
            promoted = d.normalQueue.poll();
        }

        if (promoted != null) {
            Appointment replacement = new Appointment(
                    promoted.patientId, promoted.patient, target.start, promoted.duration, promoted.priority);
            d.schedule.root = d.schedule.insert(d.schedule.root, replacement);
            System.out.println("  -> Reassigned freed slot to waiting patient: " + replacement);
        } else if (!d.urgentPQ.isEmpty() || !d.normalQueue.isEmpty()) {
            System.out.println("  -> Freed " + freedGap + " mins slot, but first waiting request does not fit.");
        }
        return true;
    }

    static boolean reschedule(String docId, String oldTime, String newTime) {
        if (docId == null || !doctors.containsKey(docId.trim())) {
            System.out.println("Error: Doctor ID '" + docId + "' does not exist.");
            return false;
        }
        int oldStart = parseTime(oldTime);
        int newStart = parseTime(newTime);
        if (oldStart == -1 || newStart == -1) {
            System.out.println("Error: Invalid time format. Please use HH:MM.");
            return false;
        }

        Doctor d = doctors.get(docId.trim());
        Appointment target = d.schedule.find(d.schedule.root, oldStart);
        if (target == null) {
            System.out.println("No appointment found starting at " + fmt12(oldStart) + " for " + d.name + ".");
            return false;
        }

        int duration = target.end - target.start;
        int newEnd = newStart + duration;
        if (newStart < d.workStart || newEnd > d.workEnd) {
            System.out.println("Reschedule failed: new time (" + fmt12(newStart) + " - " + fmt12(newEnd)
                    + ") is outside working hours (" + fmt12(d.workStart) + " - " + fmt12(d.workEnd) + ").");
            return false;
        }

        // Remove temporarily so shifting an appointment does not collide with its own old slot
        d.schedule.root = d.schedule.delete(d.schedule.root, oldStart);
        if (!d.schedule.hasOverlap(d.schedule.root, newStart, newEnd)) {
            Appointment moved = new Appointment(
                    target.patientId, target.patient, newStart, duration, target.priority);
            d.schedule.root = d.schedule.insert(d.schedule.root, moved);
            System.out.println("Rescheduled: " + moved);
            return true;
        } else {
            // Rollback: preserve the original appointment on conflict
            d.schedule.root = d.schedule.insert(d.schedule.root, target);
            System.out.println("Reschedule failed: new slot (" + fmt12(newStart) + " - " + fmt12(newEnd)
                    + ") overlaps with an existing appointment. Original slot preserved.");
            return false;
        }
    }

    static class SlotCandidate {
        String docId;
        String docName;
        int startTime;

        SlotCandidate(String docId, String docName, int startTime) {
            this.docId = docId;
            this.docName = docName;
            this.startTime = startTime;
        }
    }

    // Min-Heap across doctors to find the earliest available slot
    static void findNextAvailable(int duration) {
        if (duration <= 0) {
            System.out.println("Error: Duration must be greater than 0 minutes.");
            return;
        }
        if (doctors.isEmpty()) {
            System.out.println("No doctors registered yet.");
            return;
        }

        PriorityQueue<SlotCandidate> minHeap = new PriorityQueue<>(
                Comparator.comparingInt(s -> s.startTime)
        );
        for (Doctor d : doctors.values()) {
            int slot = d.earliestFreeSlot(duration);
            if (slot != -1) {
                minHeap.offer(new SlotCandidate(d.id, d.name, slot));
            }
        }

        if (minHeap.isEmpty()) {
            System.out.println("No available slot of " + duration + " minutes exists for any doctor.");
        } else {
            SlotCandidate best = minHeap.peek();
            System.out.println("Next available " + duration + " mins slot: "
                    + best.docName + " (" + best.docId + ") at "
                    + fmt12(best.startTime) + " - " + fmt12(best.startTime + duration));
        }
    }

    static void printSchedule(String docId) {
        if (docId == null || !doctors.containsKey(docId.trim())) {
            System.out.println("Error: Doctor ID '" + docId + "' does not exist.");
            return;
        }
        Doctor d = doctors.get(docId.trim());
        List<Appointment> list = new ArrayList<>();
        d.schedule.inOrder(d.schedule.root, list);

        System.out.println("\n======================================================================");
        System.out.println("Doctor: " + d.name + " (" + d.id + ")  |  Hours: "
                + fmt12(d.workStart) + " - " + fmt12(d.workEnd));
        System.out.println("----------------------------------------------------------------------");

        System.out.println("Confirmed Appointments:");
        if (list.isEmpty()) {
            System.out.println("  (No appointments scheduled yet)");
        } else {
            System.out.printf("  %-3s | %-19s | %-8s | %-18s | %s%n",
                    "No", "Time", "Duration", "Patient", "Priority");
            System.out.println("  ----+---------------------+----------+--------------------+----------");
            int idx = 1;
            for (Appointment a : list) {
                int mins = a.end - a.start;
                System.out.printf("  %-3d | %-19s | %-8s | %-18s | %s%n",
                        idx++, fmt12(a.start) + " - " + fmt12(a.end),
                        mins + " mins", a.patient + " (" + a.patientId + ")", priorityText(a.priority));
            }
        }

        System.out.println("\nAvailable Free Time Slots:");
        int cur = d.workStart;
        boolean hasFree = false;
        for (Appointment a : list) {
            if (a.start > cur) {
                System.out.println("  - " + fmt12(cur) + " - " + fmt12(a.start)
                        + " (" + (a.start - cur) + " mins free)");
                hasFree = true;
            }
            cur = Math.max(cur, a.end);
        }
        if (d.workEnd > cur) {
            System.out.println("  - " + fmt12(cur) + " - " + fmt12(d.workEnd)
                    + " (" + (d.workEnd - cur) + " mins free)");
            hasFree = true;
        }
        if (!hasFree) {
            System.out.println("  - (No free slots remaining)");
        }
        System.out.println("======================================================================\n");
    }

    static void displayWaitingList(String docId) {
        if (docId == null || !doctors.containsKey(docId.trim())) {
            System.out.println("Error: Doctor ID '" + docId + "' does not exist.");
            return;
        }
        Doctor d = doctors.get(docId.trim());

        System.out.println("\n--- Waiting Lists for " + d.name + " (" + d.id + ") ---");
        System.out.println("Urgent / Emergency PriorityQueue:");
        if (d.urgentPQ.isEmpty()) {
            System.out.println("  (Empty)");
        } else {
            List<Request> urgentList = new ArrayList<>(d.urgentPQ);
            urgentList.sort(Comparator.comparingInt((Request r) -> r.priority)
                    .thenComparingInt(r -> r.arrivalOrder));
            for (Request r : urgentList) {
                System.out.println("  - " + r.patient + " [" + r.patientId + "] | "
                        + r.duration + " mins | " + priorityText(r.priority));
            }
        }

        System.out.println("Normal FIFO Queue:");
        if (d.normalQueue.isEmpty()) {
            System.out.println("  (Empty)");
        } else {
            for (Request r : d.normalQueue) {
                System.out.println("  - " + r.patient + " [" + r.patientId + "] | "
                        + r.duration + " mins | Normal");
            }
        }
        System.out.println("--------------------------------------------------\n");
    }

    // ------------------------- Menu Helpers -------------------------

    static int readInt(Scanner sc, String prompt) {
        System.out.print(prompt);
        if (!sc.hasNextLine()) return -1;
        String input = sc.nextLine().trim();
        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException e) {
            return Integer.MIN_VALUE;
        }
    }

    static String readLine(Scanner sc, String prompt) {
        System.out.print(prompt);
        return sc.hasNextLine() ? sc.nextLine().trim() : "";
    }

    static void loadDummyData() {
        System.out.println("--- Loading Sample Data ---");
        addDoctor("D1", "Dr. Sharma");
        addDoctor("D2", "Dr. Iyer");
        addDoctor("D3", "Dr. Verma");

        registerPatient("P1", "Rahul");
        registerPatient("P2", "Sneha");
        registerPatient("P3", "Ananya");
        registerPatient("P4", "Vikram");
        registerPatient("P5", "Meera");
        registerPatient("P6", "Kabir");
        registerPatient("P7", "Priya");
        registerPatient("P8", "Rohan");

        book("D1", "P1", "09:00", 30, 3);
        book("D1", "P2", "09:30", 30, 3);
        book("D1", "P3", "10:30", 30, 1);
        book("D1", "P4", "09:00", 30, 3); // goes to Normal FIFO Queue
        book("D1", "P5", "09:00", 30, 1); // goes to Urgent PriorityQueue

        book("D2", "P6", "09:00", 45, 2);
        book("D2", "P7", "10:00", 30, 3);
        book("D2", "P8", "09:00", 30, 2); // goes to Urgent PriorityQueue
        System.out.println("--- Sample Data Loaded ---");
    }

    public static void main(String[] args) {
        loadDummyData();
        Scanner sc = new Scanner(System.in);
        boolean running = true;

        while (running) {
            System.out.println("\n=== Medical Appointment Scheduling System ===");
            System.out.println("1. Register Doctor");
            System.out.println("2. Register Patient");
            System.out.println("3. Book Appointment");
            System.out.println("4. Cancel Appointment");
            System.out.println("5. Reschedule Appointment");
            System.out.println("6. Find Next Available Slot");
            System.out.println("7. Display Doctor Schedule");
            System.out.println("8. Display Waiting List");
            System.out.println("9. Exit");

            int choice = readInt(sc, "Enter your choice (1-9): ");
            switch (choice) {
                case 1: {
                    String docId = readLine(sc, "Enter Doctor ID: ");
                    String docName = readLine(sc, "Enter Doctor Name: ");
                    addDoctor(docId, docName);
                    break;
                }
                case 2: {
                    String patId = readLine(sc, "Enter Patient ID: ");
                    String patName = readLine(sc, "Enter Patient Name: ");
                    registerPatient(patId, patName);
                    break;
                }
                case 3: {
                    String docId = readLine(sc, "Enter Doctor ID: ");
                    String patId = readLine(sc, "Enter Patient ID: ");
                    String time = readLine(sc, "Enter Start Time (HH:MM, 09:00-13:00): ");
                    int duration = readInt(sc, "Enter Duration (minutes): ");
                    int priority = readInt(sc, "Enter Priority (1=Emergency, 2=Urgent, 3=Normal): ");
                    if (duration == Integer.MIN_VALUE || priority == Integer.MIN_VALUE) {
                        System.out.println("Error: Please enter valid integer values for duration and priority.");
                    } else {
                        book(docId, patId, time, duration, priority);
                    }
                    break;
                }
                case 4: {
                    String docId = readLine(sc, "Enter Doctor ID: ");
                    String time = readLine(sc, "Enter Appointment Start Time to Cancel (HH:MM): ");
                    cancel(docId, time);
                    break;
                }
                case 5: {
                    String docId = readLine(sc, "Enter Doctor ID: ");
                    String oldTime = readLine(sc, "Enter Current Start Time (HH:MM): ");
                    String newTime = readLine(sc, "Enter New Start Time (HH:MM): ");
                    reschedule(docId, oldTime, newTime);
                    break;
                }
                case 6: {
                    int duration = readInt(sc, "Enter Required Duration (minutes): ");
                    if (duration == Integer.MIN_VALUE) {
                        System.out.println("Error: Please enter a valid integer duration.");
                    } else {
                        findNextAvailable(duration);
                    }
                    break;
                }
                case 7: {
                    String docId = readLine(sc, "Enter Doctor ID: ");
                    printSchedule(docId);
                    break;
                }
                case 8: {
                    String docId = readLine(sc, "Enter Doctor ID: ");
                    displayWaitingList(docId);
                    break;
                }
                case 9:
                    running = false;
                    System.out.println("Exiting Medical Appointment Scheduling System.");
                    break;
                case -1:
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice. Please enter a number between 1 and 9.");
            }
        }
        sc.close();
    }
}
