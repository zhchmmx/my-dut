package com.zhchmmx.idut.http

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.darwin.Darwin

actual fun httpEngine(): HttpClientEngineFactory<HttpClientEngineConfig> = Darwin