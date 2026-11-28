package com.ludwize.animalcare.update

import android.content.Context
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object Http {
    @Volatile private var client: OkHttpClient? = null
    fun init(context: Context) {
        if (client != null) return
        client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", "AnimalOS-Android").build()) }
            .build()
    }
    fun client(): OkHttpClient = client ?: OkHttpClient()
}
