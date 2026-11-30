package com.joncetified.travelexplorer

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {
    private val vm: TravelViewModel by viewModels()
    private val green = Color.rgb(36,93,80)
    private val ink = Color.rgb(31,48,42)
    private val muted = Color.rgb(106,119,111)
    private lateinit var body: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private var activeDialog: androidx.appcompat.app.AlertDialog? = null
    private var state = CloudState(false)
    private val pages = listOf("Jelajah", "Tersimpan", "Perjalanan", "Akun")
    private val navIds = listOf(R.id.nav_explore,R.id.nav_saved,R.id.nav_trips,R.id.nav_account)
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun col(padding: Int = 0) = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(padding),dp(padding),dp(padding),dp(padding)) }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun text(value: String, size: Float = 15f, color: Int = ink, bold: Boolean = false) = TextView(this).apply {
        this.text = value; textSize = size; setTextColor(color); if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setLineSpacing(dp(3).toFloat(), 1f)
    }
    private fun gap(parent: LinearLayout, height: Int = 12) { parent.addView(View(this), LinearLayout.LayoutParams(1,dp(height))) }
    private fun button(label: String, primary: Boolean = true, click: () -> Unit) = MaterialButton(this, null, if (primary) com.google.android.material.R.attr.materialButtonStyle else com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
        text = label; isAllCaps = false; cornerRadius = dp(14); minHeight = dp(50); setOnClickListener { if (!vm.busy.value) click() }
    }
    private fun card(parent: LinearLayout, padding: Int = 18, block: (LinearLayout) -> Unit): MaterialCardView {
        val card = MaterialCardView(this).apply { radius = dp(22).toFloat(); cardElevation = 0f; strokeWidth = dp(1); strokeColor = Color.rgb(225,231,223); setCardBackgroundColor(Color.WHITE) }
        card.addView(col(padding).also(block)); parent.addView(card, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(14) }); return card
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm.page = savedInstanceState?.getString("page") ?: vm.page
        vm.detailId = savedInstanceState?.getString("detail") ?: vm.detailId
        vm.tripId = savedInstanceState?.getString("trip") ?: vm.tripId
        vm.query = savedInstanceState?.getString("query") ?: vm.query
        vm.category = savedInstanceState?.getString("category") ?: vm.category
        val root = col().apply { setBackgroundColor(Color.rgb(248,247,243)) }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left,bars.top,bars.right,bars.bottom); insets
        }
        val brand = row().apply { setPadding(dp(22),dp(12),dp(22),dp(10)) }
        val logo = ImageView(this).apply { setImageResource(R.drawable.ic_compass); contentDescription = "Travel Explorer" }
        brand.addView(logo, LinearLayout.LayoutParams(dp(34),dp(34)))
        brand.addView(text("  TRAVEL EXPLORER", 14f, green, true), LinearLayout.LayoutParams(0,-2,1f))
        root.addView(brand)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { isIndeterminate = true; visibility = View.GONE }
        root.addView(progress, LinearLayout.LayoutParams(-1,dp(3)))
        status = text("",12f,muted).apply { setPadding(dp(22),0,dp(22),dp(6)); visibility=View.GONE }
        root.addView(status)
        body = col(22)
        scroll = ScrollView(this).apply { isFillViewport = true; addView(body); clipToPadding = false }
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        val nav = BottomNavigationView(this).apply {
            labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_LABELED
            setBackgroundColor(Color.WHITE)
            val icons = listOf(R.drawable.ic_explore, R.drawable.ic_saved, R.drawable.ic_trip, R.drawable.ic_profile)
            pages.forEachIndexed { i, page -> menu.add(0,navIds[i],i,page).setIcon(icons[i]) }
            selectedItemId = navIds[pages.indexOf(vm.page).coerceAtLeast(0)]
            setOnItemSelectedListener { item -> vm.page=pages[navIds.indexOf(item.itemId)]; vm.detailId=null; vm.tripId=null; render(); scroll.scrollTo(0,0); true }
        }
        root.addView(nav)
        setContentView(root)
        onBackPressedDispatcher.addCallback(this, object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (vm.detailId != null) { vm.detailId=null; render() }
                else if (vm.tripId != null) { vm.tripId=null; render() }
                else if (vm.page != "Jelajah") nav.selectedItemId=R.id.nav_explore
                else { isEnabled=false; onBackPressedDispatcher.onBackPressed() }
            }
        })
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { vm.cloud.state.collect { state=it; val y=scroll.scrollY; render(); scroll.post { scroll.scrollTo(0,y) } } }
            launch { vm.busy.collect { busy -> progress.visibility=if(busy) View.VISIBLE else View.GONE; activeDialog?.getButton(-1)?.isEnabled=!busy } }
            launch { vm.events.collect { Toast.makeText(this@MainActivity,it,Toast.LENGTH_LONG).show() } }
        } }
    }
    override fun onSaveInstanceState(out: Bundle) {
        out.putString("page",vm.page); out.putString("detail",vm.detailId); out.putString("trip",vm.tripId); out.putString("query",vm.query); out.putString("category",vm.category)
        super.onSaveInstanceState(out)
    }
    override fun onDestroy() { activeDialog?.dismiss(); activeDialog=null; super.onDestroy() }
    private fun render() {
        body.removeAllViews()
        if (vm.page == "Kelola" && !state.isAdmin) vm.page="Akun"
        val message = state.error ?: state.catalogError ?: when {
            state.catalogLoading -> "Memuat katalog destinasi..."
            state.configured && state.catalogCached -> "Katalog belum terkonfirmasi cloud. Periksa koneksi internet."
            state.pendingTrips || state.pendingFavorites -> "Perubahan menunggu sinkronisasi."
            state.loading -> "Memuat perjalanan Anda…"
            state.user != null && state.cached -> "Menampilkan cache; koneksi cloud belum terkonfirmasi."
            else -> ""
        }
        status.text=message; status.visibility=if(message.isBlank()) View.GONE else View.VISIBLE
        if (state.error!=null || state.catalogError!=null) body.addView(button("Coba muat ulang",false) { vm.cloud.refresh() })
        vm.detailId?.let { id -> state.destinations.find { it.id==id }?.let { detail(it); return } }
        vm.tripId?.let { id -> state.trips.find { it.id==id }?.let { tripDetail(it); return }; if (!state.loading) vm.tripId=null }
        when(vm.page) { "Jelajah" -> explore(); "Tersimpan" -> saved(); "Perjalanan" -> trips(); "Kelola" -> manageCatalog(); else -> account() }
    }
    private fun heading(kicker: String, title: String, description: String) {
        body.addView(text(kicker.uppercase(),11f,green,true)); gap(body,6)
        body.addView(text(title,30f,ink,true)); gap(body,8)
        body.addView(text(description,14f,muted)); gap(body,22)
    }
    private fun explore() {
        heading("Lebih dekat dengan Indonesia", "Ke mana kita\nberikutnya?", "Temukan tempat yang berarti. Susun perjalanan dengan caramu sendiri.")
        val search = TextInputLayout(this).apply { hint="Cari destinasi atau wilayah"; boxBackgroundMode=TextInputLayout.BOX_BACKGROUND_OUTLINE; setBoxCornerRadii(dp(16).toFloat(),dp(16).toFloat(),dp(16).toFloat(),dp(16).toFloat()) }
        val input=TextInputEditText(search.context).apply { setSingleLine(); inputType=InputType.TYPE_CLASS_TEXT; setText(vm.query) }
        search.addView(input); body.addView(search); gap(body,12)
        val categories=ChipGroup(this).apply { isSingleSelection=true; isSelectionRequired=true }
        listOf("Semua","Alam","Budaya","Bahari").forEach { category -> categories.addView(Chip(this).apply { text=category; isCheckable=true; isChecked=vm.category==category; setOnClickListener { vm.category=category; drawResults() } }) }
        body.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled=false; addView(categories) }); gap(body,12)
        results=col(); body.addView(results)
        input.doAfterTextChanged { vm.query=it.toString(); drawResults() }
        drawResults()
    }
    private var results: LinearLayout? = null
    private fun drawResults() {
        val parent=results ?: return; parent.removeAllViews()
        val places=state.destinations.filter { it.status=="published" && (vm.category=="Semua" || it.category==vm.category) && listOf(it.name,it.region,it.category).any { value -> value.contains(vm.query.trim(),ignoreCase=true) } }
        parent.addView(text("${places.size} destinasi pilihan",14f,muted,true)); gap(parent,16)
        places.forEach { destinationCard(parent,it) }
        if(places.isEmpty()) parent.addView(text("Belum menemukan tempat? Coba nama wilayah atau kategori lain.",16f,muted))
    }
    private fun destinationCard(parent: LinearLayout, place: Destination) {
        val card=card(parent,0) { box ->
            box.addView(ScenicView(this,place.art),LinearLayout.LayoutParams(-1,dp(160)))
            box.addView(col(18).apply {
                addView(text(place.category.uppercase(),11f,green,true)); gap(this,4)
                addView(text(place.name,22f,ink,true)); addView(text(place.region,13f,muted)); gap(this,8)
                addView(text("Jelajahi destinasi  →",14f,green,true))
            })
        }
        card.isClickable=true; card.isFocusable=true; card.contentDescription="Lihat ${place.name}"
        card.setOnClickListener { vm.detailId=place.id; render(); scroll.scrollTo(0,0) }
    }
    private fun detail(place: Destination) {
        body.addView(button("← Kembali",false) { vm.detailId=null; render() }); gap(body,12)
        card(body,0) { it.addView(ScenicView(this,place.art),LinearLayout.LayoutParams(-1,dp(210))) }
        heading(place.category,place.name,place.region)
        if(place.status!="published") { body.addView(text("Destinasi ${if(place.status=="archived") "diarsipkan" else "masih berupa draf"}. Tidak tersedia untuk rencana baru.",14f,Color.RED));gap(body,12) }
        body.addView(text(place.description,16f)); gap(body,18)
        val tags=row(); place.highlights.forEach { item -> tags.addView(text("• $item\n",12f,green),LinearLayout.LayoutParams(0,-2,1f)) }; body.addView(tags); gap(body,18)
        card(body) { it.addView(text("Sebelum berangkat",17f,ink,true)); gap(it,6); it.addView(text(place.tip,14f,muted)) }
        if(place.status=="published" || place.id in state.favorites) body.addView(button(if(place.id in state.favorites) "Hapus dari tersimpan" else "Simpan destinasi",false) { requireLogin { vm.action("Favorit diperbarui") { vm.cloud.favorite(place,place.id in state.favorites) } } })
        if(place.status=="published") body.addView(button("+ Tambahkan ke perjalanan") { requireLogin { chooseTrip(place) } })
        body.addView(button("Buka lokasi di peta",false) { openUrl("https://www.google.com/maps/search/?api=1&query="+Uri.encode(place.name+" "+place.region)) })
        body.addView(button("Baca sumber destinasi ↗",false) { openUrl(place.source) })
        gap(body,10); body.addView(text("Panduan kurasi pengelola • Revisi ${place.revision}\nHarga, jam buka, serta ketersediaan perlu dicek pada pengelola. Ilustrasi bukan foto lokasi.",12f,muted))
    }
    private fun requireLogin(action: () -> Unit) {
        if(state.user!=null) action()
        else if(state.configured) authDialog(false)
        else MaterialAlertDialogBuilder(this).setTitle("Akun belum tersedia").setMessage("Koneksi Firebase untuk aplikasi ini belum diaktifkan. Anda tetap bisa menjelajahi destinasi dan membuka peta.").setPositiveButton("Mengerti",null).show()
    }
    private fun saved() {
        heading("Koleksi pribadi", "Tempat tersimpan", "Simpan inspirasi hari ini untuk perjalanan berikutnya.")
        if(state.user==null) { signInCard(); return }
        val list=state.destinations.filter { it.id in state.favorites && it.status!="draft" }
        if(list.isEmpty()) empty("Belum ada tempat tersimpan", "Buka destinasi di Jelajah, lalu pilih Simpan destinasi.")
        list.forEach { destinationCard(body,it) }
    }
    private fun trips() {
        heading("Ruang untuk berpetualang", "Perjalananmu", "Atur tanggal, tempat, dan catatan dalam satu itinerary.")
        if(state.user==null) { signInCard(); return }
        body.addView(button("+ Buat perjalanan") { tripDialog() }); gap(body,16)
        if(state.trips.isEmpty()) empty("Perjalanan pertama dimulai di sini", "Buat rencana, lalu tambahkan destinasi pilihanmu.")
        state.trips.forEach { trip -> card(body) { box ->
            box.addView(text(trip.title,23f,ink,true)); gap(box,6)
            box.addView(text("${trip.startDate}  —  ${trip.endDate}",13f,muted)); gap(box,8)
            box.addView(text("${trip.stops.size} tempat • Rencana pribadi",13f,green))
            box.addView(button("Lihat itinerary",false) { vm.tripId=trip.id; render(); scroll.scrollTo(0,0) })
        } }
    }
    private fun tripDetail(trip: Trip) {
        body.addView(button("← Semua perjalanan",false) { vm.tripId=null; render() }); gap(body,12)
        heading("Itinerary pribadi",trip.title,"${trip.startDate} — ${trip.endDate}")
        if(trip.note.isNotBlank()) { body.addView(text(trip.note,15f,muted)); gap(body,16) }
        body.addView(button("Edit perjalanan",false) { tripDialog(trip) }); gap(body,12)
        if(trip.stops.isEmpty()) empty("Itinerary masih kosong", "Tambahkan tempat melalui Jelajah → detail destinasi → Tambahkan ke perjalanan.")
        trip.stops.withIndex().sortedWith(compareBy({it.value.date},{it.index})).forEach { (index,stop) ->
            val destination=state.destinations.find { it.id==stop.destinationId }
            if(destination==null) { card(body) { it.addView(text("Destinasi belum tersedia di katalog: ${stop.destinationId}"));it.addView(button("Hapus tempat",false) { vm.action { vm.cloud.saveTrip(trip.copy(stops=trip.stops.filterIndexed { i,_ -> i!=index })) } }) };return@forEach }
            card(body) { box ->
                box.addView(text(stop.date,12f,green,true)); gap(box,6); box.addView(text(destination.name,21f,ink,true)); box.addView(text(destination.region,13f,muted))
                if(stop.note.isNotBlank()) { gap(box,8); box.addView(text(stop.note,14f)) }
                box.addView(button("Peta & detail",false) { vm.detailId=destination.id; render() })
                box.addView(button("Edit hari / catatan",false) { stopDialog(trip,destination,index) })
                val order=row()
                order.addView(button("↑ Naik",false) { moveStop(trip,index,-1) },LinearLayout.LayoutParams(0,-2,1f))
                order.addView(button("↓ Turun",false) { moveStop(trip,index,1) },LinearLayout.LayoutParams(0,-2,1f)); box.addView(order)
                box.addView(button("Hapus tempat",false) { confirm("Hapus ${destination.name} dari itinerary?") { vm.action("Tempat dihapus") { vm.cloud.saveTrip(trip.copy(stops=trip.stops.filterIndexed { i,_ -> i!=index })) } } })
            }
        }
        body.addView(button("Bagikan rencana",false) {
            val content=buildString { append("${trip.title}\n${trip.startDate} — ${trip.endDate}\n"); trip.stops.sortedBy { it.date }.forEach { stop -> append("\n${stop.date}: ${state.destinations.find { it.id==stop.destinationId }?.name ?: stop.destinationId}\n${stop.note}\n") }; if(trip.note.isNotBlank()) append("\n${trip.note}") }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,content) },"Bagikan itinerary"))
        })
        body.addView(button("Hapus perjalanan",false) { confirm("Hapus perjalanan ini beserta itinerary-nya?") { vm.action("Perjalanan dihapus",after={vm.tripId=null;render()}) { vm.cloud.deleteTrip(trip) } } })
    }
    private fun moveStop(trip: Trip,index: Int,delta: Int) {
        val sameDay=trip.stops.indices.filter { trip.stops[it].date==trip.stops[index].date }
        val target=sameDay.getOrNull(sameDay.indexOf(index)+delta) ?: return
        val changed=trip.stops.toMutableList(); val temp=changed[index];changed[index]=changed[target];changed[target]=temp
        vm.action { vm.cloud.saveTrip(trip.copy(stops=changed)) }
    }
    private fun account() {
        heading("Travel Explorer", "Ruang pribadimu", "Jelajahi Indonesia. Simpan rencana di akunmu.")
        if(state.user==null) signInCard() else card(body) { box ->
            box.addView(text("Selamat datang",22f,ink,true)); box.addView(text(state.user!!.email,15f,muted)); gap(box,12)
            box.addView(text("Role: ${if(state.isAdmin) "Admin" else "Traveler"}",15f,green,true))
            if(state.isAdmin) box.addView(button("Kelola destinasi") { vm.page="Kelola";vm.detailId=null;vm.tripId=null;render();scroll.scrollTo(0,0) })
            box.addView(text("${state.favorites.size} tersimpan   ·   ${state.trips.size} perjalanan",15f,green,true)); gap(box,12)
            box.addView(button("Muat ulang cloud",false) { vm.cloud.refresh() })
            box.addView(button("Keluar",false) { confirm("Keluar dari akun ini?") { vm.cloud.signOut(); vm.tripId=null; vm.detailId=null; render() } })
        }
        card(body) { box -> box.addView(text("Dirancang untuk menjelajah",18f,ink,true)); gap(box,8); box.addView(text("Temukan destinasi, susun itinerary, dan buka lokasi melalui peta. Travel Explorer tidak menjual tiket atau menerima pembayaran.",14f,muted)); gap(box,8); box.addView(text("Favorit dan perjalanan tersimpan pada akun Firebase Anda. Detail yang dibagikan hanya dikirim saat Anda memilih aplikasi penerima.",13f,muted)) }
        if(BuildConfig.USE_FIREBASE_EMULATORS) body.addView(text("BUILD PENGUJIAN • Firebase Emulator lokal",12f,Color.RED))
    }
    private fun signInCard() { card(body) { box ->
        box.addView(text("Bawa rencanamu ke mana saja",22f,ink,true)); gap(box,8)
        box.addView(text(if(state.configured) "Masuk untuk menyimpan favorit dan itinerary secara pribadi." else "Jelajah tersedia. Layanan akun belum diaktifkan oleh pengelola aplikasi.",14f,muted)); gap(box,12)
        if(state.configured) { box.addView(button("Masuk") { authDialog(false) }); box.addView(button("Buat akun",false) { authDialog(true) }); box.addView(button("Lupa kata sandi?",false) { resetDialog() }) }
    } }
    private fun empty(title: String,description: String) { card(body) { it.addView(text(title,21f,ink,true));gap(it,8);it.addView(text(description,14f,muted)) } }
    private fun manageCatalog() {
        heading("Panel Admin","Kelola destinasi","Buat draf, periksa sumber, lalu terbitkan. Arsip tetap tersedia pada itinerary lama.")
        body.addView(button("+ Buat destinasi") { destinationDialog() });gap(body,12)
        val counts=state.destinations.groupingBy { it.status }.eachCount()
        body.addView(text("${counts["published"] ?: 0} terbit • ${counts["draft"] ?: 0} draf • ${counts["archived"] ?: 0} arsip",14f,green));gap(body,12)
        state.destinations.forEach { place -> card(body) { box ->
            box.addView(text(place.name,21f,ink,true));box.addView(text("${place.region} • ${place.status} • Revisi ${place.revision}",13f,muted))
            box.addView(button("Edit ${place.name}",false) { destinationDialog(place) })
            val next=if(place.status=="published") "archived" else "published"
            box.addView(button(if(next=="published") "Terbitkan" else "Arsipkan",false) { confirm("${if(next=="published") "Terbitkan" else "Arsipkan"} ${place.name}?") { vm.action("Status destinasi diperbarui") { vm.cloud.saveDestination(place.copy(status=next)) } } })
            if(place.status=="draft") box.addView(button("Hapus draf",false) { confirm("Hapus draf ${place.name}?") { vm.action("Draf dihapus") { vm.cloud.deleteDraft(place) } } })
        } }
    }
    private fun destinationDialog(original: Destination?=null) = form(if(original==null) "Destinasi baru" else "Edit destinasi","Simpan") { panel,dialog ->
        val name=field(panel,"Nama destinasi",original?.name.orEmpty())
        val region=field(panel,"Wilayah",original?.region.orEmpty())
        panel.addView(text("Kategori",13f,muted))
        val categories=listOf("Alam","Budaya","Bahari")
        val category=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,categories);setSelection(categories.indexOf(original?.category).coerceAtLeast(0)) };panel.addView(category)
        val description=field(panel,"Deskripsi (20–3000 karakter)",original?.description.orEmpty(),multiline=true)
        val highlights=field(panel,"Daya tarik (1–3 baris)",original?.highlights?.joinToString("\n").orEmpty(),multiline=true)
        val tip=field(panel,"Tips sebelum berangkat",original?.tip.orEmpty(),multiline=true)
        val source=field(panel,"URL sumber resmi (https://)",original?.source.orEmpty())
        panel.addView(text("Ilustrasi",13f,muted))
        val art=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Kepulauan","Candi","Gunung","Danau","Pesisir","Warisan budaya"));setSelection(original?.art ?: 0) };panel.addView(art)
        panel.addView(text("Destinasi baru disimpan sebagai draf. Terbitkan dari panel setelah memeriksa isinya.",12f,muted))
        val submit: ()->Unit = { vm.action("Destinasi tersimpan",after={dialog.dismiss()}) {
            vm.cloud.saveDestination(Destination(original?.id.orEmpty(),name.text.toString(),region.text.toString(),categories[category.selectedItemPosition],description.text.toString(),
                highlights.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },tip.text.toString(),source.text.toString().trim(),art.selectedItemPosition,original?.status ?: "draft",original?.revision ?: 0))
        } };submit
    }
    private fun field(parent: LinearLayout,label: String,value: String="",password: Boolean=false,multiline: Boolean=false): TextInputEditText {
        val wrapper=TextInputLayout(this).apply { hint=label;boxBackgroundMode=TextInputLayout.BOX_BACKGROUND_OUTLINE }
        val entry=TextInputEditText(wrapper.context).apply {
            inputType=if(password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else if(multiline) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE else InputType.TYPE_CLASS_TEXT
            setText(value);setSingleLine(!multiline);if(multiline) minLines=2
        }
        if(password) wrapper.endIconMode=TextInputLayout.END_ICON_PASSWORD_TOGGLE
        wrapper.addView(entry);parent.addView(wrapper);gap(parent,8);return entry
    }
    private fun form(title: String,label: String,build: (LinearLayout, androidx.appcompat.app.AlertDialog) -> (() -> Unit)) {
        val panel=col(20);val holder=ScrollView(this).apply { addView(panel) }
        val dialog=MaterialAlertDialogBuilder(this).setTitle(title).setView(holder).setNegativeButton("Batal",null).setPositiveButton(label,null).create()
        val submit=build(panel,dialog)
        dialog.setOnShowListener { dialog.getButton(-1).setOnClickListener { if(!vm.busy.value) submit() };dialog.getButton(-1).isEnabled=!vm.busy.value }
        dialog.setOnDismissListener { if(activeDialog===dialog) activeDialog=null }
        activeDialog?.dismiss();activeDialog=dialog;dialog.show()
    }
    private fun authDialog(register: Boolean) = form(if(register) "Buat akun" else "Masuk",if(register) "Daftar" else "Masuk") { panel,dialog ->
        val email=field(panel,"Email").apply { inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val password=field(panel,"Kata sandi",password=true)
        val confirmation=if(register) field(panel,"Ulangi kata sandi",password=true) else null
        panel.addView(text(if(register) "Gunakan kata sandi minimal 8 karakter." else "Masuk dengan akun Travel Explorer Anda.",12f,muted))
        val submit: ()->Unit = { vm.action(if(register) "Akun berhasil dibuat" else "Selamat datang",after={dialog.dismiss()}) {
            if(register) vm.cloud.signUp(email.text.toString(),password.text.toString(),confirmation!!.text.toString()) else vm.cloud.signIn(email.text.toString(),password.text.toString())
        } };submit
    }
    private fun resetDialog() = form("Pulihkan akun","Kirim tautan") { panel,dialog ->
        val email=field(panel,"Email akun")
        val submit: ()->Unit = { vm.action("Jika email terdaftar, periksa pesan pemulihan di kotak masuk.",after={dialog.dismiss()}) { vm.cloud.reset(email.text.toString()) } };submit
    }
    private fun dateField(panel: LinearLayout,label: String,initial: String): TextInputEditText {
        val entry=field(panel,label,initial).apply { isFocusable=false;isClickable=true;contentDescription=label }
        entry.setOnClickListener { val value=runCatching { LocalDate.parse(entry.text.toString()) }.getOrDefault(LocalDate.now())
            DatePickerDialog(this,{_,y,m,d -> entry.setText(LocalDate.of(y,m+1,d).toString())},value.year,value.monthValue-1,value.dayOfMonth).show()
        };return entry
    }
    private fun tripDialog(original: Trip?=null) = form(if(original==null) "Perjalanan baru" else "Edit perjalanan","Simpan") { panel,dialog ->
        val title=field(panel,"Nama perjalanan",original?.title.orEmpty())
        val start=dateField(panel,"Tanggal mulai",original?.startDate ?: LocalDate.now().toString())
        val end=dateField(panel,"Tanggal selesai",original?.endDate ?: LocalDate.now().plusDays(2).toString())
        val note=field(panel,"Catatan (opsional)",original?.note.orEmpty(),multiline=true)
        val submit: ()->Unit = { vm.action("Perjalanan tersimpan",after={dialog.dismiss()}) { vm.cloud.saveTrip((original ?: Trip()).copy(title=title.text.toString(),startDate=start.text.toString(),endDate=end.text.toString(),note=note.text.toString())) } };submit
    }
    private fun chooseTrip(place: Destination) {
        if(state.trips.isEmpty()) { MaterialAlertDialogBuilder(this).setTitle("Buat perjalanan dahulu").setMessage("Tentukan tanggal perjalanan, lalu tambahkan ${place.name} dari halaman ini.").setNegativeButton("Nanti",null).setPositiveButton("Buat perjalanan") {_,_ -> tripDialog() }.show();return }
        val choices = state.trips.toList()
        MaterialAlertDialogBuilder(this).setTitle("Tambahkan ke perjalanan").setItems(choices.map { "${it.title}\n${it.startDate} — ${it.endDate}" }.toTypedArray()) {_,which ->
            val selected = choices.getOrNull(which)
            val current = state.trips.find { it.id == selected?.id }
            if (current != null) stopDialog(current,place)
            else Toast.makeText(this,"Perjalanan sudah tidak tersedia. Muat ulang daftar.",Toast.LENGTH_LONG).show()
        }.show()
    }
    private fun stopDialog(trip: Trip,place: Destination,index: Int?=null) = form(place.name,if(index==null) "Tambahkan" else "Simpan") { panel,dialog ->
        panel.addView(text("${trip.title}\n${trip.startDate} — ${trip.endDate}",14f,muted));gap(panel,12)
        val original=index?.let { trip.stops[it] }
        val date=dateField(panel,"Hari kunjungan",original?.date ?: trip.startDate)
        val note=field(panel,"Catatan tempat (opsional)",original?.note.orEmpty(),multiline=true)
        val submit: ()->Unit = { val stops=trip.stops.toMutableList();val stop=Stop(place.id,date.text.toString(),note.text.toString());if(index==null) stops.add(stop) else stops[index]=stop
            vm.action("Itinerary diperbarui",after={dialog.dismiss()}) { vm.cloud.saveTrip(trip.copy(stops=stops)) }
        };submit
    }
    private fun confirm(message: String,action: () -> Unit) { MaterialAlertDialogBuilder(this).setMessage(message).setNegativeButton("Batal",null).setPositiveButton("Ya, lanjutkan") {_,_ -> action() }.show() }
    private fun openUrl(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }.onFailure { Toast.makeText(this,"Tidak ada aplikasi untuk membuka tautan.",Toast.LENGTH_LONG).show() } }
}
