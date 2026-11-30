package com.joncetified.travelexplorer

import org.junit.Assert.*
import org.junit.Test

class TravelRulesTest {
    private val trip = Trip(title="Jelajah Jawa",startDate="2026-11-14",endDate="2026-11-16")
    @Test fun validTripAcceptsMultipleDays() { TravelRules.trip(trip.copy(stops=listOf(Stop("borobudur","2026-11-14"),Stop("prambanan","2026-11-16")))) }
    @Test fun reversedDatesAreRejected() { assertThrows(IllegalArgumentException::class.java) { TravelRules.trip(trip.copy(endDate="2026-11-13")) } }
    @Test fun impossibleDateIsRejected() { assertThrows(IllegalArgumentException::class.java) { TravelRules.dates("2026-02-30","2026-03-01") } }
    @Test fun outOfRangeStopIsRejected() { assertThrows(IllegalArgumentException::class.java) { TravelRules.trip(trip.copy(stops=listOf(Stop("bromo","2026-11-17")))) } }
    @Test fun duplicatePlaceOnSameDayIsRejected() { assertThrows(IllegalArgumentException::class.java) { TravelRules.trip(trip.copy(stops=listOf(Stop("bromo","2026-11-14"),Stop("bromo","2026-11-14")))) } }
    @Test fun samePlaceOnDifferentDaysIsAllowed() { TravelRules.trip(trip.copy(stops=listOf(Stop("bromo","2026-11-14"),Stop("bromo","2026-11-15")))) }
    @Test fun unknownPlaceIsRejected() { assertThrows(IllegalArgumentException::class.java) { TravelRules.trip(trip.copy(stops=listOf(Stop("not-real","2026-11-14")))) } }
    @Test fun shorteningTripCannotStrandExistingStops() { assertThrows(IllegalArgumentException::class.java) { TravelRules.trip(trip.copy(endDate="2026-11-14",stops=listOf(Stop("bromo","2026-11-16")))) } }
    @Test fun searchMatchesRegionAndCategoryWithoutCaseSensitivity() { assertEquals("borobudur",Catalog.search("MAGELANG","Budaya").single().id);assertTrue(Catalog.search("MAGELANG","Bahari").isEmpty()) }
    @Test fun blankSearchReturnsAllAndUnknownSearchIsEmpty() { assertEquals(6,Catalog.search("  ","Semua").size);assertTrue(Catalog.search("zzzzzz","Semua").isEmpty()) }
    @Test fun catalogHasUniqueIdsAndHttpsSources() { assertEquals(Catalog.all.size,Catalog.all.map { it.id }.distinct().size);assertTrue(Catalog.all.all { it.source.startsWith("https://") }) }
    @Test fun accountValidationRejectsEmptyEmailAndShortPassword() { assertFalse(TravelRules.email("a b@c.com"));assertFalse(TravelRules.password("short"));assertTrue(TravelRules.email("traveler@example.com"));assertTrue(TravelRules.password("Travel2026!")) }
}
