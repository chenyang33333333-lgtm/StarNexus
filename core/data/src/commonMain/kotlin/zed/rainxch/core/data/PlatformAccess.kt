package zed.rainxch.core.data

import zed.rainxch.core.domain.network.ProxyTestOutcome

internal expect fun profileKeyDigest(value: String): String
internal expect fun proxyIoFailure(error: kotlinx.io.IOException): ProxyTestOutcome.Failure
