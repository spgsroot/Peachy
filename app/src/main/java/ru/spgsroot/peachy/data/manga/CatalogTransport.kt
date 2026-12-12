package ru.spgsroot.peachy.data.manga

import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient

/** The catalog and CDN are HTTPS-only even though a user-configured LAN translator can use HTTP. */
internal fun OkHttpClient.Builder.catalogTransport(): OkHttpClient.Builder =
    connectionSpecs(listOf(ConnectionSpec.MODERN_TLS)).followSslRedirects(false)
