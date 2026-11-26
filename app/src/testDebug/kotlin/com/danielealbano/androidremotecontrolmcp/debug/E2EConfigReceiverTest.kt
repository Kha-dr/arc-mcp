package com.danielealbano.androidremotecontrolmcp.debug

import android.content.Context
import android.content.Intent
import android.net.InetAddresses
import android.util.Log
import com.danielealbano.androidremotecontrolmcp.data.model.BindingAddress
import com.danielealbano.androidremotecontrolmcp.data.model.ServerConfig
import com.danielealbano.androidremotecontrolmcp.data.model.TunnelProviderType
import com.danielealbano.androidremotecontrolmcp.data.repository.SettingsRepository
import com.danielealbano.androidremotecontrolmcp.services.mcp.McpServerService
import com.danielealbano.androidremotecontrolmcp.services.shell.ShellAdbConfigApplier
import com.danielealbano.androidremotecontrolmcp.services.storage.StorageLocationProvider
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("E2EConfigReceiver")
class E2EConfigReceiverTest {
    private lateinit var mockContext: Context
    private lateinit var mockSettingsRepository: SettingsRepository
    private lateinit var mockStorageLocationProvider: StorageLocationProvider
    private lateinit var receiver: E2EConfigReceiver

    @BeforeEach
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.d(any(), any()) } returns 0
        every { Log.i(any(), any()) } returns 0
        every { Log.w(any<String>(), any<String>()) } returns 0
        every { Log.e(any(), any()) } returns 0
        every { Log.e(any(), any(), any()) } returns 0

        mockContext = mockk(relaxed = true)
        mockSettingsRepository = mockk(relaxed = true)
        mockStorageLocationProvider = mockk(relaxed = true)

        receiver = E2EConfigReceiver()
        receiver.settingsRepository = mockSettingsRepository
        receiver.storageLocationProvider = mockStorageLocationProvider

        // Bypass Hilt injection by marking the receiver as already injected.
        // The Hilt-generated base class has a volatile boolean `injected` field
        // that gates the inject(context) call in onReceive(). Setting it to true
        // prevents the Hilt injection from running, so our manually-set mocks are used.
        val hiltBaseClass = checkNotNull(receiver.javaClass.superclass) { "E2EConfigReceiver has no Hilt base class" }
        val injectedField = hiltBaseClass.getDeclaredField("injected")
        injectedField.isAccessible = true
        injectedField.setBoolean(receiver, true)
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    /** A relaxed configure intent: every string extra is `""` (absent) unless stubbed, every flag absent. */
    private fun configureIntent(): Intent =
        mockk<Intent>(relaxed = true).also {
            every { it.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { it.getIntExtra(any(), any()) } returns -1
        }

    private fun actionIntent(action: String): Intent {
        val intent = mockk<Intent>(relaxed = true)
        every { intent.action } returns action
        return intent
    }

    @Test
    fun `ACTION_E2E_CONFIGURE constant is defined`() {
        assertEquals(
            "com.danielealbano.androidremotecontrolmcp.debug.E2E_CONFIGURE",
            E2EConfigReceiver.ACTION_E2E_CONFIGURE,
        )
    }

    @Test
    fun `ACTION_E2E_START_SERVER constant is defined`() {
        assertEquals(
            "com.danielealbano.androidremotecontrolmcp.debug.E2E_START_SERVER",
            E2EConfigReceiver.ACTION_E2E_START_SERVER,
        )
    }

    @Test
    fun `handleConfigure updates bearer token`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns "test-token-abc"
            every { intent.getStringExtra("binding_address") } returns null
            every { intent.getIntExtra("port", -1) } returns -1
            every { intent.hasExtra("auto_start_on_boot") } returns false
            every { intent.getStringExtra("storage_location_id") } returns null

            coEvery { mockSettingsRepository.updateBearerToken("test-token-abc") } just Runs

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockSettingsRepository.updateBearerToken("test-token-abc") }
        }

    @Test
    fun `handleConfigure updates binding address to NETWORK`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns null
            every { intent.getStringExtra("binding_address") } returns "0.0.0.0"
            every { intent.getIntExtra("port", -1) } returns -1
            every { intent.hasExtra("auto_start_on_boot") } returns false
            every { intent.getStringExtra("storage_location_id") } returns null

            coEvery { mockSettingsRepository.updateBindingAddress(BindingAddress.NETWORK) } just Runs

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockSettingsRepository.updateBindingAddress(BindingAddress.NETWORK) }
        }

    @Test
    fun `handleConfigure updates port`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns null
            every { intent.getStringExtra("binding_address") } returns null
            every { intent.getIntExtra("port", -1) } returns 9090
            every { intent.hasExtra("auto_start_on_boot") } returns false
            every { intent.getStringExtra("storage_location_id") } returns null

            coEvery { mockSettingsRepository.updatePort(9090) } just Runs

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockSettingsRepository.updatePort(9090) }
        }

    @Test
    fun `handleConfigure updates auto start on boot`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns null
            every { intent.getStringExtra("binding_address") } returns null
            every { intent.getIntExtra("port", -1) } returns -1
            every { intent.hasExtra("auto_start_on_boot") } returns true
            every { intent.getBooleanExtra("auto_start_on_boot", false) } returns true
            every { intent.getStringExtra("storage_location_id") } returns null

            coEvery { mockSettingsRepository.updateAutoStartOnBoot(true) } just Runs

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockSettingsRepository.updateAutoStartOnBoot(true) }
        }

    @Test
    fun `handleConfigure updates hide from recents`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns null
            every { intent.getStringExtra("binding_address") } returns null
            every { intent.getIntExtra("port", -1) } returns -1
            every { intent.hasExtra("auto_start_on_boot") } returns false
            every { intent.hasExtra("hide_from_recents") } returns true
            every { intent.getBooleanExtra("hide_from_recents", false) } returns true
            every { intent.getStringExtra("storage_location_id") } returns null

            coEvery { mockSettingsRepository.updateHideFromRecents(true) } just Runs

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockSettingsRepository.updateHideFromRecents(true) }
        }

    @Test
    fun `handleConfigure updates storage location write permission`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns null
            every { intent.getStringExtra("binding_address") } returns null
            every { intent.getIntExtra("port", -1) } returns -1
            every { intent.hasExtra("auto_start_on_boot") } returns false
            every { intent.getStringExtra("storage_location_id") } returns "builtin:downloads"
            every { intent.hasExtra("storage_allow_write") } returns true
            every { intent.getBooleanExtra("storage_allow_write", false) } returns true
            every { intent.hasExtra("storage_allow_delete") } returns false

            coEvery { mockStorageLocationProvider.isLocationAuthorized("builtin:downloads") } returns true
            coEvery { mockStorageLocationProvider.updateLocationAllowWrite("builtin:downloads", true) } just Runs

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockStorageLocationProvider.updateLocationAllowWrite("builtin:downloads", true) }
        }

    @Test
    fun `handleConfigure updates storage location delete permission`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns null
            every { intent.getStringExtra("binding_address") } returns null
            every { intent.getIntExtra("port", -1) } returns -1
            every { intent.hasExtra("auto_start_on_boot") } returns false
            every { intent.getStringExtra("storage_location_id") } returns "builtin:downloads"
            every { intent.hasExtra("storage_allow_write") } returns false
            every { intent.hasExtra("storage_allow_delete") } returns true
            every { intent.getBooleanExtra("storage_allow_delete", false) } returns true

            coEvery { mockStorageLocationProvider.isLocationAuthorized("builtin:downloads") } returns true
            coEvery { mockStorageLocationProvider.updateLocationAllowDelete("builtin:downloads", true) } just Runs

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockStorageLocationProvider.updateLocationAllowDelete("builtin:downloads", true) }
        }

    @Test
    fun `handleConfigure skips unknown storage location`() =
        runTest {
            val intent = mockk<Intent>(relaxed = true)
            every { intent.action } returns E2EConfigReceiver.ACTION_E2E_CONFIGURE
            every { intent.getStringExtra("bearer_token") } returns null
            every { intent.getStringExtra("binding_address") } returns null
            every { intent.getIntExtra("port", -1) } returns -1
            every { intent.hasExtra("auto_start_on_boot") } returns false
            every { intent.getStringExtra("storage_location_id") } returns "unknown:location"
            every { intent.hasExtra("storage_allow_write") } returns true
            every { intent.getBooleanExtra("storage_allow_write", false) } returns true

            coEvery { mockStorageLocationProvider.isLocationAuthorized("unknown:location") } returns false

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify(exactly = 0) { mockStorageLocationProvider.updateLocationAllowWrite(any(), any()) }
        }

    @Test
    fun `handleConfigure runs the migration before any write`() {
        val intent = configureIntent()
        every { intent.getStringExtra("bearer_token") } returns "t"

        receiver.onReceive(mockContext, intent)

        coVerify(timeout = VERIFY_TIMEOUT_MS) { mockSettingsRepository.updateBearerToken("t") }
        coVerifyOrder {
            mockSettingsRepository.ensureAuthModelMigrated()
            mockSettingsRepository.updateBearerToken("t")
        }
    }

    @Test
    fun `handleConfigure binds to another IP literal as the specific IP`() {
        mockkStatic(InetAddresses::class)
        every { InetAddresses.isNumericAddress("192.168.1.20") } returns true
        val intent = configureIntent()
        every { intent.getStringExtra("binding_address") } returns "192.168.1.20"

        receiver.onReceive(mockContext, intent)

        coVerify(timeout = VERIFY_TIMEOUT_MS) { mockSettingsRepository.updateBindingAddress(BindingAddress.SPECIFIC) }
        coVerify(exactly = 1) { mockSettingsRepository.updateSpecificBindAddress("192.168.1.20") }
    }

    @Test
    fun `handleConfigure keeps a zone index on the specific IP, for the start to refuse`() {
        mockkStatic(InetAddresses::class)
        every { InetAddresses.isNumericAddress("2001:db8::20") } returns true
        val intent = configureIntent()
        every { intent.getStringExtra("binding_address") } returns "2001:db8::20%wlan0"

        receiver.onReceive(mockContext, intent)

        coVerify(timeout = VERIFY_TIMEOUT_MS) { mockSettingsRepository.updateBindingAddress(BindingAddress.SPECIFIC) }
        coVerify(exactly = 1) { mockSettingsRepository.updateSpecificBindAddress("2001:db8::20%wlan0") }
    }

    @Test
    fun `handleConfigure ignores a binding address that is not an IP literal`() {
        mockkStatic(InetAddresses::class)
        every { InetAddresses.isNumericAddress(any()) } returns false
        val intent = configureIntent()
        every { intent.getStringExtra("binding_address") } returns "phone.local"
        every { intent.hasExtra("tunnel_enabled") } returns true
        every { intent.getBooleanExtra("tunnel_enabled", false) } returns true

        receiver.onReceive(mockContext, intent)

        // The configuration as a whole is still applied
        coVerify(timeout = VERIFY_TIMEOUT_MS) { mockSettingsRepository.updateTunnelEnabled(true) }
        coVerify(exactly = 0) { mockSettingsRepository.updateBindingAddress(any()) }
        coVerify(exactly = 0) { mockSettingsRepository.updateSpecificBindAddress(any()) }
    }

    @Test
    fun `handleConfigure updates the tunnel local port`() {
        val intent = configureIntent()
        every { intent.getIntExtra("tunnel_local_port", -1) } returns 49200

        receiver.onReceive(mockContext, intent)

        coVerify(timeout = VERIFY_TIMEOUT_MS) { mockSettingsRepository.updateTunnelLocalPort(49200) }
    }

    @Test
    fun `handleConfigure applies the tunnel settings`() {
        val intent = configureIntent()
        every { intent.hasExtra("tunnel_enabled") } returns true
        every { intent.getBooleanExtra("tunnel_enabled", false) } returns true
        every { intent.getStringExtra("tunnel_provider") } returns TunnelProviderType.CLOUDFLARE.adbValue

        receiver.onReceive(mockContext, intent)

        coVerify(timeout = VERIFY_TIMEOUT_MS) { mockSettingsRepository.updateTunnelEnabled(true) }
        coVerify(exactly = 1) { mockSettingsRepository.updateTunnelProvider(TunnelProviderType.CLOUDFLARE) }
    }

    @Test
    fun `handleConfigure updates block local network downloads`() {
        val intent = configureIntent()
        every { intent.hasExtra("block_local_network_downloads") } returns true
        every { intent.getBooleanExtra("block_local_network_downloads", false) } returns true

        receiver.onReceive(mockContext, intent)

        coVerify(timeout = VERIFY_TIMEOUT_MS) { mockSettingsRepository.updateBlockLocalNetworkDownloads(true) }
    }

    @Test
    fun `handleConfigure leaves block local network downloads untouched when absent`() {
        val intent = configureIntent()

        receiver.onReceive(mockContext, intent)
        verify(timeout = VERIFY_TIMEOUT_MS) { Log.i(any(), CONFIGURE_DONE) }

        coVerify(exactly = 0) { mockSettingsRepository.updateBlockLocalNetworkDownloads(any()) }
    }

    @Test
    fun `handleConfigure ignores an unknown provider`() {
        val intent = configureIntent()
        every { intent.getStringExtra("tunnel_provider") } returns "nope"

        receiver.onReceive(mockContext, intent)
        verify(timeout = VERIFY_TIMEOUT_MS) { Log.i(any(), CONFIGURE_DONE) }

        coVerify(exactly = 0) { mockSettingsRepository.updateTunnelProvider(any()) }
    }

    @Test
    fun `stop server sends ACTION_STOP`() {
        mockkConstructor(Intent::class)
        every { anyConstructed<Intent>().setAction(any()) } answers { self as Intent }

        receiver.onReceive(mockContext, actionIntent(E2EConfigReceiver.ACTION_E2E_STOP_SERVER))

        verify(exactly = 1) { anyConstructed<Intent>().setAction(McpServerService.ACTION_STOP) }
        verify(exactly = 1) { mockContext.startForegroundService(any()) }
    }

    @Test
    fun `handleConfigure applies shell_elevation_enabled`() =
        runTest {
            val intent = configureIntent()
            every { intent.hasExtra(ShellAdbConfigApplier.EXTRA_ELEVATION_ENABLED) } returns true
            every { intent.getBooleanExtra(ShellAdbConfigApplier.EXTRA_ELEVATION_ENABLED, false) } returns true

            receiver.onReceive(mockContext, intent)
            Thread.sleep(COROUTINE_WAIT_MS)

            coVerify { mockSettingsRepository.updateShellElevationEnabled(true) }
        }

    companion object {
        private const val COROUTINE_WAIT_MS = 200L
        private const val VERIFY_TIMEOUT_MS = 5_000L
        private const val CONFIGURE_DONE = "E2E configuration applied successfully"
    }
}
