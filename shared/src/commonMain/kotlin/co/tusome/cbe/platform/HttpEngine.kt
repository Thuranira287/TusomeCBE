package co.tusome.cbe.platform

import io.ktor.client.engine.*

/** Each platform supplies its native Ktor engine — OkHttp (Android), Darwin (iOS), CIO (Desktop). */
expect fun platformHttpEngine(): HttpClientEngine
