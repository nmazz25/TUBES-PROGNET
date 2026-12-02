import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.*;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;

public class LostFoundClient extends JFrame {
    // Palet warna modern (Light Clean UI)
    private static final Color BG_APP = new Color(244, 246, 250);
    private static final Color BG_CARD = Color.WHITE;
    private static final Color PRIMARY = new Color(37, 99, 235); // Biru modern
    private static final Color PRIMARY_HOVER = new Color(29, 78, 216);
    private static final Color SUCCESS = new Color(22, 163, 74);
    private static final Color TEXT_DARK = new Color(15, 23, 42);
    private static final Color TEXT_MUTED = new Color(100, 116, 139);
    private static final Color BORDER_SOFT = new Color(226, 232, 240);

    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;

    // Mencegah permintaan GET_ALL bertumpuk dalam waktu singkat
    private final AtomicBoolean isFetching = new AtomicBoolean(false);
    private volatile boolean isRefreshingFromServer = false;

    // Komponen UI
    private JLabel lblStatusKoneksi;
    private JComboBox<String> cbRole, cbType, cbKategori, cbFilterStatus;
    private JTextField txtPelapor, txtBarang, txtLokasi, txtCiri, txtSearch;
    private JTable table;
    private DefaultTableModel tableModel;
    private TableRowSorter<DefaultTableModel> rowSorter;
    private JButton btnVerifikasi, btnKirim, btnRefresh;
    private JTextArea txtNotifLog;

    public LostFoundClient() {
        setTitle("Campus Lost & Found • Client");
        setSize(1120, 700);
        setMinimumSize(new Dimension(960, 620));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        applyBaseFonts();
        getContentPane().setBackground(BG_APP);
        setLayout(new BorderLayout(14, 14));
        ((JComponent) getContentPane()).setBorder(new EmptyBorder(14, 14, 14, 14));

        initUI();
        connectToServer();
    }

    private void applyBaseFonts() {
        Font baseFont = new Font("Segoe UI", Font.PLAIN, 13);
        UIManager.put("Label.font", baseFont);
        UIManager.put("TextField.font", baseFont);
        UIManager.put("ComboBox.font", baseFont);
        UIManager.put("Button.font", new Font("Segoe UI", Font.BOLD, 12));
        UIManager.put("Table.font", baseFont);
        UIManager.put("TableHeader.font", new Font("Segoe UI", Font.BOLD, 12));
    }

    private void initUI() {
        add(createHeaderCard(), BorderLayout.NORTH);
        add(createMainContent(), BorderLayout.CENTER);
        add(createBottomCard(), BorderLayout.SOUTH);

        wireEvents();
    }

    private JPanel createHeaderCard() {
        JPanel card = createCardPanel(new BorderLayout(12, 8));

        // Kiri: Judul & status koneksi
        JPanel titleBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleBox.setOpaque(false);

        JLabel lblTitle = new JLabel("Lost & Found Kampus");
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        lblTitle.setForeground(TEXT_DARK);

        lblStatusKoneksi = new JLabel("● Menghubungkan...");
        lblStatusKoneksi.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblStatusKoneksi.setForeground(TEXT_MUTED);

        titleBox.add(lblTitle);
        titleBox.add(lblStatusKoneksi);

        // Kanan: Identitas pengguna
        JPanel identityBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        identityBox.setOpaque(false);

        cbRole = new JComboBox<>(new String[] { "Mahasiswa", "Petugas Kampus" });
        styleComboBox(cbRole);

        txtPelapor = new JTextField(16);
        styleTextField(txtPelapor, "Nama / NIM");

        identityBox.add(createMutedLabel("Peran:"));
        identityBox.add(cbRole);
        identityBox.add(createMutedLabel("Identitas:"));
        identityBox.add(txtPelapor);

        card.add(titleBox, BorderLayout.WEST);
        card.add(identityBox, BorderLayout.EAST);
        return card;
    }

    private JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout(14, 0));
        mainPanel.setOpaque(false);

        mainPanel.add(createFormCard(), BorderLayout.WEST);
        mainPanel.add(createTableCard(), BorderLayout.CENTER);
        return mainPanel;
    }

    private JPanel createFormCard() {
        JPanel card = createCardPanel(new BorderLayout(0, 12));
        card.setPreferredSize(new Dimension(320, 0));

        JLabel lblFormTitle = new JLabel("Buat Laporan Baru");
        lblFormTitle.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblFormTitle.setForeground(TEXT_DARK);
        card.add(lblFormTitle, BorderLayout.NORTH);

        JPanel fieldsPanel = new JPanel();
        fieldsPanel.setLayout(new BoxLayout(fieldsPanel, BoxLayout.Y_AXIS));
        fieldsPanel.setOpaque(false);

        cbType = new JComboBox<>(new String[] { "HILANG", "TEMUAN" });
        styleComboBox(cbType);

        txtBarang = new JTextField();
        styleTextField(txtBarang, "Contoh: Dompet kulit, Flashdisk 32GB");

        cbKategori = new JComboBox<>(new String[] {
                "Elektronik", "Dompet/Kartu", "Kunci", "Pakaian/Aksesoris", "Lainnya"
        });
        styleComboBox(cbKategori);

        txtLokasi = new JTextField();
        styleTextField(txtLokasi, "Contoh: Perpustakaan Lt. 2, Gedung C");

        txtCiri = new JTextField();
        styleTextField(txtCiri, "Warna, merek, stiker, atau detail khas");

        fieldsPanel.add(createFieldGroup("Jenis Laporan", cbType));
        fieldsPanel.add(Box.createVerticalStrut(10));
        fieldsPanel.add(createFieldGroup("Nama Barang", txtBarang));
        fieldsPanel.add(Box.createVerticalStrut(10));
        fieldsPanel.add(createFieldGroup("Kategori", cbKategori));
        fieldsPanel.add(Box.createVerticalStrut(10));
        fieldsPanel.add(createFieldGroup("Lokasi Terakhir / Ditemukan", txtLokasi));
        fieldsPanel.add(Box.createVerticalStrut(10));
        fieldsPanel.add(createFieldGroup("Ciri-ciri Spesifik", txtCiri));

        card.add(fieldsPanel, BorderLayout.CENTER);

        btnKirim = new JButton("Kirim Laporan");
        stylePrimaryButton(btnKirim, PRIMARY, PRIMARY_HOVER);
        btnKirim.setPreferredSize(new Dimension(0, 38));
        card.add(btnKirim, BorderLayout.SOUTH);

        return card;
    }

    private JPanel createTableCard() {
        JPanel card = createCardPanel(new BorderLayout(0, 10));

        // Toolbar atas tabel: Judul + Filter & Pencarian
        JPanel toolbar = new JPanel(new BorderLayout(10, 0));
        toolbar.setOpaque(false);

        JLabel lblTableTitle = new JLabel("Daftar Laporan Barang");
        lblTableTitle.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblTableTitle.setForeground(TEXT_DARK);

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filterPanel.setOpaque(false);

        txtSearch = new JTextField(14);
        styleTextField(txtSearch, "Cari barang / lokasi...");

        cbFilterStatus = new JComboBox<>(new String[] { "SEMUA", "AKTIF", "COCOK", "SELESAI" });
        styleComboBox(cbFilterStatus);

        btnRefresh = new JButton("Refresh");
        styleSecondaryButton(btnRefresh);

        filterPanel.add(txtSearch);
        filterPanel.add(createMutedLabel("Status:"));
        filterPanel.add(cbFilterStatus);
        filterPanel.add(btnRefresh);

        toolbar.add(lblTableTitle, BorderLayout.WEST);
        toolbar.add(filterPanel, BorderLayout.EAST);
        card.add(toolbar, BorderLayout.NORTH);

        // Tabel data
        String[] columns = {
                "ID", "Jenis", "Pelapor", "Barang", "Kategori", "Lokasi", "Ciri-ciri", "Status", "Waktu"
        };
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        rowSorter = new TableRowSorter<>(tableModel);
        table = new JTable(tableModel);
        table.setRowSorter(rowSorter);
        table.setRowHeight(30);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));

        // Lebar kolom proporsional
        int[] widths = { 45, 80, 120, 130, 115, 125, 160, 90, 115 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        // Renderer modern untuk baris & badge status
        StatusBadgeRenderer statusRenderer = new StatusBadgeRenderer();
        for (int i = 0; i < table.getColumnCount(); i++) {
            if (i == 7) {
                table.getColumnModel().getColumn(i).setCellRenderer(statusRenderer);
            } else {
                table.getColumnModel().getColumn(i).setCellRenderer(new ModernRowRenderer());
            }
        }

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createLineBorder(BORDER_SOFT));
        scrollPane.getViewport().setBackground(Color.WHITE);
        card.add(scrollPane, BorderLayout.CENTER);

        // Bar aksi bawah tabel
        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionBar.setOpaque(false);

        btnVerifikasi = new JButton("Verifikasi & Selesaikan Klaim");
        stylePrimaryButton(btnVerifikasi, SUCCESS, new Color(21, 128, 61));
        btnVerifikasi.setEnabled(false);
        btnVerifikasi.setToolTipText("Aktif saat peran diubah menjadi Petugas Kampus");

        actionBar.add(btnVerifikasi);
        card.add(actionBar, BorderLayout.SOUTH);

        return card;
    }

    private JPanel createBottomCard() {
        JPanel card = createCardPanel(new BorderLayout(0, 6));
        card.setPreferredSize(new Dimension(0, 115));

        JLabel lblNotif = new JLabel("Log Notifikasi Real-Time");
        lblNotif.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblNotif.setForeground(TEXT_MUTED);

        txtNotifLog = new JTextArea();
        txtNotifLog.setEditable(false);
        txtNotifLog.setLineWrap(true);
        txtNotifLog.setWrapStyleWord(true);
        txtNotifLog.setFont(new Font("Consolas", Font.PLAIN, 12));
        txtNotifLog.setBackground(new Color(248, 250, 252));
        txtNotifLog.setForeground(TEXT_DARK);
        txtNotifLog.setBorder(new EmptyBorder(6, 8, 6, 8));

        JScrollPane scrollNotif = new JScrollPane(txtNotifLog);
        scrollNotif.setBorder(BorderFactory.createLineBorder(BORDER_SOFT));

        card.add(lblNotif, BorderLayout.NORTH);
        card.add(scrollNotif, BorderLayout.CENTER);
        return card;
    }

    private JPanel createCardPanel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(BG_CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SOFT, 1, true),
                new EmptyBorder(14, 14, 14, 14)));
        return panel;
    }

    private JPanel createFieldGroup(String labelText, JComponent input) {
        JPanel group = new JPanel(new BorderLayout(0, 4));
        group.setOpaque(false);

        JLabel lbl = new JLabel(labelText);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lbl.setForeground(TEXT_DARK);

        group.add(lbl, BorderLayout.NORTH);
        group.add(input, BorderLayout.CENTER);
        return group;
    }

    private JLabel createMutedLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setForeground(TEXT_MUTED);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        return lbl;
    }

    private void styleTextField(JTextField field, String hint) {
        field.setToolTipText(hint);
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, 32));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SOFT),
                new EmptyBorder(4, 8, 4, 8)));
    }

    private void styleComboBox(JComboBox<String> combo) {
        combo.setBackground(Color.WHITE);
        combo.setPreferredSize(new Dimension(combo.getPreferredSize().width, 32));
    }

    private void stylePrimaryButton(JButton btn, Color bg, Color hoverBg) {
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                if (btn.isEnabled())
                    btn.setBackground(hoverBg);
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                if (btn.isEnabled())
                    btn.setBackground(bg);
            }
        });
    }

    private void styleSecondaryButton(JButton btn) {
        btn.setBackground(new Color(241, 245, 249));
        btn.setForeground(TEXT_DARK);
        btn.setFocusPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setPreferredSize(new Dimension(85, 32));
        btn.setBorder(BorderFactory.createLineBorder(BORDER_SOFT));
    }

    private void wireEvents() {
        cbRole.addActionListener(e -> {
            boolean isPetugas = "Petugas Kampus".equals(cbRole.getSelectedItem());
            btnVerifikasi.setEnabled(isPetugas);
        });

        btnKirim.addActionListener(e -> kirimLaporan());
        btnRefresh.addActionListener(e -> requestAllData());
        btnVerifikasi.addActionListener(e -> verifikasiBarang());

        // Filter real-time berdasarkan pencarian & status
        javax.swing.event.DocumentListener filterListener = new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                applyTableFilter();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                applyTableFilter();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                applyTableFilter();
            }
        };
        txtSearch.getDocument().addDocumentListener(filterListener);
        cbFilterStatus.addActionListener(e -> applyTableFilter());
    }

    private void applyTableFilter() {
        String query = txtSearch.getText().trim().toLowerCase();
        String statusFilter = cbFilterStatus.getSelectedItem().toString();

        rowSorter.setRowFilter(new RowFilter<DefaultTableModel, Integer>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                String statusVal = entry.getStringValue(7);
                if (!"SEMUA".equals(statusFilter) && !statusFilter.equalsIgnoreCase(statusVal)) {
                    return false;
                }
                if (query.isEmpty())
                    return true;

                for (int i = 0; i < entry.getValueCount(); i++) {
                    if (entry.getStringValue(i).toLowerCase().contains(query)) {
                        return true;
                    }
                }
                return false;
            }
        });
    }

    private void connectToServer() {
        try {
            socket = new Socket("localhost", 5000);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            lblStatusKoneksi.setText("● Terhubung ke Server");
            lblStatusKoneksi.setForeground(SUCCESS);
            appendNotif("Terhubung ke server (localhost:5000).");

            Thread listenerThread = new Thread(this::listenFromServer, "Server-Listener");
            listenerThread.setDaemon(true);
            listenerThread.start();

            requestAllData();
        } catch (IOException e) {
            lblStatusKoneksi.setText("● Terputus");
            lblStatusKoneksi.setForeground(new Color(220, 38, 38));
            JOptionPane.showMessageDialog(
                    this,
                    "Gagal terhubung ke Server! Pastikan LostFoundServer sudah dijalankan.",
                    "Koneksi Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void listenFromServer() {
        try {
            String response;
            while ((response = in.readLine()) != null) {
                if (response.startsWith("DATA|")) {
                    String[] rowData = response.substring(5).split("\\|", -1);
                    SwingUtilities.invokeLater(() -> upsertTableRow(rowData));
                } else if ("END_DATA".equals(response)) {
                    isFetching.set(false);
                    isRefreshingFromServer = false;
                } else if ("REFRESH_TABLE".equals(response)) {
                    // Cegah loop refresh jika sedang memuat data
                    if (!isRefreshingFromServer && isFetching.compareAndSet(false, true)) {
                        isRefreshingFromServer = true;
                        SwingUtilities.invokeLater(() -> {
                            tableModel.setRowCount(0);
                            if (out != null)
                                out.println("GET_ALL");
                        });
                    }
                } else if (response.startsWith("NOTIF|")) {
                    String pesanNotif = response.substring(6);
                    SwingUtilities.invokeLater(() -> {
                        appendNotif(pesanNotif);
                        JOptionPane.showMessageDialog(
                                this,
                                pesanNotif,
                                "Notifikasi Sistem",
                                JOptionPane.INFORMATION_MESSAGE);
                    });
                } else if (response.startsWith("STATS|")) {
                    String statsText = response.substring(6);
                    SwingUtilities.invokeLater(() -> appendNotif("Ringkasan Server — " + statsText));
                }
            }
        } catch (IOException e) {
            SwingUtilities.invokeLater(() -> {
                lblStatusKoneksi.setText("● Koneksi Terputus");
                lblStatusKoneksi.setForeground(new Color(220, 38, 38));
                appendNotif("Koneksi ke server terputus.");
            });
        }
    }

    private void upsertTableRow(String[] rowData) {
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            if (tableModel.getValueAt(i, 0).equals(rowData[0])) {
                for (int col = 0; col < Math.min(rowData.length, tableModel.getColumnCount()); col++) {
                    tableModel.setValueAt(rowData[col], i, col);
                }
                return;
            }
        }
        tableModel.addRow(rowData);
    }

    private void requestAllData() {
        if (out == null)
            return;
        if (isFetching.compareAndSet(false, true)) {
            tableModel.setRowCount(0);
            out.println("GET_ALL");
        }
    }

    private void kirimLaporan() {
        String pelapor = txtPelapor.getText().trim();
        String barang = txtBarang.getText().trim();
        String lokasi = txtLokasi.getText().trim();
        String ciri = txtCiri.getText().trim();

        if (pelapor.isEmpty() || barang.isEmpty() || lokasi.isEmpty() || ciri.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Harap lengkapi identitas serta seluruh kolom laporan.");
            return;
        }

        String payload = String.join("|",
                "SUBMIT",
                cbType.getSelectedItem().toString(),
                pelapor,
                barang,
                cbKategori.getSelectedItem().toString(),
                lokasi,
                ciri);
        out.println(payload);

        txtBarang.setText("");
        txtLokasi.setText("");
        txtCiri.setText("");
        txtBarang.requestFocus();
    }

    private void verifikasiBarang() {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) {
            JOptionPane.showMessageDialog(this, "Pilih baris laporan di tabel terlebih dahulu.");
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        String id = tableModel.getValueAt(modelRow, 0).toString();
        out.println("VERIFY|" + id);
    }

    private void appendNotif(String msg) {
        txtNotifLog.append("• " + msg + "\n");
        txtNotifLog.setCaretPosition(txtNotifLog.getDocument().getLength());
    }

    // Renderer baris standar dengan warna zebra halus
    private static class ModernRowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setBorder(new EmptyBorder(0, 8, 0, 8));
            if (!isSelected) {
                c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                c.setForeground(TEXT_DARK);
            } else {
                c.setBackground(new Color(219, 234, 254));
                c.setForeground(TEXT_DARK);
            }
            return c;
        }
    }

    // Renderer khusus kolom Status agar lebih menonjol
    private static class StatusBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setOpaque(true);
            lbl.setHorizontalAlignment(SwingConstants.CENTER);
            lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
            lbl.setBorder(new EmptyBorder(0, 6, 0, 6));

            String status = value != null ? value.toString() : "";
            if ("COCOK".equalsIgnoreCase(status)) {
                lbl.setBackground(new Color(254, 243, 199));
                lbl.setForeground(new Color(146, 64, 14));
            } else if ("SELESAI".equalsIgnoreCase(status)) {
                lbl.setBackground(new Color(226, 232, 240));
                lbl.setForeground(new Color(71, 85, 105));
            } else {
                lbl.setBackground(new Color(220, 252, 231));
                lbl.setForeground(new Color(22, 101, 52));
            }
            return lbl;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LostFoundClient().setVisible(true));
    }
}