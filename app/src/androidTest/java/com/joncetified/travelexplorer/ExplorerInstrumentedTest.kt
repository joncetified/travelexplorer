package com.joncetified.travelexplorer

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import org.hamcrest.Matchers.startsWith
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExplorerInstrumentedTest {
    @Test fun searchAndDestinationDetailWork() {
        val cloud = ApplicationProvider.getApplicationContext<TravelApplication>().cloud
        runBlocking { withTimeout(15000) { cloud.state.first { !it.catalogLoading && it.destinations.any { d->d.id=="borobudur" } } } }
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withHint("Cari destinasi atau wilayah")).perform(typeText("Borobudur"),closeSoftKeyboard())
            onView(withText("Candi Borobudur")).check(matches(isDisplayed())).perform(click())
            onView(withText("Sebelum berangkat")).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withText("Buka lokasi di peta")).perform(scrollTo()).check(matches(isDisplayed()))
        }
    }
    @Test fun firebaseAccountFavoriteTripAndAccountIsolation() = runBlocking {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS)
        val cloud = ApplicationProvider.getApplicationContext<TravelApplication>().cloud
        val email = "traveler-${System.nanoTime()}@example.test"
        val password = "Travel2026!"
        cloud.signOut()
        cloud.signUp(email,password,password)
        withTimeout(15000) { cloud.state.first { it.user?.email==email && !it.loading && !it.catalogLoading } }
        cloud.favorite(Catalog.all.first(),false)
        withTimeout(15000) { cloud.state.first { "raja-ampat" in it.favorites && !it.pendingFavorites } }
        cloud.saveTrip(Trip(title="Jelajah uji emulator",startDate="2026-11-14",endDate="2026-11-16",stops=listOf(Stop("raja-ampat","2026-11-15","Catatan uji"))))
        val trip=withTimeout(15000) { cloud.state.first { it.trips.size==1 && !it.pendingTrips } }.trips.single()
        assertEquals("Catatan uji",trip.stops.single().note)
        cloud.signOut()
        assertTrue(cloud.state.value.favorites.isEmpty());assertTrue(cloud.state.value.trips.isEmpty())
        val otherEmail = "other-${System.nanoTime()}@example.test"
        cloud.signUp(otherEmail,password,password)
        withTimeout(15000) { cloud.state.first { it.user?.email==otherEmail && !it.loading } }
        assertTrue(cloud.state.value.favorites.isEmpty())
        assertTrue(cloud.state.value.trips.isEmpty())
        cloud.signOut()
        cloud.signIn(email,password)
        withTimeout(15000) { cloud.state.first { it.trips.size==1 && it.favorites.size==1 && !it.catalogLoading } }
        cloud.saveTrip(trip.copy(title="Perjalanan diperbarui"))
        val updated=withTimeout(15000) { cloud.state.first { it.trips.singleOrNull()?.revision==2L } }.trips.single()
        assertEquals("Perjalanan diperbarui",updated.title)
        var staleRejected=false
        try { cloud.saveTrip(trip.copy(title="Konflik lama")) } catch (_: Exception) { staleRejected=true }
        assertTrue(staleRejected)
        cloud.deleteTrip(updated)
        cloud.favorite(Catalog.all.first(),true)
        withTimeout(15000) { cloud.state.first { it.trips.isEmpty() && it.favorites.isEmpty() } }
        cloud.signOut()
    }

    @Test fun backFromPlaceKeepsTripAndDeletedPickerChoiceDoesNotCrash(): Unit = runBlocking {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS)
        val cloud = ApplicationProvider.getApplicationContext<TravelApplication>().cloud
        cloud.signOut()
        val email="navigation-${System.nanoTime()}@example.test"
        cloud.signUp(email,"Travel2026!","Travel2026!")
        withTimeout(15000) { cloud.state.first { it.user?.email==email && !it.loading && !it.catalogLoading } }
        cloud.saveTrip(Trip(title="Navigasi perjalanan",startDate="2026-11-14",endDate="2026-11-16",stops=listOf(Stop("bromo","2026-11-15"))))
        val trip=withTimeout(15000) { cloud.state.first { it.trips.size==1 && !it.pendingTrips } }.trips.single()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                onView(withId(R.id.nav_trips)).perform(click())
                onView(withText("Lihat itinerary")).perform(scrollTo(),click())
                onView(withText("Peta & detail")).perform(scrollTo(),click())
                pressBack()
                onView(withText("Edit perjalanan")).perform(scrollTo()).check(matches(isDisplayed()))
                onView(withText("Peta & detail")).perform(scrollTo(),click())
                onView(withText("+ Tambahkan ke perjalanan")).perform(scrollTo(),click())
                cloud.deleteTrip(trip)
                withTimeout(15000) { cloud.state.first { it.trips.isEmpty() && !it.pendingTrips } }
                onView(withText(startsWith("Navigasi perjalanan\n"))).perform(click())
                onView(withText("+ Tambahkan ke perjalanan")).check(matches(isDisplayed()))
            }
        } finally { cloud.signOut() }
    }

    @Test fun adminCanCreateDestinationUsingForm(): Unit = runBlocking {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS)
        val cloud=ApplicationProvider.getApplicationContext<TravelApplication>().cloud
        cloud.signOut()
        cloud.signIn("admin-emulator@example.test","EmulatorOnly2026!")
        withTimeout(15000) { cloud.state.first { it.isAdmin && !it.catalogLoading } }
        val name="Form admin ${System.nanoTime()}"
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                onView(withId(R.id.nav_account)).perform(click())
                onView(withText("Kelola destinasi")).perform(scrollTo(),click())
                onView(withText("+ Buat destinasi")).perform(click())
                onView(withHint("Nama destinasi")).perform(scrollTo(),replaceText(name),closeSoftKeyboard())
                onView(withHint("Wilayah")).perform(scrollTo(),replaceText("Jawa Tengah"),closeSoftKeyboard())
                onView(withHint("Deskripsi (20–3000 karakter)")).perform(scrollTo(),replaceText("Deskripsi destinasi untuk pengujian formulir Admin."),closeSoftKeyboard())
                onView(withHint("Daya tarik (1–3 baris)")).perform(scrollTo(),replaceText("Panorama alam"),closeSoftKeyboard())
                onView(withHint("Tips sebelum berangkat")).perform(scrollTo(),replaceText("Periksa informasi pengelola sebelum berangkat."),closeSoftKeyboard())
                onView(withHint("URL sumber resmi (https://)")).perform(scrollTo(),replaceText("https://www.indonesia.travel/"),closeSoftKeyboard())
                onView(withText("Simpan")).perform(click())
                val saved=withTimeout(15000) { cloud.state.first { it.destinations.any { d->d.name==name } } }.destinations.first { it.name==name }
                assertEquals("draft",saved.status)
                assertEquals("Jawa Tengah",saved.region)
                assertEquals(1L,saved.revision)
            }
        } finally {
            cloud.state.value.destinations.find { it.name==name && it.status=="draft" }?.let { cloud.deleteDraft(it) }
            cloud.signOut()
        }
    }

    @Test fun adminPanelAndCatalogLifecycle(): Unit = runBlocking {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS)
        val cloud=ApplicationProvider.getApplicationContext<TravelApplication>().cloud
        cloud.signOut()
        cloud.signIn("admin-emulator@example.test","EmulatorOnly2026!")
        withTimeout(15000) { cloud.state.first { it.isAdmin && !it.catalogLoading } }
        val name="Destinasi uji ${System.nanoTime()}"
        cloud.saveDestination(Catalog.all.first().copy(id="",name=name,status="draft",revision=0))
        val draft=withTimeout(15000) { cloud.state.first { it.destinations.any { d->d.name==name } } }.destinations.first { it.name==name }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                onView(withId(R.id.nav_account)).perform(click())
                onView(withText("Role: Admin")).check(matches(isDisplayed()))
                onView(withText("Kelola destinasi")).perform(scrollTo(),click())
                onView(withText("+ Buat destinasi")).check(matches(isDisplayed()))
            }
            cloud.saveDestination(draft.copy(status="published"))
            val published=withTimeout(15000) { cloud.state.first { it.destinations.any { d->d.id==draft.id && d.revision==2L } } }.destinations.first { it.id==draft.id }
            cloud.saveDestination(published.copy(status="archived"))
            withTimeout(15000) { cloud.state.first { it.destinations.any { d->d.id==draft.id && d.status=="archived" } } }
            cloud.signOut()
            withTimeout(15000) { cloud.state.first { !it.catalogLoading && !it.isAdmin } }
            assertFalse(cloud.state.value.destinations.any { it.status=="draft" })
            var denied=false
            try { cloud.saveDestination(draft) } catch (_: Exception) { denied=true }
            assertTrue(denied)
        } finally { cloud.signOut() }
    }
}
