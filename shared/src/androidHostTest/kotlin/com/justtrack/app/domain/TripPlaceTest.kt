package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TripPlaceTest {
    @Test
    fun `scenery follows the name then the notes`() {
        assertEquals(TripPlace.BEACH, TripPlace.of("Goa with the gang"))
        assertEquals(TripPlace.HILLS, TripPlace.of("Coorg weekend"))
        assertEquals(TripPlace.SNOW, TripPlace.of("Spiti"))
        assertEquals(TripPlace.CITY, TripPlace.of("New York"))
        assertEquals(TripPlace.DESERT, TripPlace.of("Asha's wedding", "In Jaipur"))
        assertEquals(TripPlace.CITY, TripPlace.of("Google offsite"))
        assertEquals(TripPlace.ROAD, TripPlace.of("The boys"))
    }
}
