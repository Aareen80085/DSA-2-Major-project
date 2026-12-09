import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Interactive GUI Visualizer for MedicalAppointmentSystem & AddAppointment.
 * Visualizes:
 *  1. Color-coded Doctor Timeline (09:00 AM - 01:00 PM)
 *  2. Live AVL Tree structure (nodes, edges, height, balance factor)
 *  3. Urgent PriorityQueue (Min-Heap) & Normal FIFO Waiting Queue
 *  4. Interactive Booking & Cancellation controls
 */
public class ScheduleVisualizer extends JFrame {

    private final JComboBox<String> doctorBox = new JComboBox<>();
    private final JTextField patientField = new JTextField("Karan", 8);
    private final JTextField timeField = new JTextField("10:00", 5);
    private final JTextField durationField = new JTextField("30", 3);
    private final JComboBox<String> priorityBox = new JComboBox<>(
            new String[]{"1 - Emergency", "2 - Urgent", "3 - Normal"});
    private final JTextField cancelTimeField = new JTextField("09:00", 5);
    private final JLabel statusLabel = new JLabel("Ready. Loaded dummy data.");

    private final TimelinePanel timelinePanel = new TimelinePanel();
    private final AVLTreePanel avlPanel = new AVLTreePanel();
    private final JTextArea urgentArea = new JTextArea(6, 26);
    private final JTextArea normalArea = new JTextArea(6, 26);

    public ScheduleVisualizer() {
        super("Hospital Appointment & AVL Tree Visualizer");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1120, 720);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        // Populate Doctor dropdown
        for (MedicalAppointmentSystem.Doctor d : MedicalAppointmentSystem.doctors.values()) {
            doctorBox.addItem(d.id + " - " + d.name);
        }
        doctorBox.addActionListener(e -> refreshViews());

        // Top Controls Panel
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        topPanel.setBorder(new TitledBorder("Controls"));
        topPanel.add(new JLabel("Doctor:"));
        topPanel.add(doctorBox);
        topPanel.add(new JLabel("Patient:"));
        topPanel.add(patientField);
        topPanel.add(new JLabel("Time (HH:MM):"));
        topPanel.add(timeField);
        topPanel.add(new JLabel("Mins:"));
        topPanel.add(durationField);
        topPanel.add(new JLabel("Priority:"));
        topPanel.add(priorityBox);

        JButton bookBtn = new JButton("Book");
        bookBtn.addActionListener(e -> onBook());
        topPanel.add(bookBtn);

        topPanel.add(new JLabel(" | Cancel Time:"));
        topPanel.add(cancelTimeField);
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> onCancel());
        topPanel.add(cancelBtn);

        add(topPanel, BorderLayout.NORTH);

        // Center Split: Left = Timeline + Waitlists, Right = Live AVL Tree
        JPanel leftPanel = new JPanel(new BorderLayout(6, 6));
        timelinePanel.setBorder(new TitledBorder("Doctor Schedule Timeline"));
        timelinePanel.setPreferredSize(new Dimension(520, 320));
        leftPanel.add(timelinePanel, BorderLayout.CENTER);

        JPanel waitPanel = new JPanel(new GridLayout(1, 2, 6, 6));
        urgentArea.setEditable(false);
        normalArea.setEditable(false);
        urgentArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        normalArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JScrollPane urgentScroll = new JScrollPane(urgentArea);
        urgentScroll.setBorder(new TitledBorder("Urgent PriorityQueue (Min-Heap)"));
        JScrollPane normalScroll = new JScrollPane(normalArea);
        normalScroll.setBorder(new TitledBorder("Normal Waiting List (FIFO Queue)"));
        waitPanel.add(urgentScroll);
        waitPanel.add(normalScroll);
        leftPanel.add(waitPanel, BorderLayout.SOUTH);

        avlPanel.setBorder(new TitledBorder("AVL Tree Structure (Sorted by Start Time)"));
        avlPanel.setPreferredSize(new Dimension(560, 520));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, avlPanel);
        splitPane.setResizeWeight(0.48);
        add(splitPane, BorderLayout.CENTER);

        // Bottom Status Bar
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        add(statusLabel, BorderLayout.SOUTH);

        refreshViews();
    }

    private MedicalAppointmentSystem.Doctor selectedDoctor() {
        String item = (String) doctorBox.getSelectedItem();
        if (item == null) return null;
        String docId = item.split(" - ")[0].trim();
        return MedicalAppointmentSystem.doctors.get(docId);
    }

    private void onBook() {
        MedicalAppointmentSystem.Doctor d = selectedDoctor();
        if (d == null) return;
        try {
            String patient = patientField.getText().trim();
            String time = timeField.getText().trim();
            int duration = Integer.parseInt(durationField.getText().trim());
            int priority = priorityBox.getSelectedIndex() + 1;

            boolean ok = bookWithPriority(d.id, patient, time, duration, priority);
            statusLabel.setText(ok
                    ? "Processed booking for " + patient + " at " + time + " (" + MedicalAppointmentSystem.priorityText(priority) + ")."
                    : "Booking rejected. Check time/duration/working hours.");
        } catch (NumberFormatException ex) {
            statusLabel.setText("Invalid duration number.");
        }
        refreshViews();
    }

    private static boolean bookWithPriority(String docId, String patient,
                                            String time, int duration, int priority) {
        MedicalAppointmentSystem.Doctor d = MedicalAppointmentSystem.doctors.get(docId);
        if (d == null || patient == null || patient.isEmpty() || duration <= 0 || priority < 1 || priority > 3) {
            return false;
        }
        int start;
        try {
            String[] parts = time.trim().split(":");
            if (parts.length != 2) return false;
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            if (h < 0 || h > 23 || m < 0 || m > 59) return false;
            start = MedicalAppointmentSystem.toMin(time.trim());
        } catch (Exception e) {
            return false;
        }

        int end = start + duration;
        if (start < d.workStart || end > d.workEnd) {
            return false;
        }

        if (!d.schedule.hasOverlap(d.schedule.root, start, end)) {
            MedicalAppointmentSystem.book(docId, patient, time.trim(), duration, priority);
            return true;
        }

        if (priority <= 2) {
            List<MedicalAppointmentSystem.Appointment> all = new ArrayList<>();
            d.schedule.inOrder(d.schedule.root, all);
            List<MedicalAppointmentSystem.Appointment> overlapping = new ArrayList<>();
            boolean canPreempt = true;
            for (MedicalAppointmentSystem.Appointment a : all) {
                if (a.start < end && start < a.end) {
                    overlapping.add(a);
                    if (a.priority <= priority) {
                        canPreempt = false;
                        break;
                    }
                }
            }
            if (canPreempt && !overlapping.isEmpty()) {
                for (MedicalAppointmentSystem.Appointment a : overlapping) {
                    d.schedule.root = d.schedule.delete(d.schedule.root, a.start);
                }
                MedicalAppointmentSystem.Appointment urgentAppt =
                        new MedicalAppointmentSystem.Appointment(patient, start, duration, priority);
                d.schedule.root = d.schedule.insert(d.schedule.root, urgentAppt);
                for (MedicalAppointmentSystem.Appointment displaced : overlapping) {
                    int dur = displaced.end - displaced.start;
                    int nextSlot = d.earliestFreeSlot(dur);
                    if (nextSlot != -1) {
                        d.schedule.root = d.schedule.insert(d.schedule.root,
                                new MedicalAppointmentSystem.Appointment(displaced.patient, nextSlot, dur, displaced.priority));
                    } else if (displaced.priority <= 2) {
                        d.urgentPQ.offer(new MedicalAppointmentSystem.Request(displaced.patient, dur, displaced.priority));
                    } else {
                        d.normalQueue.offer(new MedicalAppointmentSystem.Request(displaced.patient, dur, displaced.priority));
                    }
                }
                return true;
            }
        }

        MedicalAppointmentSystem.book(docId, patient, time.trim(), duration, priority);
        return true;
    }

    private static void loadDummyData() {
        MedicalAppointmentSystem.addDoctor("D1", "Dr. Sharma");
        MedicalAppointmentSystem.addDoctor("D2", "Dr. Iyer");
        MedicalAppointmentSystem.addDoctor("D3", "Dr. Verma");

        bookWithPriority("D1", "Rahul", "09:00", 30, 3);
        bookWithPriority("D1", "Ananya", "09:30", 30, 1);
        bookWithPriority("D1", "Sneha", "10:30", 30, 2);
        bookWithPriority("D1", "Meera", "09:30", 30, 1);
        bookWithPriority("D1", "Vikram", "09:00", 30, 3);

        bookWithPriority("D2", "Kabir", "09:00", 45, 2);
        bookWithPriority("D2", "Priya", "10:00", 30, 3);
        bookWithPriority("D2", "Rohan", "09:00", 30, 2);

        bookWithPriority("D3", "Neha", "11:00", 30, 3);
    }

    private void onCancel() {
        MedicalAppointmentSystem.Doctor d = selectedDoctor();
        if (d == null) return;
        String time = cancelTimeField.getText().trim();
        try {
            int start = MedicalAppointmentSystem.toMin(time);
            boolean existed = d.schedule.find(d.schedule.root, start) != null;
            MedicalAppointmentSystem.cancel(d.id, time);
            statusLabel.setText(existed
                    ? "Cancelled " + time + " for " + d.name + " (waitlist checked)."
                    : "No appointment starting at " + time + " for " + d.name + ".");
        } catch (Exception ex) {
            statusLabel.setText("Enter valid HH:MM time to cancel.");
        }
        refreshViews();
    }

    private void refreshViews() {
        MedicalAppointmentSystem.Doctor d = selectedDoctor();
        timelinePanel.setDoctor(d);
        avlPanel.setDoctor(d);

        if (d != null) {
            StringBuilder ub = new StringBuilder();
            if (d.urgentPQ.isEmpty()) {
                ub.append("(Empty)");
            } else {
                List<MedicalAppointmentSystem.Request> list = new ArrayList<>(d.urgentPQ);
                list.sort(Comparator.comparingInt(r -> r.priority));
                for (MedicalAppointmentSystem.Request r : list) {
                    ub.append(r.patient).append(" | ").append(r.duration).append("m | ")
                      .append(MedicalAppointmentSystem.priorityText(r.priority)).append("\n");
                }
            }
            urgentArea.setText(ub.toString());

            StringBuilder nb = new StringBuilder();
            if (d.normalQueue.isEmpty()) {
                nb.append("(Empty)");
            } else {
                for (MedicalAppointmentSystem.Request r : d.normalQueue) {
                    nb.append(r.patient).append(" | ").append(r.duration).append("m | Normal\n");
                }
            }
            normalArea.setText(nb.toString());
        }
        repaint();
    }

    private static Color colorForPriority(int priority) {
        return switch (priority) {
            case 1 -> new Color(220, 76, 70);   // Emergency = Red
            case 2 -> new Color(240, 145, 45);  // Urgent = Orange
            default -> new Color(66, 133, 244); // Normal = Blue
        };
    }

    // ------------------------- Timeline Canvas -------------------------

    static class TimelinePanel extends JPanel {
        private MedicalAppointmentSystem.Doctor doctor;

        void setDoctor(MedicalAppointmentSystem.Doctor doctor) {
            this.doctor = doctor;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (doctor == null) return;

            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int padLeft = 80, padRight = 25, top = 40;
            int barWidth = Math.max(200, getWidth() - padLeft - padRight);
            int totalMins = doctor.workEnd - doctor.workStart;
            int height = Math.max(180, getHeight() - 70);

            // Background slot area (free)
            g2.setColor(new Color(235, 247, 235));
            g2.fillRect(padLeft, top, barWidth, height);
            g2.setColor(new Color(170, 205, 170));
            g2.drawRect(padLeft, top, barWidth, height);

            // Hour grid lines
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            for (int m = doctor.workStart; m <= doctor.workEnd; m += 30) {
                int y = top + (int) ((m - doctor.workStart) * 1.0 / totalMins * height);
                g2.setColor(new Color(210, 225, 210));
                g2.drawLine(padLeft, y, padLeft + barWidth, y);
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(MedicalAppointmentSystem.fmt12(m), 8, y + 4);
            }

            // Booked appointments from AVL tree
            List<MedicalAppointmentSystem.Appointment> appts = new ArrayList<>();
            doctor.schedule.inOrder(doctor.schedule.root, appts);
            for (MedicalAppointmentSystem.Appointment a : appts) {
                int y1 = top + (int) ((a.start - doctor.workStart) * 1.0 / totalMins * height);
                int y2 = top + (int) ((a.end - doctor.workStart) * 1.0 / totalMins * height);
                int h = Math.max(18, y2 - y1);

                g2.setColor(colorForPriority(a.priority));
                g2.fillRoundRect(padLeft + 4, y1 + 1, barWidth - 8, h - 2, 8, 8);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                String label = MedicalAppointmentSystem.fmt12(a.start) + " - "
                        + MedicalAppointmentSystem.fmt12(a.end) + " | "
                        + a.patient + " (" + MedicalAppointmentSystem.priorityText(a.priority) + ")";
                g2.drawString(label, padLeft + 12, y1 + h / 2 + 4);
            }

            // Legend
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            g2.setColor(colorForPriority(1)); g2.fillRect(padLeft, 20, 10, 10);
            g2.setColor(Color.BLACK);         g2.drawString("Emergency", padLeft + 14, 29);
            g2.setColor(colorForPriority(2)); g2.fillRect(padLeft + 90, 20, 10, 10);
            g2.setColor(Color.BLACK);         g2.drawString("Urgent", padLeft + 104, 29);
            g2.setColor(colorForPriority(3)); g2.fillRect(padLeft + 160, 20, 10, 10);
            g2.setColor(Color.BLACK);         g2.drawString("Normal", padLeft + 174, 29);
            g2.setColor(new Color(220, 242, 220)); g2.fillRect(padLeft + 230, 20, 10, 10);
            g2.setColor(Color.BLACK);         g2.drawString("Free Slot", padLeft + 244, 29);
        }
    }

    // ------------------------- AVL Tree Canvas -------------------------

    static class AVLTreePanel extends JPanel {
        private MedicalAppointmentSystem.Doctor doctor;

        void setDoctor(MedicalAppointmentSystem.Doctor doctor) {
            this.doctor = doctor;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (doctor == null) return;

            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (doctor.schedule.root == null) {
                g2.setColor(Color.GRAY);
                g2.drawString("AVL Tree is empty for " + doctor.name, 20, 45);
                return;
            }
            drawNode(g2, doctor.schedule.root, getWidth() / 2, 65, Math.max(55, getWidth() / 4));
        }

        private void drawNode(Graphics2D g2, MedicalAppointmentSystem.AVLSchedule.Node node,
                              int x, int y, int xOffset) {
            if (node == null) return;

            int yStep = 90;
            g2.setColor(Color.DARK_GRAY);
            g2.setStroke(new BasicStroke(1.5f));
            if (node.left != null) {
                g2.drawLine(x, y, x - xOffset, y + yStep);
                drawNode(g2, node.left, x - xOffset, y + yStep, Math.max(35, xOffset / 2));
            }
            if (node.right != null) {
                g2.drawLine(x, y, x + xOffset, y + yStep);
                drawNode(g2, node.right, x + xOffset, y + yStep, Math.max(35, xOffset / 2));
            }

            int r = 30;
            g2.setColor(colorForPriority(node.appt.priority));
            g2.fillOval(x - r, y - r, 2 * r, 2 * r);
            g2.setColor(Color.BLACK);
            g2.drawOval(x - r, y - r, 2 * r, 2 * r);

            // Time + patient inside node
            g2.setColor(Color.WHITE);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            String timeStr = MedicalAppointmentSystem.fmt(node.appt.start);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(timeStr, x - fm.stringWidth(timeStr) / 2, y - 2);

            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
            String nameStr = node.appt.patient.length() > 8
                    ? node.appt.patient.substring(0, 8) : node.appt.patient;
            fm = g2.getFontMetrics();
            g2.drawString(nameStr, x - fm.stringWidth(nameStr) / 2, y + 12);

            // Height & Balance Factor label below node
            int bf = doctor.schedule.balanceFactor(node);
            String meta = "h=" + node.height + " bf=" + bf;
            g2.setColor(Color.DARK_GRAY);
            fm = g2.getFontMetrics();
            g2.drawString(meta, x - fm.stringWidth(meta) / 2, y + r + 14);
        }
    }

    // ------------------------- Console Fallback (Headless) -------------------------

    private static void printAsciiTree(MedicalAppointmentSystem.AVLSchedule.Node node,
                                       MedicalAppointmentSystem.AVLSchedule tree,
                                       String prefix, boolean isLeft) {
        if (node == null) return;
        printAsciiTree(node.right, tree, prefix + (isLeft ? "│   " : "    "), false);
        System.out.println(prefix + (isLeft ? "└── " : "┌── ")
                + MedicalAppointmentSystem.fmt(node.appt.start) + " "
                + node.appt.patient + " (" + MedicalAppointmentSystem.priorityText(node.appt.priority)
                + ") [h=" + node.height + ", bf=" + tree.balanceFactor(node) + "]");
        printAsciiTree(node.left, tree, prefix + (isLeft ? "    " : "│   "), true);
    }

    public static void main(String[] args) {
        loadDummyData();

        if (GraphicsEnvironment.isHeadless()) {
            for (MedicalAppointmentSystem.Doctor d : MedicalAppointmentSystem.doctors.values()) {
                MedicalAppointmentSystem.printSchedule(d.id);
                System.out.println("AVL Tree (" + d.name + "):");
                printAsciiTree(d.schedule.root, d.schedule, "", true);
            }
            return;
        }

        SwingUtilities.invokeLater(() -> new ScheduleVisualizer().setVisible(true));
    }
}
