import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Interactive GUI Visualizer for MedicalAppointmentSystem.
 * Visualizes:
 *  1. HashMap lookup trace (selectedDoctor / Lookup Doctor)
 *  2. AVL Tree find() path highlighting (AVL Find / Cancel)
 *  3. AVL Tree hasOverlap() interval search path & conflict highlighting (Book)
 *  4. Color-coded Doctor Timeline + Live AVL Tree + Urgent/Normal Waitlists
 */
public class ScheduleVisualizer extends JFrame {

    private final JComboBox<String> doctorBox = new JComboBox<>();
    private final JTextField docSearchField = new JTextField("D1", 4);
    private final JTextField patientField = new JTextField("Karan", 7);
    private final JTextField timeField = new JTextField("10:00", 5);
    private final JTextField durationField = new JTextField("30", 3);
    private final JComboBox<String> priorityBox = new JComboBox<>(
            new String[]{"1 - Emergency", "2 - Urgent", "3 - Normal"});
    private final JTextField searchTimeField = new JTextField("09:30", 5);
    private final JTextField cancelTimeField = new JTextField("09:00", 5);

    private final JTextArea traceArea = new JTextArea(5, 80);
    private final JLabel statusLabel = new JLabel("Ready. Loaded dummy data.");

    private final TimelinePanel timelinePanel = new TimelinePanel();
    private final AVLTreePanel avlPanel = new AVLTreePanel();
    private final JTextArea urgentArea = new JTextArea(5, 26);
    private final JTextArea normalArea = new JTextArea(5, 26);

    public ScheduleVisualizer() {
        super("Hospital Appointment & DSA Visualizer");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 780);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        for (MedicalAppointmentSystem.Doctor d : MedicalAppointmentSystem.doctors.values()) {
            doctorBox.addItem(d.id + " - " + d.name);
        }
        doctorBox.addActionListener(e -> onDoctorSelected());

        // Top Controls Panel (2 clean rows)
        JPanel topPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        topPanel.setBorder(new TitledBorder("Controls (HashMap Lookup, AVL Interval Check, AVL Find, Cancel)"));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        row1.add(new JLabel("Doctor:"));
        row1.add(doctorBox);
        row1.add(new JLabel(" | Lookup ID:"));
        row1.add(docSearchField);
        JButton lookupDocBtn = new JButton("HashMap Lookup");
        lookupDocBtn.addActionListener(e -> onLookupDoctor());
        row1.add(lookupDocBtn);

        row1.add(new JLabel(" | Find Time (HH:MM):"));
        row1.add(searchTimeField);
        JButton findBtn = new JButton("AVL Find");
        findBtn.addActionListener(e -> onFindAppointment());
        row1.add(findBtn);

        row1.add(new JLabel(" | Cancel Time:"));
        row1.add(cancelTimeField);
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> onCancel());
        row1.add(cancelBtn);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        row2.add(new JLabel("New Booking -> Patient:"));
        row2.add(patientField);
        row2.add(new JLabel("Time (HH:MM):"));
        row2.add(timeField);
        row2.add(new JLabel("Mins:"));
        row2.add(durationField);
        row2.add(new JLabel("Priority:"));
        row2.add(priorityBox);
        JButton bookBtn = new JButton("Book (Trace hasOverlap)");
        bookBtn.addActionListener(e -> onBook());
        row2.add(bookBtn);

        topPanel.add(row1);
        topPanel.add(row2);
        add(topPanel, BorderLayout.NORTH);

        // Center Split: Left = Timeline + Waitlists, Right = Live AVL Tree
        JPanel leftPanel = new JPanel(new BorderLayout(6, 6));
        timelinePanel.setBorder(new TitledBorder("Doctor Schedule Timeline"));
        timelinePanel.setPreferredSize(new Dimension(540, 320));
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

        avlPanel.setBorder(new TitledBorder("AVL Tree Structure (Gold = Visited Path, Green = Found/Booked, Purple = Overlap)"));
        avlPanel.setPreferredSize(new Dimension(600, 480));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, avlPanel);
        splitPane.setResizeWeight(0.46);
        add(splitPane, BorderLayout.CENTER);

        // Bottom: DSA Step-by-Step Trace Log + Status Bar
        JPanel bottomPanel = new JPanel(new BorderLayout(4, 4));
        traceArea.setEditable(false);
        traceArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane traceScroll = new JScrollPane(traceArea);
        traceScroll.setBorder(new TitledBorder("DSA Operation Trace (HashMap / AVL find / AVL hasOverlap)"));
        bottomPanel.add(traceScroll, BorderLayout.CENTER);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 8, 4, 8));
        bottomPanel.add(statusLabel, BorderLayout.SOUTH);
        add(bottomPanel, BorderLayout.SOUTH);

        onDoctorSelected();
    }

    private MedicalAppointmentSystem.Doctor selectedDoctor() {
        String item = (String) doctorBox.getSelectedItem();
        if (item == null) return null;
        String docId = item.split(" - ")[0].trim();
        return MedicalAppointmentSystem.doctors.get(docId);
    }

    private void clearHighlights() {
        avlPanel.clearHighlights();
        timelinePanel.clearHighlights();
    }

    // 1. Visualize selectedDoctor() / HashMap lookup
    private void onDoctorSelected() {
        clearHighlights();
        MedicalAppointmentSystem.Doctor d = selectedDoctor();
        if (d != null) {
            docSearchField.setText(d.id);
            traceArea.setText(buildHashMapTrace(d.id, d));
            statusLabel.setText("HashMap lookup: doctors.get(\"" + d.id + "\") -> " + d.name);
        }
        refreshViews();
    }

    private void onLookupDoctor() {
        clearHighlights();
        String id = docSearchField.getText().trim();
        MedicalAppointmentSystem.Doctor found = MedicalAppointmentSystem.doctors.get(id);
        traceArea.setText(buildHashMapTrace(id, found));

        if (found != null) {
            for (int i = 0; i < doctorBox.getItemCount(); i++) {
                if (doctorBox.getItemAt(i).startsWith(id + " - ")) {
                    doctorBox.setSelectedIndex(i);
                    break;
                }
            }
            statusLabel.setText("HashMap Hit: doctors.get(\"" + id + "\") found " + found.name + " in O(1).");
        } else {
            statusLabel.setText("HashMap Miss: doctors.get(\"" + id + "\") returned null.");
        }
        refreshViews();
    }

    private String buildHashMapTrace(String key, MedicalAppointmentSystem.Doctor result) {
        StringBuilder sb = new StringBuilder();
        sb.append("[HashMap Lookup] doctors.get(\"").append(key).append("\")\n");
        sb.append("  Key hashCode : ").append(key.hashCode()).append("\n");
        sb.append("  Known keys   : ").append(MedicalAppointmentSystem.doctors.keySet()).append("\n");
        sb.append("  Result (O(1)): ").append(result != null
                ? result.name + " (Hours: " + MedicalAppointmentSystem.fmt12(result.workStart)
                + " - " + MedicalAppointmentSystem.fmt12(result.workEnd) + ")"
                : "null (Doctor ID not found)");
        return sb.toString();
    }

    // 2. Visualize AVL find(root, start)
    private void onFindAppointment() {
        MedicalAppointmentSystem.Doctor d = selectedDoctor();
        if (d == null) return;
        clearHighlights();

        int start = parseTimeMinutes(searchTimeField.getText().trim());
        if (start == -1) {
            statusLabel.setText("Enter valid HH:MM time to search.");
            return;
        }

        List<MedicalAppointmentSystem.AVLSchedule.Node> visited = new ArrayList<>();
        StringBuilder log = new StringBuilder();
        log.append("[HashMap] doctors.get(\"").append(d.id).append("\") -> ").append(d.name).append("\n");
        log.append("[AVL find] Searching for start = ").append(MedicalAppointmentSystem.fmt12(start)).append(":\n");

        MedicalAppointmentSystem.AVLSchedule.Node cur = d.schedule.root;
        MedicalAppointmentSystem.AVLSchedule.Node match = null;
        while (cur != null) {
            visited.add(cur);
            if (start < cur.appt.start) {
                log.append("  Visit ").append(MedicalAppointmentSystem.fmt(cur.appt.start))
                   .append(" (").append(cur.appt.patient).append(") -> target < node, go LEFT\n");
                cur = cur.left;
            } else if (start > cur.appt.start) {
                log.append("  Visit ").append(MedicalAppointmentSystem.fmt(cur.appt.start))
                   .append(" (").append(cur.appt.patient).append(") -> target > node, go RIGHT\n");
                cur = cur.right;
            } else {
                log.append("  Visit ").append(MedicalAppointmentSystem.fmt(cur.appt.start))
                   .append(" -> FOUND: ").append(cur.appt).append("\n");
                match = cur;
                break;
            }
        }
        if (match == null) {
            log.append("  Reached null -> No appointment starts at ").append(MedicalAppointmentSystem.fmt12(start));
            statusLabel.setText("AVL find: No appointment at " + searchTimeField.getText().trim()
                    + " (checked " + visited.size() + " nodes).");
        } else {
            avlPanel.setTargetNode(match);
            timelinePanel.setHighlightedAppt(match.appt, new Color(46, 125, 50));
            statusLabel.setText("AVL find: Found " + match.appt + " in " + visited.size() + " step(s).");
        }
        avlPanel.setVisitedPath(visited);
        traceArea.setText(log.toString());
        refreshViews();
    }

    // 3. Visualize AVL hasOverlap(...) during bookWithPriority()
    private void onBook() {
        MedicalAppointmentSystem.Doctor d = selectedDoctor();
        if (d == null) return;
        clearHighlights();

        try {
            String patient = patientField.getText().trim();
            String time = timeField.getText().trim();
            int duration = Integer.parseInt(durationField.getText().trim());
            int priority = priorityBox.getSelectedIndex() + 1;
            int start = parseTimeMinutes(time);

            if (patient.isEmpty() || duration <= 0 || start == -1) {
                statusLabel.setText("Enter valid patient, HH:MM time, and positive duration.");
                return;
            }
            int end = start + duration;
            if (start < d.workStart || end > d.workEnd) {
                traceArea.setText("[Working Hours Check] " + MedicalAppointmentSystem.fmt12(start)
                        + " - " + MedicalAppointmentSystem.fmt12(end) + " is outside working hours.");
                statusLabel.setText("Booking rejected: outside working hours.");
                return;
            }

            // Trace hasOverlap step-by-step before executing booking
            List<MedicalAppointmentSystem.AVLSchedule.Node> visited = new ArrayList<>();
            StringBuilder log = new StringBuilder();
            log.append("[HashMap] doctors.get(\"").append(d.id).append("\") -> ").append(d.name).append("\n");
            log.append("[AVL hasOverlap] Checking [")
               .append(MedicalAppointmentSystem.fmt(start)).append(", ")
               .append(MedicalAppointmentSystem.fmt(end)).append("):\n");

            MedicalAppointmentSystem.AVLSchedule.Node cur = d.schedule.root;
            MedicalAppointmentSystem.AVLSchedule.Node conflictNode = null;
            while (cur != null) {
                visited.add(cur);
                if (end <= cur.appt.start) {
                    log.append("  Compare ").append(MedicalAppointmentSystem.fmt(cur.appt.start))
                       .append("-").append(MedicalAppointmentSystem.fmt(cur.appt.end))
                       .append(" -> end <= node.start, go LEFT\n");
                    cur = cur.left;
                } else if (start >= cur.appt.end) {
                    log.append("  Compare ").append(MedicalAppointmentSystem.fmt(cur.appt.start))
                       .append("-").append(MedicalAppointmentSystem.fmt(cur.appt.end))
                       .append(" -> start >= node.end, go RIGHT\n");
                    cur = cur.right;
                } else {
                    log.append("  Compare ").append(MedicalAppointmentSystem.fmt(cur.appt.start))
                       .append("-").append(MedicalAppointmentSystem.fmt(cur.appt.end))
                       .append(" (").append(cur.appt.patient).append(") -> OVERLAP DETECTED!\n");
                    conflictNode = cur;
                    break;
                }
            }
            if (conflictNode == null) {
                log.append("  Reached null -> No overlap! Inserting into AVL tree.");
            }

            boolean ok = bookWithPriority(d.id, patient, time, duration, priority);

            // Highlight either newly booked appointment or conflicting node
            avlPanel.setVisitedPath(visited);
            if (conflictNode != null) {
                MedicalAppointmentSystem.Appointment nowAtSlot = d.schedule.find(d.schedule.root, start);
                if (nowAtSlot != null && nowAtSlot.patient.equals(patient)) {
                    log.append("  [Priority Preemption] ").append(patient)
                       .append(" replaced lower-priority slot and displaced patient was rescheduled.");
                    timelinePanel.setHighlightedAppt(nowAtSlot, new Color(46, 125, 50));
                } else {
                    avlPanel.setConflictNode(conflictNode);
                    timelinePanel.setHighlightedAppt(conflictNode.appt, new Color(156, 39, 176));
                }
            } else {
                MedicalAppointmentSystem.Appointment inserted = d.schedule.find(d.schedule.root, start);
                if (inserted != null) {
                    timelinePanel.setHighlightedAppt(inserted, new Color(46, 125, 50));
                }
            }

            traceArea.setText(log.toString());
            statusLabel.setText(ok
                    ? "Processed booking for " + patient + " at " + time
                    + " (" + MedicalAppointmentSystem.priorityText(priority) + ")."
                    : "Booking rejected.");
        } catch (NumberFormatException ex) {
            statusLabel.setText("Invalid duration number.");
        }
        refreshViews();
    }

    // Trace AVL find() + deletion/promotion during cancel
    private void onCancel() {
        MedicalAppointmentSystem.Doctor d = selectedDoctor();
        if (d == null) return;
        clearHighlights();

        String time = cancelTimeField.getText().trim();
        int start = parseTimeMinutes(time);
        if (start == -1) {
            statusLabel.setText("Enter valid HH:MM time to cancel.");
            return;
        }

        List<MedicalAppointmentSystem.AVLSchedule.Node> visited = new ArrayList<>();
        StringBuilder log = new StringBuilder();
        log.append("[HashMap] doctors.get(\"").append(d.id).append("\") -> ").append(d.name).append("\n");
        log.append("[AVL find before Cancel] Looking up ").append(time).append(":\n");

        MedicalAppointmentSystem.AVLSchedule.Node cur = d.schedule.root;
        boolean found = false;
        while (cur != null) {
            visited.add(cur);
            if (start < cur.appt.start) {
                log.append("  Visit ").append(MedicalAppointmentSystem.fmt(cur.appt.start)).append(" -> go LEFT\n");
                cur = cur.left;
            } else if (start > cur.appt.start) {
                log.append("  Visit ").append(MedicalAppointmentSystem.fmt(cur.appt.start)).append(" -> go RIGHT\n");
                cur = cur.right;
            } else {
                log.append("  Visit ").append(MedicalAppointmentSystem.fmt(cur.appt.start))
                   .append(" -> FOUND ").append(cur.appt).append(" -> Deleting & checking waitlists.\n");
                found = true;
                break;
            }
        }

        if (found) {
            MedicalAppointmentSystem.cancel(d.id, time);
            MedicalAppointmentSystem.Appointment promoted = d.schedule.find(d.schedule.root, start);
            if (promoted != null) {
                log.append("  [Waitlist Promoted] ").append(promoted);
                timelinePanel.setHighlightedAppt(promoted, new Color(46, 125, 50));
            }
            statusLabel.setText("Cancelled " + time + " for " + d.name + " (waitlist checked).");
        } else {
            log.append("  Reached null -> Nothing to cancel.");
            avlPanel.setVisitedPath(visited);
            statusLabel.setText("No appointment starting at " + time + " for " + d.name + ".");
        }
        traceArea.setText(log.toString());
        refreshViews();
    }

    private static int parseTimeMinutes(String time) {
        try {
            String[] parts = time.split(":");
            if (parts.length != 2) return -1;
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return MedicalAppointmentSystem.toMin(time);
        } catch (Exception e) {
            return -1;
        }
    }

    private static String ensurePatientId(String patientName) {
        for (MedicalAppointmentSystem.Patient p : MedicalAppointmentSystem.patients.values()) {
            if (p.name.equalsIgnoreCase(patientName)) {
                return p.id;
            }
        }
        String newId = "P" + (MedicalAppointmentSystem.patients.size() + 1);
        MedicalAppointmentSystem.registerPatient(newId, patientName);
        return newId;
    }

    private static boolean bookWithPriority(String docId, String patient,
                                            String time, int duration, int priority) {
        MedicalAppointmentSystem.Doctor d = MedicalAppointmentSystem.doctors.get(docId);
        if (d == null || patient == null || patient.isEmpty() || duration <= 0 || priority < 1 || priority > 3) {
            return false;
        }
        int start = parseTimeMinutes(time.trim());
        if (start == -1) return false;

        int end = start + duration;
        if (start < d.workStart || end > d.workEnd) {
            return false;
        }

        String patientId = ensurePatientId(patient.trim());

        if (!d.schedule.hasOverlap(d.schedule.root, start, end)) {
            return MedicalAppointmentSystem.book(docId, patientId, time.trim(), duration, priority);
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
                        new MedicalAppointmentSystem.Appointment(patientId, patient.trim(), start, duration, priority);
                d.schedule.root = d.schedule.insert(d.schedule.root, urgentAppt);
                for (MedicalAppointmentSystem.Appointment displaced : overlapping) {
                    int dur = displaced.end - displaced.start;
                    int nextSlot = d.earliestFreeSlot(dur);
                    if (nextSlot != -1) {
                        d.schedule.root = d.schedule.insert(d.schedule.root,
                                new MedicalAppointmentSystem.Appointment(
                                        displaced.patientId, displaced.patient, nextSlot, dur, displaced.priority));
                    } else if (displaced.priority <= 2) {
                        d.urgentPQ.offer(new MedicalAppointmentSystem.Request(
                                displaced.patientId, displaced.patient, dur, displaced.priority,
                                MedicalAppointmentSystem.arrivalCounter++));
                    } else {
                        d.normalQueue.offer(new MedicalAppointmentSystem.Request(
                                displaced.patientId, displaced.patient, dur, displaced.priority,
                                MedicalAppointmentSystem.arrivalCounter++));
                    }
                }
                return true;
            }
        }

        return MedicalAppointmentSystem.book(docId, patientId, time.trim(), duration, priority);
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
        private MedicalAppointmentSystem.Appointment highlightedAppt;
        private Color highlightColor;

        void setDoctor(MedicalAppointmentSystem.Doctor doctor) {
            this.doctor = doctor;
        }

        void setHighlightedAppt(MedicalAppointmentSystem.Appointment appt, Color color) {
            this.highlightedAppt = appt;
            this.highlightColor = color;
        }

        void clearHighlights() {
            this.highlightedAppt = null;
            this.highlightColor = null;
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

            g2.setColor(new Color(235, 247, 235));
            g2.fillRect(padLeft, top, barWidth, height);
            g2.setColor(new Color(170, 205, 170));
            g2.drawRect(padLeft, top, barWidth, height);

            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            for (int m = doctor.workStart; m <= doctor.workEnd; m += 30) {
                int y = top + (int) ((m - doctor.workStart) * 1.0 / totalMins * height);
                g2.setColor(new Color(210, 225, 210));
                g2.drawLine(padLeft, y, padLeft + barWidth, y);
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(MedicalAppointmentSystem.fmt12(m), 8, y + 4);
            }

            List<MedicalAppointmentSystem.Appointment> appts = new ArrayList<>();
            doctor.schedule.inOrder(doctor.schedule.root, appts);
            for (MedicalAppointmentSystem.Appointment a : appts) {
                int y1 = top + (int) ((a.start - doctor.workStart) * 1.0 / totalMins * height);
                int y2 = top + (int) ((a.end - doctor.workStart) * 1.0 / totalMins * height);
                int h = Math.max(18, y2 - y1);

                g2.setColor(colorForPriority(a.priority));
                g2.fillRoundRect(padLeft + 4, y1 + 1, barWidth - 8, h - 2, 8, 8);

                if (a == highlightedAppt && highlightColor != null) {
                    g2.setColor(highlightColor);
                    g2.setStroke(new BasicStroke(3.5f));
                    g2.drawRoundRect(padLeft + 3, y1, barWidth - 6, h, 8, 8);
                    g2.setStroke(new BasicStroke(1.0f));
                }

                g2.setColor(Color.WHITE);
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                String label = MedicalAppointmentSystem.fmt12(a.start) + " - "
                        + MedicalAppointmentSystem.fmt12(a.end) + " | "
                        + a.patient + " (" + MedicalAppointmentSystem.priorityText(a.priority) + ")";
                g2.drawString(label, padLeft + 12, y1 + h / 2 + 4);
            }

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
        private final Set<MedicalAppointmentSystem.AVLSchedule.Node> visitedNodes = new HashSet<>();
        private MedicalAppointmentSystem.AVLSchedule.Node targetNode;
        private MedicalAppointmentSystem.AVLSchedule.Node conflictNode;

        void setDoctor(MedicalAppointmentSystem.Doctor doctor) {
            this.doctor = doctor;
        }

        void setVisitedPath(List<MedicalAppointmentSystem.AVLSchedule.Node> path) {
            visitedNodes.clear();
            if (path != null) visitedNodes.addAll(path);
        }

        void setTargetNode(MedicalAppointmentSystem.AVLSchedule.Node node) {
            this.targetNode = node;
        }

        void setConflictNode(MedicalAppointmentSystem.AVLSchedule.Node node) {
            this.conflictNode = node;
        }

        void clearHighlights() {
            visitedNodes.clear();
            targetNode = null;
            conflictNode = null;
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
            if (node.left != null) {
                boolean onPath = visitedNodes.contains(node) && visitedNodes.contains(node.left);
                g2.setColor(onPath ? new Color(255, 193, 7) : Color.DARK_GRAY);
                g2.setStroke(new BasicStroke(onPath ? 3.5f : 1.5f));
                g2.drawLine(x, y, x - xOffset, y + yStep);
                drawNode(g2, node.left, x - xOffset, y + yStep, Math.max(35, xOffset / 2));
            }
            if (node.right != null) {
                boolean onPath = visitedNodes.contains(node) && visitedNodes.contains(node.right);
                g2.setColor(onPath ? new Color(255, 193, 7) : Color.DARK_GRAY);
                g2.setStroke(new BasicStroke(onPath ? 3.5f : 1.5f));
                g2.drawLine(x, y, x + xOffset, y + yStep);
                drawNode(g2, node.right, x + xOffset, y + yStep, Math.max(35, xOffset / 2));
            }

            int r = 30;
            // Outer highlight halo for visited / found / conflict node
            if (node == conflictNode) {
                g2.setColor(new Color(156, 39, 176)); // Purple = Overlap conflict
                g2.setStroke(new BasicStroke(5.0f));
                g2.drawOval(x - r - 4, y - r - 4, 2 * (r + 4), 2 * (r + 4));
            } else if (node == targetNode) {
                g2.setColor(new Color(46, 125, 50)); // Green = Found
                g2.setStroke(new BasicStroke(5.0f));
                g2.drawOval(x - r - 4, y - r - 4, 2 * (r + 4), 2 * (r + 4));
            } else if (visitedNodes.contains(node)) {
                g2.setColor(new Color(255, 193, 7)); // Gold = Visited along search path
                g2.setStroke(new BasicStroke(4.0f));
                g2.drawOval(x - r - 3, y - r - 3, 2 * (r + 3), 2 * (r + 3));
            }

            g2.setStroke(new BasicStroke(1.5f));
            g2.setColor(colorForPriority(node.appt.priority));
            g2.fillOval(x - r, y - r, 2 * r, 2 * r);
            g2.setColor(Color.BLACK);
            g2.drawOval(x - r, y - r, 2 * r, 2 * r);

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
