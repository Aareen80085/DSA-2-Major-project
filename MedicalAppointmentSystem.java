import java.util.*;

/*
 * Simplified Hospital Appointment Scheduling System (Viva-Friendly)
 * DSA used:
 *  1. HashMap        -> O(1) doctor lookup
 *  2. AVL Tree       -> O(log n) time-ordered schedule + interval overlap check
 *  3. PriorityQueue  -> Urgent/Emergency waitlist (Min-Heap by priority)
 *  4. Queue          -> Normal FIFO waitlist
 *  5. Min-Heap       -> Find earliest available doctor slot
 */
public class MedicalAppointmentSystem {

    // Helper: convert "09:30" <-> minutes (e.g. 570)
    static int toMin(String t) {
        String[] p = t.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    static String fmt(int m) {
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    static String fmt12(int m) {
        int h = m / 60, min = m % 60;
        String ampm = (h < 12) ? "AM" : "PM";
        int h12 = (h % 12 == 0) ? 12 : h % 12;
        return String.format("%02d:%02d %s", h12, min, ampm);
    }

    static String priorityText(int p) {
        return p == 1 ? "Emergency" : (p == 2 ? "Urgent" : "Normal");
    }

    // Appointment entity (interval = [start, end))
    static class Appointment {
        String patient;
        int start, end, priority; // priority: 1 = Emergency, 2 = Urgent, 3 = Normal

        Appointment(String patient, int start, int duration, int priority) {
            this.patient = patient;
            this.start = start;
            this.end = start + duration;
            this.priority = priority;
        }

        public String toString() {
            return fmt12(start) + " - " + fmt12(end) + " | " + patient + " (" + priorityText(priority) + ")";
        }
    }

    // Waitlist request when a slot is busy
    static class Request {
        String patient;
        int duration, priority;

        Request(String patient, int duration, int priority) {
            this.patient = patient;
            this.duration = duration;
            this.priority = priority;
        }
    }

    // Textbook AVL Tree storing non-overlapping appointments sorted by start time
    static class AVLSchedule {

    //Defining the AVL tree Stucture    
        static class Node {
            Appointment appt;
            int height = 1;
            Node left, right;

            Node(Appointment a) { this.appt = a; }
        }

        Node root;

    // Helping methods for checking balance factors and height
        int height(Node n) { return n == null ? 0 : n.height; }
        int balanceFactor(Node n) { return n == null ? 0 : height(n.left) - height(n.right); }
        void updateHeight(Node n) { n.height = 1 + Math.max(height(n.left), height(n.right)); }
    
        //Defining right rotation
        Node rightRotate(Node y) {
            Node x = y.left;
            y.left = x.right;
            x.right = y;
            updateHeight(y);
            updateHeight(x);
            return x;
        }
        //Defining left rotation
        Node leftRotate(Node x) {
            Node y = x.right;
            x.right = y.left;
            y.left = x;
            updateHeight(x);
            updateHeight(y);
            return y;
        }
        //Balencing the tree after insertion or deletion
        Node balance(Node n) {
            updateHeight(n);
            int bf = balanceFactor(n);
            if (bf > 1) { // Left heavy
                if (balanceFactor(n.left) < 0) n.left = leftRotate(n.left); // LR
                return rightRotate(n); // LL
            }
            if (bf < -1) { // Right heavy
                if (balanceFactor(n.right) > 0) n.right = rightRotate(n.right); // RL
                return leftRotate(n); // RR
            }
            return n;
        }

        // Interval overlap check in O(log n)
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

        Node insert(Node n, Appointment a) {
            if (n == null) return new Node(a);
            if (a.start < n.appt.start) n.left = insert(n.left, a);
            else n.right = insert(n.right, a);
            return balance(n);
        }

        Node delete(Node n, int start) {
            if (n == null) return null;
            if (start < n.appt.start) n.left = delete(n.left, start);
            else if (start > n.appt.start) n.right = delete(n.right, start);
            else {
                if (n.left == null || n.right == null)
                    return (n.left != null) ? n.left : n.right;
                Node succ = n.right;
                while (succ.left != null) succ = succ.left;
                n.appt = succ.appt;
                n.right = delete(n.right, succ.appt.start);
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

    static class Doctor {
        String id, name;
        int workStart = toMin("09:00"), workEnd = toMin("13:00");
        AVLSchedule schedule = new AVLSchedule();
        PriorityQueue<Request> urgentPQ = new PriorityQueue<>(Comparator.comparingInt(r -> r.priority));
        Queue<Request> normalQueue = new LinkedList<>();

        Doctor(String id, String name) {
            this.id = id;
            this.name = name;
        }

        // Scan gaps between sorted appointments to find earliest free slot
        int earliestFreeSlot(int duration) {
            List<Appointment> list = new ArrayList<>();
            schedule.inOrder(schedule.root, list);
            int cur = workStart;
            for (Appointment a : list) {
                if (a.start - cur >= duration) return cur;
                cur = Math.max(cur, a.end);
            }
            return (workEnd - cur >= duration) ? cur : -1;
        }
    }

    // HashMap for O(1) doctor lookup
    static Map<String, Doctor> doctors = new HashMap<>();

    static void addDoctor(String id, String name) {
        doctors.put(id, new Doctor(id, name));
    }

    static void book(String docId, String patient, String time, int duration, int priority) {
        Doctor d = doctors.get(docId);
        int start = toMin(time), end = start + duration;

        if (start < d.workStart || end > d.workEnd) {
            System.out.println("Rejected: outside working hours.");
            return;
        }
        if (!d.schedule.hasOverlap(d.schedule.root, start, end)) {
            Appointment a = new Appointment(patient, start, duration, priority);
            d.schedule.root = d.schedule.insert(d.schedule.root, a);
            System.out.println("Booked with " + d.name + ": " + a);
        } else {
            Request req = new Request(patient, duration, priority);
            if (priority <= 2) {
                d.urgentPQ.offer(req);
                System.out.println("Slot busy -> Added " + patient + " to Urgent PriorityQueue.");
            } else {
                d.normalQueue.offer(req);
                System.out.println("Slot busy -> Added " + patient + " to Normal FIFO Queue.");
            }
        }
    }

    static void cancel(String docId, String time) {
        Doctor d = doctors.get(docId);
        int start = toMin(time);
        Appointment target = d.schedule.find(d.schedule.root, start);
        if (target == null) return;

        int freedGap = target.end - target.start;
        d.schedule.root = d.schedule.delete(d.schedule.root, start);
        System.out.println("Cancelled: " + target);

        // Give freed slot to Urgent PriorityQueue first, else Normal Queue
        Request next = (!d.urgentPQ.isEmpty() && d.urgentPQ.peek().duration <= freedGap)
                ? d.urgentPQ.poll()
                : (!d.normalQueue.isEmpty() && d.normalQueue.peek().duration <= freedGap ? d.normalQueue.poll() : null);

        if (next != null) {
            Appointment a = new Appointment(next.patient, target.start, next.duration, next.priority);
            d.schedule.root = d.schedule.insert(d.schedule.root, a);
            System.out.println("  -> Reassigned freed slot to waitlist: " + a);
        }
    }

    static void reschedule(String docId, String oldTime, String newTime) {
        Doctor d = doctors.get(docId);
        int oldStart = toMin(oldTime), newStart = toMin(newTime);
        Appointment target = d.schedule.find(d.schedule.root, oldStart);
        if (target == null) return;

        int duration = target.end - target.start;
        d.schedule.root = d.schedule.delete(d.schedule.root, oldStart);

        if (!d.schedule.hasOverlap(d.schedule.root, newStart, newStart + duration)) {
            Appointment moved = new Appointment(target.patient, newStart, duration, target.priority);
            d.schedule.root = d.schedule.insert(d.schedule.root, moved);
            System.out.println("Rescheduled " + target.patient + " to " + fmt(newStart));
        } else {
            d.schedule.root = d.schedule.insert(d.schedule.root, target); // restore old slot
            System.out.println("Reschedule failed: new slot overlaps.");
        }
    }

    // Min-Heap across doctors to find the earliest available slot
    static void findNextAvailable(int duration) {
        PriorityQueue<String[]> minHeap = new PriorityQueue<>(
                Comparator.comparingInt(x -> Integer.parseInt(x[1])));
        for (Doctor d : doctors.values()) {
            int slot = d.earliestFreeSlot(duration);
            if (slot != -1) minHeap.offer(new String[]{d.name, String.valueOf(slot)});
        }
        if (!minHeap.isEmpty()) {
            String[] best = minHeap.peek();
            System.out.println("Next available " + duration + "m slot: " + best[0]
                    + " at " + fmt(Integer.parseInt(best[1])));
        }
    }

    static void printSchedule(String docId) {
        Doctor d = doctors.get(docId);
        if (d == null) {
            System.out.println("Doctor not found: " + docId);
            return;
        }

        List<Appointment> list = new ArrayList<>();
        d.schedule.inOrder(d.schedule.root, list);

        System.out.println("\n================================================================");
        System.out.println("Doctor: " + d.name + " (" + d.id + ")  |  Hours: "
                + fmt12(d.workStart) + " - " + fmt12(d.workEnd));
        System.out.println("----------------------------------------------------------------");

        System.out.println("Confirmed Appointments:");
        if (list.isEmpty()) {
            System.out.println("  (No appointments scheduled yet)");
        } else {
            System.out.printf("  %-3s | %-19s | %-8s | %-12s | %s%n",
                    "No", "Time", "Duration", "Patient", "Priority");
            System.out.println("  ----+---------------------+----------+--------------+----------");
            int idx = 1;
            for (Appointment a : list) {
                int mins = a.end - a.start;
                System.out.printf("  %-3d | %-19s | %-8s | %-12s | %s%n",
                        idx++, fmt12(a.start) + " - " + fmt12(a.end),
                        mins + " mins", a.patient, priorityText(a.priority));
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
        if (!hasFree) System.out.println("  - (No free slots remaining)");

        System.out.println("\nUrgent / Emergency Waiting List:");
        if (d.urgentPQ.isEmpty()) {
            System.out.println("  - (No patients waiting)");
        } else {
            List<Request> urgent = new ArrayList<>(d.urgentPQ);
            urgent.sort(Comparator.comparingInt(r -> r.priority));
            for (Request r : urgent) {
                System.out.println("  - " + r.patient + " (" + r.duration + " mins, "
                        + priorityText(r.priority) + ")");
            }
        }

        System.out.println("\nNormal Waiting List:");
        if (d.normalQueue.isEmpty()) {
            System.out.println("  - (No patients waiting)");
        } else {
            for (Request r : d.normalQueue) {
                System.out.println("  - " + r.patient + " (" + r.duration + " mins, Normal)");
            }
        }
        System.out.println("================================================================\n");
    }

    public static void main(String[] args) {
        addDoctor("D1", "Dr. Sharma");
        addDoctor("D2", "Dr. Iyer");

        book("D1", "Rahul", "09:00", 30, 3);
        book("D1", "Sneha", "10:00", 30, 3);
        book("D1", "Vikram", "09:00", 30, 3); // Conflict -> Normal Queue
        book("D1", "Ananya", "09:00", 30, 1); // Conflict -> Urgent PriorityQueue

        findNextAvailable(30);               // Min-Heap query
        cancel("D1", "09:00");               // Assigns 09:00 to Ananya (Priority 1)
        reschedule("D1", "10:00", "11:00");  // Moves Sneha to 11:00
        printSchedule("D1");
    }
}
