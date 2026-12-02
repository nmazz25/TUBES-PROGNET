import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ItemReport {
    public int id;
    public String type;       // "HILANG" atau "TEMUAN"
    public String pelapor;    // Nama / NIM Mahasiswa atau Petugas
    public String namaBarang;
    public String kategori;
    public String lokasi;
    public String ciriCiri;
    public String status;     // "AKTIF", "COCOK", "SELESAI"
    public String waktu;

    public ItemReport(int id, String type, String pelapor, String namaBarang, String kategori, String lokasi, String ciriCiri) {
        this.id = id;
        this.type = type;
        this.pelapor = pelapor;
        this.namaBarang = namaBarang;
        this.kategori = kategori;
        this.lokasi = lokasi;
        this.ciriCiri = ciriCiri;
        this.status = "AKTIF";
        this.waktu = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"));
    }

    // Mengubah objek ke format String terstruktur untuk dikirim lewat Socket
    public String serialize() {
        return String.join("|",
                String.valueOf(id), type, pelapor, namaBarang, kategori, lokasi, ciriCiri, status, waktu);
    }

    // Algoritma sederhana menghitung kecocokan antara laporan HILANG dan TEMUAN
    public int calculateMatchScore(ItemReport other) {
        if (this.type.equals(other.type)) return 0; // Hanya cocokkan HILANG dengan TEMUAN
        if ("SELESAI".equals(this.status) || "SELESAI".equals(other.status)) return 0;

        int score = 0;
        if (this.kategori.equalsIgnoreCase(other.kategori)) score += 40;
        if (this.lokasi.equalsIgnoreCase(other.lokasi)) score += 30;
        if (this.namaBarang.toLowerCase().contains(other.namaBarang.toLowerCase()) ||
            other.namaBarang.toLowerCase().contains(this.namaBarang.toLowerCase())) {
            score += 30;
        }
        return score;
    }
}