package ytslim.ui

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Test

class PageErrorTest {
    @Test
    fun nestedNetworkFailuresHaveSpecificMessages() {
        assertEquals(PageError.TIMEOUT, IOException(SocketTimeoutException()).pageError())
        assertEquals(PageError.NETWORK, IllegalStateException(UnknownHostException()).pageError())
        assertEquals(PageError.NETWORK, ConnectException().pageError(PageError.SIGN_IN))
    }

    @Test
    fun unexpectedMessagesAreNotExposedAsPageText() {
        val error = IllegalArgumentException("technical detail")
        assertEquals(PageError.UNAVAILABLE, error.pageError())
        assertEquals(PageError.SIGN_IN, error.pageError(PageError.SIGN_IN))
    }
}
