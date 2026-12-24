package zed.rainxch.core.data.network

import io.ktor.client.HttpClient

interface HttpClientProvider {
    val client: HttpClient
}
