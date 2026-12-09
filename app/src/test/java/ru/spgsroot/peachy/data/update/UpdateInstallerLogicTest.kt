package ru.spgsroot.peachy.data.update

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateInstallerLogicTest {
    @Test
    fun cancelledInstallDoesNotSurfaceFailureError() {
        assertNull(mapInstallFailure(PackageInstaller.STATUS_FAILURE_ABORTED))
    }

    @Test
    fun conflictAndIncompatibleMapToIncompatible() {
        assertEquals(UpdateError.INCOMPATIBLE, mapInstallFailure(PackageInstaller.STATUS_FAILURE_CONFLICT))
        assertEquals(UpdateError.INCOMPATIBLE, mapInstallFailure(PackageInstaller.STATUS_FAILURE_INCOMPATIBLE))
    }

    @Test
    fun invalidAndStorageAndBlockedMapToSpecificErrors() {
        assertEquals(UpdateError.INVALID_APK, mapInstallFailure(PackageInstaller.STATUS_FAILURE_INVALID))
        assertEquals(UpdateError.DOWNLOAD_FAILED, mapInstallFailure(PackageInstaller.STATUS_FAILURE_STORAGE))
        assertEquals(UpdateError.INSTALL_UNAVAILABLE, mapInstallFailure(PackageInstaller.STATUS_FAILURE_BLOCKED))
        assertEquals(UpdateError.INSTALL_UNAVAILABLE, mapInstallFailure(PackageInstaller.STATUS_FAILURE))
    }

    @Test
    fun installBusPostsAndConsumesExpectedEventOnly() {
        UpdateInstallBus.clear()
        val first = UpdateInstallEvent.Failed(PackageInstaller.STATUS_FAILURE_INVALID, "bad", UpdateError.INVALID_APK)
        val second = UpdateInstallEvent.Succeeded

        UpdateInstallBus.post(first)
        assertEquals(first, UpdateInstallBus.event.value)

        // Consuming a stale event must not drop a newer one.
        UpdateInstallBus.post(second)
        UpdateInstallBus.consume(first)
        assertEquals(second, UpdateInstallBus.event.value)

        UpdateInstallBus.consume(second)
        assertNull(UpdateInstallBus.event.value)
    }
}
