package com.joncetified.travelexplorer

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class TravelApplication : Application() {
    lateinit var cloud: CloudStore
    override fun onCreate() { super.onCreate(); cloud = CloudStore(this) }
}

data class CloudState(val configured: Boolean, val user: Traveler? = null,
    val favorites: Set<String> = emptySet(), val trips: List<Trip> = emptyList(),
    val loading: Boolean = false, val pendingFavorites: Boolean = false,
    val pendingTrips: Boolean = false, val cached: Boolean = false, val error: String? = null,
    val destinations: List<Destination> = emptyList(), val isAdmin: Boolean = false,
    val catalogLoading: Boolean = true, val catalogError: String? = null, val catalogCached: Boolean = true)

internal data class CollectionStatus(val ready: Boolean = false, val cached: Boolean = true, val error: String? = null)
internal fun CloudState.withCollectionStatus(favorites: CollectionStatus, trips: CollectionStatus) = copy(
    loading = !favorites.ready || !trips.ready,
    cached = favorites.cached || trips.cached,
    error = listOfNotNull(favorites.error, trips.error).joinToString("\n").ifEmpty { null }
)

class CloudStore(app: Application) {
    private val firebase: FirebaseApp? = if (BuildConfig.DEBUG && BuildConfig.USE_FIREBASE_EMULATORS) {
        runCatching { FirebaseApp.getInstance("travel-emulator") }.getOrNull() ?: FirebaseApp.initializeApp(app,
            FirebaseOptions.Builder().setProjectId("demo-travel-explorer")
                .setApplicationId("1:123456789:android:travelexplorer")
                .setApiKey("AIzaSyEmulatorOnlyNotAProductionKey123456").build(), "travel-emulator")
    } else FirebaseApp.initializeApp(app)
    private val auth = firebase?.let { FirebaseAuth.getInstance(it) }
    private val db = firebase?.let { FirebaseFirestore.getInstance(it) }
    private var favoriteListener: ListenerRegistration? = null
    private var tripListener: ListenerRegistration? = null
    private var catalogListener: ListenerRegistration? = null
    private var roleListener: ListenerRegistration? = null
    private var catalogGeneration = 0
    private var generation = 0
    private var favoriteStatus = CollectionStatus()
    private var tripStatus = CollectionStatus()
    private val mutable = MutableStateFlow(CloudState(firebase != null))
    val state = mutable.asStateFlow()

    init {
        if (BuildConfig.DEBUG && BuildConfig.USE_FIREBASE_EMULATORS) {
            auth?.useEmulator("10.0.2.2", 9099)
            db?.useEmulator("10.0.2.2", 8080)
        }
        db?.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
        auth?.addAuthStateListener { refresh() }
        if (firebase == null) mutable.value = mutable.value.copy(destinations=Catalog.all,catalogLoading=false,
            catalogError="Firebase belum dikonfigurasi. Menampilkan panduan bawaan.")
    }
    fun refresh() {
        favoriteListener?.remove(); tripListener?.remove(); roleListener?.remove()
        val listenerGeneration = ++generation
        favoriteStatus = CollectionStatus(); tripStatus = CollectionStatus()
        val user = auth?.currentUser
        mutable.value = CloudState(firebase != null, user?.let { Traveler(it.uid, it.email.orEmpty()) }, loading = user != null,
            destinations=mutable.value.destinations.filter { it.status != "draft" })
        watchCatalog(false)
        if (user == null || db == null) return
        val uid = user.uid
        roleListener = db.collection("roles").document(uid).addSnapshotListener { snapshot, error ->
            if (generation != listenerGeneration || auth.currentUser?.uid != uid) return@addSnapshotListener
            val admin = error == null && snapshot?.getBoolean("admin") == true
            if (mutable.value.isAdmin != admin) {
                mutable.value = mutable.value.copy(isAdmin=admin,destinations=mutable.value.destinations.filter { admin || it.status != "draft" })
                watchCatalog(admin)
            }
        }
        val root = db.collection("users").document(uid)
        favoriteListener = root.collection("favorites").addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (generation != listenerGeneration || auth.currentUser?.uid != uid) return@addSnapshotListener
            if (error != null) favoriteStatus = CollectionStatus(true, true, "Favorit belum dapat dimuat. Periksa koneksi dan coba lagi.")
            else if (snapshot != null) {
                favoriteStatus = CollectionStatus(true, snapshot.metadata.isFromCache)
                mutable.value = mutable.value.copy(
                favorites = snapshot.documents.map { it.id }.toSet(),
                pendingFavorites = snapshot.metadata.hasPendingWrites())
            }
            mutable.value = mutable.value.withCollectionStatus(favoriteStatus, tripStatus)
        }
        tripListener = root.collection("trips").addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (generation != listenerGeneration || auth.currentUser?.uid != uid) return@addSnapshotListener
            if (error != null) tripStatus = CollectionStatus(true, true, "Perjalanan belum dapat dimuat. Periksa koneksi dan coba lagi.")
            else if (snapshot != null) {
                val trips = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        val stops = (doc.get("stops") as? List<*>)?.map { value ->
                            val m = value as Map<*, *>
                            Stop(m["destinationId"] as String, m["date"] as String, m["note"] as? String ?: "")
                        }.orEmpty()
                        Trip(doc.id, doc.getString("title").orEmpty(), doc.getString("startDate").orEmpty(), doc.getString("endDate").orEmpty(), doc.getString("note").orEmpty(), stops, doc.getLong("revision") ?: 0).also { TravelRules.trip(it,null) }
                    }.getOrNull()
                }.sortedBy { it.startDate }
                tripStatus = CollectionStatus(true, snapshot.metadata.isFromCache,
                    if (trips.size != snapshot.size()) "Sebagian perjalanan memiliki data yang tidak valid." else null)
                mutable.value = mutable.value.copy(trips = trips, pendingTrips = snapshot.metadata.hasPendingWrites())
            }
            mutable.value = mutable.value.withCollectionStatus(favoriteStatus, tripStatus)
        }
    }
    private fun watchCatalog(admin: Boolean) {
        val database = db ?: return
        catalogListener?.remove()
        val currentGeneration = ++catalogGeneration
        mutable.value = mutable.value.copy(catalogLoading=true,catalogError=null)
        val collection = database.collection("destinations")
        val query = if (admin) collection else collection.whereIn("status",listOf("published","archived"))
        catalogListener = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (catalogGeneration != currentGeneration) return@addSnapshotListener
            if (error != null) {
                mutable.value = mutable.value.copy(catalogLoading=false,catalogError="Katalog belum dapat dimuat. Periksa koneksi lalu muat ulang.")
            } else if (snapshot != null) {
                val places = snapshot.documents.mapNotNull { doc -> runCatching {
                    Destination(doc.id,doc.getString("name").orEmpty(),doc.getString("region").orEmpty(),doc.getString("category").orEmpty(),
                        doc.getString("description").orEmpty(),(doc.get("highlights") as List<*>).map { it as String },
                        doc.getString("tip").orEmpty(),doc.getString("source").orEmpty(),doc.getLong("art")!!.toInt(),
                        doc.getString("status").orEmpty(),doc.getLong("revision")!!).also { TravelRules.destination(it) }
                }.getOrNull() }.sortedBy { it.name }
                mutable.value = mutable.value.copy(destinations=places,catalogLoading=false,catalogCached=snapshot.metadata.isFromCache,
                    catalogError=if(places.size != snapshot.size()) "Sebagian data katalog tidak valid. Hubungi pengelola." else null)
            }
        }
    }
    suspend fun saveDestination(destination: Destination) {
        uid()
        check(mutable.value.isAdmin) { "Hanya Admin yang dapat mengelola destinasi." }
        TravelRules.destination(destination)
        val ref = db!!.collection("destinations").document(destination.id.ifEmpty { UUID.randomUUID().toString() })
        db.runTransaction { tx ->
            val current = tx.get(ref)
            if (destination.id.isNotEmpty()) {
                check(current.exists() && current.getLong("revision") == destination.revision) { "Destinasi telah berubah. Muat ulang sebelum menyimpan." }
                check(current.getString("status") == "draft" || destination.status != "draft") { "Destinasi terbit hanya dapat diterbitkan atau diarsipkan." }
            }
            tx.set(ref,mapOf("name" to destination.name.trim(),"region" to destination.region.trim(),"category" to destination.category,
                "description" to destination.description.trim(),"highlights" to destination.highlights.map { it.trim() },"tip" to destination.tip.trim(),
                "source" to destination.source.trim(),"art" to destination.art,"status" to destination.status,
                "revision" to destination.revision+1,"updatedAt" to FieldValue.serverTimestamp()))
            null
        }.await()
    }
    suspend fun deleteDraft(destination: Destination) {
        uid(); check(mutable.value.isAdmin) { "Hanya Admin yang dapat menghapus draf." }
        val ref = db!!.collection("destinations").document(destination.id)
        db.runTransaction { tx ->
            val current=tx.get(ref)
            check(current.getString("status")=="draft" && current.getLong("revision")==destination.revision) { "Hanya draf yang belum berubah dapat dihapus." }
            tx.delete(ref); null
        }.await()
    }
    private fun uid(): String {
        check(firebase != null) { "Layanan akun belum dikonfigurasi. Jelajah destinasi tetap tersedia." }
        return checkNotNull(auth?.currentUser?.uid) { "Masuk terlebih dahulu untuk menyimpan perjalanan." }
    }
    suspend fun signIn(email: String, password: String) {
        check(auth != null) { "Layanan akun belum dikonfigurasi." }
        require(TravelRules.email(email)) { "Masukkan email yang valid." }
        require(password.isNotEmpty()) { "Masukkan kata sandi." }
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }
    suspend fun signUp(email: String, password: String, confirmation: String) {
        check(auth != null) { "Layanan akun belum dikonfigurasi." }
        require(TravelRules.email(email)) { "Masukkan email yang valid." }
        require(TravelRules.password(password)) { "Kata sandi harus 8–128 karakter." }
        require(password == confirmation) { "Konfirmasi kata sandi tidak sama." }
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
    }
    suspend fun reset(email: String) {
        check(auth != null) { "Layanan akun belum dikonfigurasi." }
        require(TravelRules.email(email)) { "Masukkan email yang valid." }
        auth.sendPasswordResetEmail(email.trim()).await()
    }
    fun signOut() { favoriteListener?.remove(); tripListener?.remove(); auth?.signOut(); refresh() }
    suspend fun favorite(destination: Destination, saved: Boolean) {
        val user = uid()
        if (!saved) check(mutable.value.destinations.any { it.id==destination.id && it.status=="published" }) { "Destinasi ini tidak tersedia untuk disimpan." }
        val ref = db!!.collection("users").document(user).collection("favorites").document(destination.id)
        if (saved) ref.delete().await() else ref.set(mapOf("destinationId" to destination.id, "createdAt" to FieldValue.serverTimestamp())).await()
    }
    suspend fun saveTrip(trip: Trip) {
        TravelRules.trip(trip,mutable.value.destinations.filter { it.status!="draft" }.map { it.id }.toSet())
        val user = uid()
        val ref = db!!.collection("users").document(user).collection("trips").document(trip.id.ifEmpty { UUID.randomUUID().toString() })
        db.runTransaction { tx ->
            val current = tx.get(ref)
            if (trip.id.isNotEmpty()) {
                check(current.exists()) { "Perjalanan sudah dihapus. Muat ulang daftar." }
                check(current.getLong("revision") == trip.revision) { "Perjalanan berubah di perangkat lain. Muat ulang lalu coba lagi." }
            }
            tx.set(ref, mapOf("title" to trip.title.trim(), "startDate" to trip.startDate, "endDate" to trip.endDate,
                "note" to trip.note.trim(), "revision" to (trip.revision + 1), "updatedAt" to FieldValue.serverTimestamp(),
                "stops" to trip.stops.map { mapOf("destinationId" to it.destinationId, "date" to it.date, "note" to it.note) }))
            null
        }.await()
    }
    suspend fun deleteTrip(trip: Trip) {
        val user = uid()
        val ref = db!!.collection("users").document(user).collection("trips").document(trip.id)
        db.runTransaction { tx ->
            val current = tx.get(ref)
            check(current.getLong("revision") == trip.revision) { "Perjalanan berubah. Muat ulang sebelum menghapus." }
            tx.delete(ref); null
        }.await()
    }
}
