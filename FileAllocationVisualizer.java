import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/**
 * FileAllocationVisualizer.java
 * Custom File Allocation System Simulator (Contiguous, Linked, Indexed)
 * Pure Java Swing project – perfect for OS demo.
 *
 * Steps to run:
 * 1. Save this file as FileAllocationVisualizer.java
 * 2. javac FileAllocationVisualizer.java
 * 3. java FileAllocationVisualizer
 */
public class FileAllocationVisualizer {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new VisualizerFrame(100).setVisible(true)); // Disk = 100 blocks
    }
}

/* -------------------------
   Backend: File and Allocation logic
   ------------------------- */

class FileEntry {
    String name;
    int size;
    List<Integer> blocks;
    String method;
    Integer indexBlock;

    FileEntry(String name, int size, String method) {
        this.name = name;
        this.size = size;
        this.method = method;
        this.blocks = new ArrayList<>();
        this.indexBlock = null;
    }

    String blocksAsString() {
        if (blocks.isEmpty()) return "-";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < blocks.size(); i++) {
            sb.append(blocks.get(i));
            if (i < blocks.size() - 1) sb.append(", ");
        }
        if ("Indexed".equals(method) && indexBlock != null) {
            return "Index: " + indexBlock + " -> [" + sb + "]";
        } else if ("Linked".equals(method)) {
            return sb + " (linked)";
        } else {
            return sb.toString();
        }
    }
}

class AllocationSystem {
    int diskSize;
    boolean[] used;
    String[] owner;
    int[] next;
    Map<String, FileEntry> files;

    AllocationSystem(int diskSize) {
        this.diskSize = diskSize;
        this.used = new boolean[diskSize];
        this.owner = new String[diskSize];
        this.next = new int[diskSize];
        Arrays.fill(next, -1);
        this.files = new LinkedHashMap<>();
    }

    /* CONTIGUOUS Allocation */
    boolean allocateContiguous(String name, int size) {
        for (int start = 0; start <= diskSize - size; start++) {
            boolean ok = true;
            for (int j = start; j < start + size; j++) {
                if (used[j]) { ok = false; break; }
            }
            if (ok) {
                FileEntry fe = new FileEntry(name, size, "Contiguous");
                for (int j = start; j < start + size; j++) {
                    used[j] = true;
                    owner[j] = name;
                    fe.blocks.add(j);
                }
                files.put(name, fe);
                return true;
            }
        }
        return false;
    }

    /* LINKED Allocation */
    boolean allocateLinked(String name, int size) {
        List<Integer> freeBlocks = new ArrayList<>();
        for (int i = 0; i < diskSize && freeBlocks.size() < size; i++) {
            if (!used[i]) freeBlocks.add(i);
        }
        if (freeBlocks.size() < size) return false;

        FileEntry fe = new FileEntry(name, size, "Linked");
        for (int i = 0; i < freeBlocks.size(); i++) {
            int blk = freeBlocks.get(i);
            used[blk] = true;
            owner[blk] = name;
            fe.blocks.add(blk);
            if (i < freeBlocks.size() - 1)
                next[blk] = freeBlocks.get(i + 1);
            else
                next[blk] = -1;
        }
        files.put(name, fe);
        return true;
    }

    /* INDEXED Allocation */
    boolean allocateIndexed(String name, int size) {
        int idxBlock = -1;
        for (int i = 0; i < diskSize; i++) {
            if (!used[i]) { idxBlock = i; break; }
        }
        if (idxBlock == -1) return false;

        List<Integer> dataBlocks = new ArrayList<>();
        for (int i = 0; i < diskSize && dataBlocks.size() < size; i++) {
            if (!used[i] && i != idxBlock) dataBlocks.add(i);
        }
        if (dataBlocks.size() < size) return false;

        FileEntry fe = new FileEntry(name, size, "Indexed");
        fe.indexBlock = idxBlock;
        used[idxBlock] = true;
        owner[idxBlock] = name;

        for (int b : dataBlocks) {
            used[b] = true;
            owner[b] = name;
            fe.blocks.add(b);
        }

        files.put(name, fe);
        return true;
    }

    boolean allocate(String name, int size, String method) {
        if (files.containsKey(name)) return false;
        switch (method) {
            case "Contiguous": return allocateContiguous(name, size);
            case "Linked": return allocateLinked(name, size);
            case "Indexed": return allocateIndexed(name, size);
            default: return false;
        }
    }

    boolean deallocate(String name) {
        FileEntry fe = files.get(name);
        if (fe == null) return false;

        for (int b : fe.blocks) {
            used[b] = false;
            owner[b] = null;
            next[b] = -1;
        }
        if ("Indexed".equals(fe.method) && fe.indexBlock != null) {
            used[fe.indexBlock] = false;
            owner[fe.indexBlock] = null;
        }
        files.remove(name);
        return true;
    }

    void reset() {
        Arrays.fill(used, false);
        Arrays.fill(owner, null);
        Arrays.fill(next, -1);
        files.clear();
    }

    int freeBlockCount() {
        int c = 0;
        for (boolean b : used) if (!b) c++;
        return c;
    }
}

/* -------------------------
   GUI Part
   ------------------------- */

class VisualizerFrame extends JFrame {
    AllocationSystem system;
    DiskPanel diskPanel;
    DefaultTableModel tableModel;
    JTable fileTable;
    JComboBox<String> methodCombo;
    JTextField nameField, sizeField;
    JLabel statusLabel;

    VisualizerFrame(int diskSize) {
        super("Custom File Allocation Visualizer");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 700);
        setLocationRelativeTo(null);

        this.system = new AllocationSystem(diskSize);

        // Top input panel
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.setBorder(BorderFactory.createTitledBorder("Create / Delete File"));
        top.add(new JLabel("File name:"));
        nameField = new JTextField(10);
        top.add(nameField);
        top.add(new JLabel("Size (blocks):"));
        sizeField = new JTextField(4);
        top.add(sizeField);
        top.add(new JLabel("Method:"));
        methodCombo = new JComboBox<>(new String[]{"Contiguous", "Linked", "Indexed"});
        top.add(methodCombo);

        JButton addBtn = new JButton("Add File");
        JButton delBtn = new JButton("Delete Selected");
        JButton resetBtn = new JButton("Reset Disk");
        top.add(addBtn);
        top.add(delBtn);
        top.add(resetBtn);

        statusLabel = new JLabel("Free blocks: " + system.freeBlockCount());
        top.add(statusLabel);

        getContentPane().add(top, BorderLayout.NORTH);

        // Disk panel center
        diskPanel = new DiskPanel(system);
        diskPanel.setBorder(BorderFactory.createTitledBorder("Disk Blocks"));
        getContentPane().add(diskPanel, BorderLayout.CENTER);

        // Bottom: file table
        tableModel = new DefaultTableModel(new Object[]{"Name", "Size", "Method", "Blocks"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        fileTable = new JTable(tableModel);
        JScrollPane tableScroll = new JScrollPane(fileTable);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Files"));
        tableScroll.setPreferredSize(new Dimension(900, 150));
        getContentPane().add(tableScroll, BorderLayout.SOUTH);

        // Button actions
        addBtn.addActionListener(e -> onAdd());
        delBtn.addActionListener(e -> onDelete());
        resetBtn.addActionListener(e -> onReset());

        // Double-click a row to highlight file blocks
        fileTable.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int r = fileTable.getSelectedRow();
                    if (r >= 0) {
                        String fname = (String) tableModel.getValueAt(r, 0);
                        diskPanel.highlightFile(fname);
                    }
                }
            }
        });
    }

    void onAdd() {
        String name = nameField.getText().trim();
        String sSize = sizeField.getText().trim();
        String method = (String) methodCombo.getSelectedItem();

        if (name.isEmpty() || sSize.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter file name and size.");
            return;
        }

        int size;
        try { size = Integer.parseInt(sSize); }
        catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Size must be an integer.");
            return;
        }

        if (system.files.containsKey(name)) {
            JOptionPane.showMessageDialog(this, "File already exists.");
            return;
        }

        boolean ok = system.allocate(name, size, method);
        if (!ok) {
            JOptionPane.showMessageDialog(this, "Allocation failed! Possibly fragmentation or no space.");
        } else {
            updateTable();
            diskPanel.repaint();
            statusLabel.setText("Free blocks: " + system.freeBlockCount());
        }
    }

    void onDelete() {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a file in the table to delete.");
            return;
        }
        String name = (String) tableModel.getValueAt(row, 0);
        system.deallocate(name);
        updateTable();
        diskPanel.repaint();
        statusLabel.setText("Free blocks: " + system.freeBlockCount());
    }

    void onReset() {
        int choice = JOptionPane.showConfirmDialog(this, "Reset disk and remove all files?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (choice == JOptionPane.YES_OPTION) {
            system.reset();
            updateTable();
            diskPanel.repaint();
            statusLabel.setText("Free blocks: " + system.freeBlockCount());
        }
    }

    void updateTable() {
        tableModel.setRowCount(0);
        for (FileEntry fe : system.files.values()) {
            tableModel.addRow(new Object[]{fe.name, fe.size, fe.method, fe.blocksAsString()});
        }
    }
}

/* DiskPanel draws the grid of blocks */
class DiskPanel extends JPanel {
    AllocationSystem system;
    int rows = 10;
    int cols;
    Map<String, Color> colorMap = new HashMap<>();
    String highlightedFile = null;

    DiskPanel(AllocationSystem system) {
        this.system = system;
        this.cols = (int) Math.ceil(system.diskSize / (double) rows);
        setPreferredSize(new Dimension(700, 420));
        setBackground(Color.WHITE);

        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) {
                int idx = pixelToBlock(e.getX(), e.getY());
                if (idx >= 0 && idx < system.diskSize) {
                    String owner = system.owner[idx];
                    setToolTipText("Block " + idx + ": " + (owner == null ? "FREE" : owner));
                } else setToolTipText(null);
            }
        });
    }

    void highlightFile(String fname) {
        this.highlightedFile = fname;
        repaint();
        // use Swing Timer explicitly (fix for ambiguity)
        new javax.swing.Timer(2000, evt -> {
            highlightedFile = null;
            repaint();
            ((javax.swing.Timer) evt.getSource()).stop();
        }).start();
    }

    int pixelToBlock(int x, int y) {
        int w = getWidth(), h = getHeight();
        int blockW = w / cols, blockH = h / rows;
        int c = Math.min(x / blockW, cols - 1);
        int r = Math.min(y / blockH, rows - 1);
        int idx = r * cols + c;
        return (idx >= system.diskSize) ? -1 : idx;
    }

    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
    int w = getWidth(), h = getHeight();

    // Leave space at the top for the "Disk Blocks" title
    int topMargin = 20;

    int blockW = Math.max(20, w / cols);
    int blockH = Math.max(20, (h - topMargin) / rows);

    for (int i = 0; i < system.diskSize; i++) {
        int r = i / cols, c = i % cols;
        int x = c * blockW;
        int y = topMargin + r * blockH;

        String owner = system.owner[i];
        Color col = (owner == null) ? Color.LIGHT_GRAY : colorOf(owner);

        if (highlightedFile != null) {
            if (highlightedFile.equals(owner)) col = col.brighter();
            else col = col.darker();
        }

        g.setColor(col);
        g.fillRect(x + 2, y + 2, blockW - 4, blockH - 4);
        g.setColor(Color.DARK_GRAY);
        g.drawRect(x + 2, y + 2, blockW - 4, blockH - 4);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(9, blockW / 6)));
        g.setColor(Color.BLACK);
        g.drawString(String.valueOf(i + 1), x + 6, y + 14 + topMargin);
    }
}

    Color colorOf(String owner) {
        if (!colorMap.containsKey(owner)) {
            int h = Math.abs(owner.hashCode());
            float hue = (h % 360) / 360f;
            colorMap.put(owner, Color.getHSBColor(hue, 0.5f, 0.85f));
        }
        return colorMap.get(owner);
    }
}