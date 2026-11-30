package com.joncetified.travelexplorer

import org.junit.Assert.*
import org.junit.Test

class DestinationTest {
    @Test fun curatedDataIsValid() { Catalog.all.forEach { TravelRules.destination(it) } }
    @Test fun rejectsDangerousSource() { assertThrows(IllegalArgumentException::class.java) { TravelRules.destination(Catalog.all.first().copy(source="javascript:alert(1)")) } }
    @Test fun rejectsUnknownStatusAndOversizedHighlights() {
        assertThrows(IllegalArgumentException::class.java) { TravelRules.destination(Catalog.all.first().copy(status="admin")) }
        assertThrows(IllegalArgumentException::class.java) { TravelRules.destination(Catalog.all.first().copy(highlights=listOf("a","b","c","d"))) }
    }
    @Test fun acceptsDynamicallyManagedDestinationInTrip() {
        TravelRules.trip(Trip(title="Wisata baru",startDate="2026-11-15",endDate="2026-11-16",stops=listOf(Stop("managed-place","2026-11-15"))),setOf("managed-place"))
    }
}
