package dev.pocketdev

import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class M10PerformanceBaselineTest {

    @Test
    fun recordLaunchMemoryAndStorageBaseline() {
        val launchStart = SystemClock.elapsedRealtime()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val launchMs = SystemClock.elapsedRealtime() - launchStart

            val memoryInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memoryInfo)

            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val storageBytes = listOf(
                context.filesDir,
                context.cacheDir,
                context.noBackupFilesDir,
            ).sumOf(::directorySize)

            Log.i(
                TAG,
                "M10_START_META api=${Build.VERSION.SDK_INT} " +
                    "launchMs=$launchMs note=instrumentation-launch-to-resumed emulator-only",
            )
            Log.i(TAG, "M10_MEM_META api=${Build.VERSION.SDK_INT} pssKb=${memoryInfo.totalPss} emulator-only")
            Log.i(TAG, "M10_STORAGE_META api=${Build.VERSION.SDK_INT} bytes=$storageBytes app-private-only")

            assertTrue(launchMs >= 0)
            assertTrue(memoryInfo.totalPss > 0)
            assertTrue(storageBytes >= 0)
            scenario.onActivity { activity -> assertFalse(activity.isFinishing) }
        }
    }

    private fun directorySize(file: File): Long {
        if (!file.exists()) return 0
        return file.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    private companion object {
        const val TAG = "M10_BENCH"
    }
}
