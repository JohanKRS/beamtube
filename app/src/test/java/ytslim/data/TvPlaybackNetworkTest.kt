package ytslim.data

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
class TvPlaybackNetworkTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val service get() = checkNotNull(app.getSystemService(ConnectivityManager::class.java))

    @Before
    fun tv() {
        TvPlaybackNetwork.init(app, isTv = true)
    }

    @After
    fun reset() {
        TvPlaybackNetwork.init(app, isTv = false)
    }

    private fun link(vararg capabilities: Int) {
        val network = checkNotNull(service.activeNetwork)
        val caps = ShadowNetworkCapabilities.newInstance()
        val change = shadowOf(caps)
        change.addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
        for (capability in capabilities) change.addCapability(capability)
        shadowOf(service).setNetworkCapabilities(network, caps)
    }

    @Test
    fun aConnectedCableIsNotEnoughAndTheNextCheckSeesRecovery() = runBlocking {
        link(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        assertFalse(TvPlaybackNetwork.canPrepare())
        link(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        assertTrue(TvPlaybackNetwork.canPrepare())
        link(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        assertFalse(TvPlaybackNetwork.canPrepare())
    }

    @Test
    @Config(sdk = [23])
    fun theSameCheckWorksOnAndroidSix() = aConnectedCableIsNotEnoughAndTheNextCheckSeesRecovery()

    @Test
    fun aLocalNetworkCannotPreparePlayback() = runBlocking {
        link()
        assertFalse(TvPlaybackNetwork.canPrepare())
    }

    @Test
    fun withoutAnActiveNetworkOnlyTvSkipsPreparation() = runBlocking {
        shadowOf(service).clearAllNetworks()
        assertFalse(TvPlaybackNetwork.canPrepare())
        TvPlaybackNetwork.init(app, isTv = false)
        assertTrue(TvPlaybackNetwork.canPrepare())
    }
}
