package com.joncetified.travelexplorer

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Destination(val id: String, val name: String, val region: String, val category: String,
    val description: String, val highlights: List<String>, val tip: String, val source: String, val art: Int,
    val status: String = "published", val revision: Long = 0)
data class Stop(val destinationId: String, val date: String, val note: String = "")
data class Trip(val id: String = "", val title: String = "", val startDate: String = "", val endDate: String = "", val note: String = "", val stops: List<Stop> = emptyList(), val revision: Long = 0)
data class Traveler(val uid: String, val email: String)

object TravelRules {
    fun dates(start: String, end: String) {
        val first = runCatching { LocalDate.parse(start) }.getOrNull()
        val last = runCatching { LocalDate.parse(end) }.getOrNull()
        require(first != null && last != null && first.toString() == start && last.toString() == end) { "Pilih tanggal perjalanan yang valid." }
        require(!last.isBefore(first)) { "Tanggal selesai harus sama atau setelah tanggal mulai." }
        require(ChronoUnit.DAYS.between(first, last) <= 60) { "Satu perjalanan maksimal 61 hari." }
    }
    fun trip(trip: Trip, knownIds: Set<String>? = Catalog.all.map { it.id }.toSet()) {
        require(trip.title.trim().length in 3..80) { "Nama perjalanan harus 3–80 karakter." }
        require(trip.note.length <= 500) { "Catatan maksimal 500 karakter." }
        dates(trip.startDate, trip.endDate)
        require(trip.stops.size <= 10) { "Maksimal 10 tempat per perjalanan." }
        trip.stops.forEach {
            require(it.destinationId.matches(Regex("[a-zA-Z0-9_-]{1,100}")) && (knownIds == null || it.destinationId in knownIds)) { "Destinasi tidak dikenal atau katalog belum dimuat." }
            val parsed = runCatching { LocalDate.parse(it.date) }.getOrNull()
            require(parsed != null && parsed.toString() == it.date && it.date >= trip.startDate && it.date <= trip.endDate) { "Tanggal tempat harus berada di rentang perjalanan." }
            require(it.note.length <= 300) { "Catatan tempat maksimal 300 karakter." }
        }
        require(trip.stops.map { it.destinationId to it.date }.distinct().size == trip.stops.size) { "Tempat ini sudah ditambahkan pada hari tersebut." }
    }
    fun email(value: String) = value.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
    fun password(value: String) = value.length in 8..128
    fun destination(d: Destination) {
        require(d.name.trim().length in 3..100 && d.region.trim().length in 2..100) { "Isi nama (3–100 karakter) dan wilayah (2–100 karakter)." }
        require(d.category in listOf("Alam","Budaya","Bahari")) { "Pilih kategori yang tersedia." }
        require(d.description.trim().length in 20..3000 && d.tip.trim().length in 10..1000) { "Deskripsi minimal 20 karakter dan tips minimal 10 karakter." }
        require(d.highlights.size in 1..3 && d.highlights.all { it.trim().length in 1..100 }) { "Isi 1–3 daya tarik, masing-masing maksimal 100 karakter." }
        val url = runCatching { java.net.URI(d.source) }.getOrNull()
        require(url?.scheme == "https" && !url.host.isNullOrBlank() && url.userInfo == null && d.source.length <= 500) { "Sumber harus URL HTTPS yang valid." }
        require(d.art in 0..5 && d.status in listOf("draft","published","archived")) { "Status atau ilustrasi tidak valid." }
    }
}

object Catalog {
    val all = listOf(
        Destination("raja-ampat", "Raja Ampat", "Papua Barat Daya", "Bahari", "Kepulauan dengan bentang karst dan kawasan laut yang menjadi daya tarik Papua Barat Daya. Mulai merencanakan akses melalui Sorong, lalu pilih pulau yang ingin dijelajahi.", listOf("Bentang pulau karst", "Wisata bahari", "Perjalanan antarpulau"), "Periksa akses kapal, cuaca, dan ketentuan kawasan dengan pengelola sebelum berangkat.", "https://www.indonesia.travel/id/id/travel-ideas/marine/raja-ampat-pristine-place-in-the-world", 0),
        Destination("borobudur", "Candi Borobudur", "Magelang, Jawa Tengah", "Budaya", "Kompleks candi Buddha yang dikenal melalui stupa, relief, dan arsitektur berundaknya. Borobudur tercatat sebagai Warisan Dunia UNESCO.", listOf("Arsitektur candi", "Relief bersejarah", "Warisan Dunia"), "Akses naik bangunan dan kunjungan pelataran dapat memiliki aturan berbeda. Cek pengelola untuk tiket dan jam terkini.", "https://whc.unesco.org/en/list/592/", 1),
        Destination("bromo", "Bromo Tengger Semeru", "Jawa Timur", "Alam", "Bentang pegunungan vulkanik dan lautan pasir menjadi ciri kawasan Bromo Tengger Semeru. Area ini mencakup kawasan konservasi dengan akses yang diatur pengelola.", listOf("Lautan pasir", "Lanskap vulkanik", "Panorama pegunungan"), "Status buka kawasan dapat berubah. Pastikan informasi resmi pengelola sebelum membuat perjalanan; katalog ini bukan informasi status buka langsung.", "https://www.indonesia.travel/id/id/destination/java/east-java/bromo-tengger-semeru-national-park", 2),
        Destination("danau-toba", "Danau Toba", "Sumatera Utara", "Alam", "Danau vulkanik luas di Sumatera Utara, dengan Pulau Samosir dan budaya Batak sebagai bagian dari pengalaman menjelajah kawasan. Parapat merupakan salah satu pintu akses.", listOf("Panorama danau", "Pulau Samosir", "Budaya Batak"), "Sesuaikan waktu perjalanan darat dan penyeberangan. Cek jadwal kapal dari operator yang dipilih.", "https://www.indonesia.travel/gb/en/destination/sumatra/north-sumatra/lake-toba-the-wonder-of-the-lake-in-north-sumatra0", 3),
        Destination("komodo", "Taman Nasional Komodo", "Nusa Tenggara Timur", "Bahari", "Kawasan Warisan Dunia UNESCO yang meliputi pulau-pulau, ekosistem laut, dan habitat komodo. Labuan Bajo menjadi salah satu basis perencanaan kunjungan kawasan.", listOf("Kepulauan Komodo", "Ekosistem pesisir", "Warisan Dunia"), "Ikuti ketentuan pengelola dan pendampingan petugas. Periksa izin, akses, dan operator perjalanan sebelum berangkat.", "https://whc.unesco.org/en/list/609/", 4),
        Destination("prambanan", "Candi Prambanan", "Yogyakarta & Jawa Tengah", "Budaya", "Kompleks candi Hindu dengan menara-menara candi dan relief yang menjadi bagian dari lanskap budaya Jawa. Kompleks ini tercatat dalam daftar Warisan Dunia UNESCO.", listOf("Menara candi", "Relief dan sejarah", "Warisan Dunia"), "Jadwal pertunjukan dan tiket kawasan perlu dicek terpisah melalui pengelola.", "https://whc.unesco.org/en/list/642/", 5)
    )
    fun search(query: String, category: String) = all.filter {
        (category == "Semua" || it.category == category) && listOf(it.name, it.region, it.category).any { field -> field.contains(query.trim(), ignoreCase = true) }
    }
}

