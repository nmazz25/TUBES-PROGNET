import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class LostFoundServer {
    private static final int PORT = 5000;
    private static final List<ItemReport> reports = new CopyOnWriteArrayList<>();
    private static final AtomicInteger idGenerator = new AtomicInteger(1);

    // Menyimpan stream output setiap client yang terhubung untuk fitur Push Notification
    private static final Set<PrintWriter> connectedClients = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) {
        ExecutorService threadPool = Executors.newFixedThreadPool(20);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("=== SERVER LOST & FOUND KAMPUS AKTIF DI PORT " + PORT + " ===");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("[KONEKSI BARU] Client terhubung dari: " + clientSocket.getInetAddress());
                threadPool.execute(new ClientHandler(clientSocket));
            }
        } catch (IOException e) {
            System.err.println("Error Server: " + e.getMessage());
        } finally {
            threadPool.shutdown();
        }
    }

    // Mengirim pesan broadcast / notifikasi ke semua client online menggunakan I/O Stream
    private static void broadcastMessage(String message) {
        for (PrintWriter writer : connectedClients) {
            writer.println(message);
            if (writer.checkError()) {
                connectedClients.remove(writer);
            }
        }
    }

    // Menggunakan Java Stream API untuk menghitung ringkasan status laporan
    private static String getStatusSummary() {
        long aktif = reports.stream().filter(r -> "AKTIF".equalsIgnoreCase(r.status)).count();
        long cocok = reports.stream().filter(r -> "COCOK".equalsIgnoreCase(r.status)).count();
        long selesai = reports.stream().filter(r -> "SELESAI".equalsIgnoreCase(r.status)).count();
        return String.format("Total: %d | AKTIF: %d | COCOK: %d | SELESAI: %d",
                reports.size(), aktif, cocok, selesai);
    }

    private static class ClientHandler implements Runnable {
        private final Socket socket;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            PrintWriter out = null;
            // Java I/O Stream untuk membaca dan menulis data melewati TCP Socket
            try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
                out = new PrintWriter(socket.getOutputStream(), true);
                connectedClients.add(out);

                String request;
                while ((request = in.readLine()) != null) {
                    System.out.println("[DITERIMA] " + request);
                    String[] parts = request.split("\\|", -1);
                    String command = parts[0];

                    switch (command) {
                        case "SUBMIT":
                            if (parts.length >= 7) {
                                handleNewReport(parts);
                            } else {
                                out.println("NOTIF|Format laporan tidak lengkap.");
                            }
                            break;

                        case "GET_ALL":
                            // Menggunakan Java Stream API untuk mengirim baris data laporan secara berurutan
                            reports.stream()
                                    .map(r -> "DATA|" + r.serialize())
                                    .forEach(out::println);
                            out.println("STATS|" + getStatusSummary());
                            out.println("END_DATA");
                            break;

                        case "VERIFY":
                            if (parts.length >= 2) {
                                try {
                                    int targetId = Integer.parseInt(parts[1].trim());
                                    handleVerify(targetId);
                                } catch (NumberFormatException e) {
                                    out.println("NOTIF|ID laporan tidak valid.");
                                }
                            }
                            break;

                        default:
                            out.println("NOTIF|Perintah tidak dikenali: " + command);
                            break;
                    }
                }
            } catch (IOException e) {
                System.out.println("[TERPUTUS] Client keluar: " + socket.getInetAddress());
            } finally {
                if (out != null) {
                    connectedClients.remove(out);
                }
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }

        private synchronized void handleNewReport(String[] parts) {
            int newId = idGenerator.getAndIncrement();
            ItemReport newReport = new ItemReport(
                    newId,
                    parts[1].trim(),
                    parts[2].trim(),
                    parts[3].trim(),
                    parts[4].trim(),
                    parts[5].trim(),
                    parts[6].trim()
            );
            reports.add(newReport);

            // Java Stream API untuk menyaring kandidat lawan jenis (HILANG vs TEMUAN) yang belum SELESAI
            String oppositeType = "HILANG".equalsIgnoreCase(newReport.type) ? "TEMUAN" : "HILANG";
            List<ItemReport> candidates = reports.stream()
                    .filter(r -> r.id != newReport.id)
                    .filter(r -> oppositeType.equalsIgnoreCase(r.type))
                    .filter(r -> !"SELESAI".equalsIgnoreCase(r.status))
                    .collect(Collectors.toList());

            for (ItemReport existing : candidates) {
                int score = newReport.calculateMatchScore(existing);
                if (score >= 70) {
                    newReport.status = "COCOK";
                    existing.status = "COCOK";
                    String notifMsg = String.format(
                            "NOTIF|KECOCOKAN DITEMUKAN (Skor %d%%)! Barang '%s' di %s (Laporan #%d & #%d). Segera hubungi Petugas!",
                            score, newReport.namaBarang, newReport.lokasi, existing.id, newReport.id
                    );
                    broadcastMessage(notifMsg);
                }
            }

            System.out.println("[STATS] " + getStatusSummary());
            broadcastMessage("REFRESH_TABLE");
        }

        private synchronized void handleVerify(int id) {
            Optional<ItemReport> targetOpt = reports.stream()
                    .filter(r -> r.id == id)
                    .findFirst();

            if (targetOpt.isPresent()) {
                ItemReport r = targetOpt.get();
                r.status = "SELESAI";
                broadcastMessage("NOTIF|Laporan #" + id + " (" + r.namaBarang + ") telah diverifikasi & diserahkan oleh Petugas.");
                System.out.println("[STATS] " + getStatusSummary());
                broadcastMessage("REFRESH_TABLE");
            }
        }
    }
}