package com.joncetified.travelexplorer

import org.junit.Assert.*
import org.junit.Test

class CloudStatusTest {
    @Test fun waitsForBothCollections() {
        assertTrue(CloudState(true).withCollectionStatus(CollectionStatus(true,false),CollectionStatus()).loading)
    }
    @Test fun oneServerSnapshotDoesNotHideOtherCachedCollection() {
        val state = CloudState(true).withCollectionStatus(CollectionStatus(true,true),CollectionStatus(true,false))
        assertTrue(state.cached)
        assertFalse(state.loading)
    }
    @Test fun successInTripsDoesNotEraseFavoriteFailure() {
        val state = CloudState(true).withCollectionStatus(CollectionStatus(true,true,"Favorit gagal"),CollectionStatus(true,false))
        assertEquals("Favorit gagal",state.error)
    }
    @Test fun bothCollectionsRecoverWithoutStaleError() {
        val state = CloudState(true,error="Gagal").withCollectionStatus(CollectionStatus(true,false),CollectionStatus(true,false))
        assertNull(state.error)
        assertFalse(state.cached)
        assertFalse(state.loading)
    }
}
