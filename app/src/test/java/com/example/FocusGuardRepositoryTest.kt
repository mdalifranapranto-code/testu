package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.FocusGuardDatabase
import com.example.data.local.db.ManagedAppEntity
import com.example.data.local.db.SessionStatus
import com.example.data.local.prefs.FocusGuardPreferences
import com.example.data.repository.AccessDecision
import com.example.data.repository.FocusGuardRepository
import com.example.data.repository.PinVerificationResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FocusGuardRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: FocusGuardDatabase
    private lateinit var repository: FocusGuardRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FocusGuardDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = FocusGuardPreferences(context)
        repository = FocusGuardRepository(
            context = context,
            managedAppDao = database.managedAppDao(),
            appSessionDao = database.appSessionDao(),
            emergencyAccessLogDao = database.emergencyAccessLogDao(),
            preferences = prefs
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `session lifecycle enforces timer expiration, break, and emergency pin`() = runTest {
        val pkg = "com.social.demo"
        database.managedAppDao().upsert(
            ManagedAppEntity(
                packageName = pkg,
                appName = "Social Demo",
                isRestricted = true,
                isExcluded = false,
                isSystemEssential = false
            )
        )

        val t0 = 1_000_000L
        val initialDecision = repository.evaluateAppAccess(pkg, t0)
        assertTrue(initialDecision is AccessDecision.SelectDuration)

        // Start a 10-minute session
        val session = repository.startTimedSession(pkg, "Social Demo", 10, t0)
        assertEquals(SessionStatus.ACTIVE, session.status)

        val midDecision = repository.evaluateAppAccess(pkg, t0 + 5 * 60_000L)
        assertTrue(midDecision is AccessDecision.AllowActive)

        // Expire after 10 minutes -> triggers 5-minute mandatory break
        val expiredDecision = repository.evaluateAppAccess(pkg, t0 + 10 * 60_000L + 100L)
        assertTrue(expiredDecision is AccessDecision.BreakRequired)
        assertTrue((expiredDecision as AccessDecision.BreakRequired).expiredJustNow)

        // Attempting to reopen during break keeps it blocked
        val duringBreak = repository.evaluateAppAccess(pkg, t0 + 12 * 60_000L)
        assertTrue(duringBreak is AccessDecision.BreakRequired)

        // Configure Admin PIN and test wrong vs right PIN
        assertTrue(repository.setAdminPin("2580"))
        val badAttempt = repository.verifyPinAndGrantEmergencyAccess(
            packageName = pkg,
            appName = "Social Demo",
            pin = "1111",
            reason = "Test",
            now = t0 + 12 * 60_000L
        )
        assertTrue(badAttempt is PinVerificationResult.InvalidPin)

        val goodAttempt = repository.verifyPinAndGrantEmergencyAccess(
            packageName = pkg,
            appName = "Social Demo",
            pin = "2580",
            reason = "Urgent verification",
            now = t0 + 12 * 60_000L
        )
        assertTrue(goodAttempt is PinVerificationResult.Success)
        assertEquals(5, (goodAttempt as PinVerificationResult.Success).durationMinutes)

        val duringEmergency = repository.evaluateAppAccess(pkg, t0 + 14 * 60_000L)
        assertTrue(duringEmergency is AccessDecision.AllowEmergency)

        val logs = repository.emergencyLogsFlow.first()
        assertEquals(2, logs.size)
        assertTrue(logs.first().granted)
    }

    @Test
    fun `focusguard itself and system settings are never restricted`() = runTest {
        val selfDecision = repository.evaluateAppAccess(context.packageName)
        val settingsDecision = repository.evaluateAppAccess("com.android.settings")
        assertTrue(selfDecision is AccessDecision.Allow)
        assertTrue(settingsDecision is AccessDecision.Allow)
    }
}
