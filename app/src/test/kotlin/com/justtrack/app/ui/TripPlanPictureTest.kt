package com.justtrack.app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.TicketKind
import com.justtrack.app.domain.TripTimeline
import com.justtrack.app.ui.tickets.PlanLook
import com.justtrack.app.ui.tickets.TripPlanShare
import com.justtrack.app.ui.tickets.planLook
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The day by day plan as it's shared: it draws, and booking numbers stay on the phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TripPlanPictureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `draws the plan and keeps references out of it`() {
        val d = LocalDate.of(2026, 12, 24).toEpochDay()
        val tickets = listOf(
            Ticket(1, TicketKind.FLIGHT, "IndiGo 6E 2134", fromCode = "BLR", toCode = "DEL", to = "New Delhi", startDay = d, startMinute = 370, endDay = d, endMinute = 540, ref = "SECRET1", seat = "14C"),
            Ticket(2, TicketKind.BUS, "zingbus plus", from = "Delhi", to = "Manali", startDay = d, startMinute = 1275, endDay = d + 1, endMinute = 555, ref = "SECRET2", seat = "36, 35"),
            Ticket(3, TicketKind.STAY, "Zostel Old Manali and the long way round", startDay = d + 1, startMinute = 780, endDay = d + 4, endMinute = 600, ref = "SECRET3"),
            Ticket(4, TicketKind.OTHER, "Paragliding", startDay = d + 2, startMinute = 660),
        )
        val days = TripTimeline.of(tickets)
        assertFalse(TripPlanShare.text("Himachal", days).contains("SECRET"))
        lateinit var look: PlanLook
        compose.setContent { look = planLook("Himachal", "") }
        compose.waitForIdle()
        val picture = TripPlanShare.image(ApplicationProvider.getApplicationContext<Application>(), "Himachal", days, tickets, look)
        assertTrue(picture.height > picture.width)
        System.getenv("SCREENSHOT_DIR")?.let { dir -> File(dir, "plan.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
