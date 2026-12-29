package zed.rainxch.core.data

import zed.rainxch.core.domain.network.ProxyTestOutcome

internal actual fun profileKeyDigest(value: String): String =
    java.security.MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray()).toHexString()

internal actual fun proxyIoFailure(error: kotlinx.io.IOException): ProxyTestOutcome.Failure =
    when (error) {
        is java.net.SocketTimeoutException -> ProxyTestOutcome.Failure.Timeout
        is java.net.UnknownHostException -> ProxyTestOutcome.Failure.DnsFailure
        is java.net.ConnectException -> ProxyTestOutcome.Failure.ProxyUnreachable
        else -> ProxyTestOutcome.Failure.Unknown(error.message)
    }
