package ytslim.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpUtil
import androidx.media3.datasource.TransferListener
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException

/**
 * [HttpDataSource] do Media3 sobre o OkHttp 3 que o motor já traz (3.12). Nas TVs e celulares sem
 * HttpEngine (Android 11 e anteriores), substitui o HttpURLConnection padrão (HTTP/1.1) por HTTP/2
 * multiplexado com pool persistente de conexões entre áudio, vídeo, legenda e seeks.
 */
@OptIn(UnstableApi::class)
internal class OkHttp3DataSource private constructor(
    private val callFactory: Call.Factory,
    private val userAgent: String?,
    private val defaultRequestProperties: HttpDataSource.RequestProperties?,
) : BaseDataSource(/* isNetwork = */ true), HttpDataSource {

    private val requestProperties = HttpDataSource.RequestProperties()
    private var dataSpec: DataSpec? = null
    private var response: Response? = null
    private var responseByteStream: InputStream? = null
    private var opened = false
    private var bytesToRead = 0L
    private var bytesRead = 0L

    override fun getUri(): Uri? =
        response?.request()?.url()?.toString()?.let(Uri::parse) ?: dataSpec?.uri

    override fun getResponseCode(): Int = response?.code() ?: -1

    override fun getResponseHeaders(): Map<String, List<String>> =
        response?.headers()?.toMultimap() ?: emptyMap()

    override fun setRequestProperty(name: String, value: String) {
        requestProperties.set(name, value)
    }

    override fun clearRequestProperty(name: String) {
        requestProperties.remove(name)
    }

    override fun clearAllRequestProperties() {
        requestProperties.clear()
    }

    override fun open(dataSpec: DataSpec): Long {
        this.dataSpec = dataSpec
        bytesRead = 0L
        bytesToRead = 0L
        transferInitializing(dataSpec)

        val request = makeRequest(dataSpec)
        val res = try {
            callFactory.newCall(request).execute()
        } catch (e: IOException) {
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                dataSpec,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN,
            )
        }
        response = res
        val responseBody = res.body()
        responseByteStream = responseBody?.byteStream()
        val responseCode = res.code()

        if (!res.isSuccessful) {
            if (responseCode == 416) {
                val documentSize = HttpUtil.getDocumentSize(res.header("Content-Range"))
                if (dataSpec.position == documentSize) {
                    opened = true
                    transferStarted(dataSpec)
                    return if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else 0L
                }
            }
            val errorBody = runCatching { responseByteStream?.readBytes() }.getOrNull() ?: Util.EMPTY_BYTE_ARRAY
            val headers = res.headers().toMultimap()
            closeConnectionQuietly()
            val cause = if (responseCode == 416) {
                DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
            } else {
                null
            }
            throw HttpDataSource.InvalidResponseCodeException(
                responseCode,
                res.message(),
                cause,
                headers,
                dataSpec,
                errorBody,
            )
        }

        // Se o servidor ignorou o cabeçalho Range e respondeu 200, descarta até dataSpec.position.
        val bytesToSkip = if (responseCode == 200 && dataSpec.position != 0L) dataSpec.position else 0L
        bytesToRead = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length
        } else {
            val contentLength = responseBody?.contentLength() ?: -1L
            if (contentLength != -1L) contentLength - bytesToSkip else C.LENGTH_UNSET.toLong()
        }

        opened = true
        transferStarted(dataSpec)

        try {
            if (bytesToSkip > 0L) skipFully(bytesToSkip, dataSpec)
        } catch (e: HttpDataSource.HttpDataSourceException) {
            closeConnectionQuietly()
            throw e
        }

        return bytesToRead
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        var readLength = length
        if (bytesToRead != C.LENGTH_UNSET.toLong()) {
            val bytesRemaining = bytesToRead - bytesRead
            if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
            readLength = minOf(readLength.toLong(), bytesRemaining).toInt()
        }
        val stream = responseByteStream ?: return C.RESULT_END_OF_INPUT
        val read = try {
            stream.read(buffer, offset, readLength)
        } catch (e: IOException) {
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                checkNotNull(dataSpec),
                HttpDataSource.HttpDataSourceException.TYPE_READ,
            )
        }
        if (read == -1) return C.RESULT_END_OF_INPUT
        bytesRead += read
        bytesTransferred(read)
        return read
    }

    override fun close() {
        if (opened) {
            opened = false
            transferEnded()
            closeConnectionQuietly()
        } else {
            closeConnectionQuietly()
        }
    }

    private fun makeRequest(dataSpec: DataSpec): Request {
        val url = HttpUrl.parse(dataSpec.uri.toString())
            ?: throw HttpDataSource.HttpDataSourceException(
                "Malformed URL",
                dataSpec,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN,
            )
        val builder = Request.Builder().url(url)
        val headers = LinkedHashMap<String, String>()
        defaultRequestProperties?.snapshot?.let(headers::putAll)
        headers.putAll(requestProperties.snapshot)
        headers.putAll(dataSpec.httpRequestHeaders)
        for ((name, value) in headers) builder.header(name, value)

        HttpUtil.buildRangeRequestHeader(dataSpec.position, dataSpec.length)?.let { range ->
            builder.addHeader("Range", range)
        }
        if (userAgent != null && headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            builder.addHeader("User-Agent", userAgent)
        }
        if (!dataSpec.isFlagSet(DataSpec.FLAG_ALLOW_GZIP)) {
            builder.addHeader("Accept-Encoding", "identity")
        }

        val body = when {
            dataSpec.httpBody != null -> RequestBody.create(null, dataSpec.httpBody)
            dataSpec.httpMethod == DataSpec.HTTP_METHOD_POST -> RequestBody.create(null, Util.EMPTY_BYTE_ARRAY)
            else -> null
        }
        builder.method(dataSpec.httpMethodString, body)
        return builder.build()
    }

    private fun skipFully(bytesToSkip: Long, dataSpec: DataSpec) {
        val stream = responseByteStream ?: throw HttpDataSource.HttpDataSourceException(
            dataSpec,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            HttpDataSource.HttpDataSourceException.TYPE_OPEN,
        )
        val skipBuffer = ByteArray(4096)
        var remaining = bytesToSkip
        while (remaining > 0L) {
            if (Thread.currentThread().isInterrupted) {
                throw HttpDataSource.HttpDataSourceException(
                    InterruptedIOException(),
                    dataSpec,
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN,
                )
            }
            val toRead = minOf(remaining, skipBuffer.size.toLong()).toInt()
            val read = try {
                stream.read(skipBuffer, 0, toRead)
            } catch (e: IOException) {
                throw HttpDataSource.HttpDataSourceException.createForIOException(
                    e,
                    dataSpec,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN,
                )
            }
            if (read == -1) {
                throw HttpDataSource.HttpDataSourceException(
                    dataSpec,
                    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN,
                )
            }
            remaining -= read
            bytesTransferred(read)
        }
    }

    private fun closeConnectionQuietly() {
        runCatching { response?.close() }
        response = null
        responseByteStream = null
        dataSpec = null
    }

    class Factory(private val callFactory: Call.Factory) : HttpDataSource.Factory {
        private val defaultRequestProperties = HttpDataSource.RequestProperties()
        private var userAgent: String? = null
        private var transferListener: TransferListener? = null

        override fun setDefaultRequestProperties(defaultRequestProperties: MutableMap<String, String>): Factory {
            this.defaultRequestProperties.clearAndSet(defaultRequestProperties)
            return this
        }

        fun setUserAgent(userAgent: String?): Factory {
            this.userAgent = userAgent
            return this
        }

        fun setTransferListener(transferListener: TransferListener?): Factory {
            this.transferListener = transferListener
            return this
        }

        override fun createDataSource(): OkHttp3DataSource =
            OkHttp3DataSource(callFactory, userAgent, defaultRequestProperties).apply {
                transferListener?.let(::addTransferListener)
            }
    }
}
