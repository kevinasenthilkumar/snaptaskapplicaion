package com.example.snaptask.data.network

import android.os.Build
import com.example.snaptask.BuildConfig
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object RetrofitClient {
    fun create(authInterceptor: AuthInterceptor): ApiService {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY
                    else HttpLoggingInterceptor.Level.NONE
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .addInterceptor { chain ->
                val request = chain.request()
                try {
                    chain.proceed(request)
                } catch (e: IOException) {
                    val originalUrl = request.url
                    val currentHost = originalUrl.host
                    val alternateHost = when (currentHost) {
                        "172.23.53.85", "10.0.2.2" -> "127.0.0.1"
                        "127.0.0.1" -> "172.23.53.85"
                        else -> null
                    }
                    if (alternateHost != null) {
                        val newUrl = originalUrl.newBuilder().host(alternateHost).build()
                        val newRequest = request.newBuilder().url(newUrl).build()
                        try {
                            chain.proceed(newRequest)
                        } catch (_: IOException) {
                            throw e
                        }
                    } else {
                        throw e
                    }
                }
            }
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        val gson = GsonBuilder()
            .registerTypeAdapter(MetaData::class.java, JsonDeserializer<MetaData?> { json, _, context ->
                if (json != null && json.isJsonObject) {
                    context.deserialize<MetaData>(json, MetaData::class.java)
                } else {
                    null
                }
            })
            .create()

        return Retrofit.Builder()
            .baseUrl(getBaseUrl())
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    private fun getBaseUrl(): String {
        val configuredUrl = BuildConfig.BASE_URL
        return if (isEmulator()) {
            if (configuredUrl.contains("172.23.53.85")) {
                configuredUrl.replace("172.23.53.85", "10.0.2.2")
            } else {
                configuredUrl
            }
        } else {
            if (configuredUrl.contains("10.0.2.2")) {
                configuredUrl.replace("10.0.2.2", "172.23.53.85")
            } else {
                configuredUrl
            }
        }
    }

    private fun isEmulator(): Boolean {
        val fp = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        val product = Build.PRODUCT.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()

        return (fp.startsWith("generic")
                || fp.startsWith("unknown")
                || fp.contains("sdk_gphone")
                || fp.contains("emulator")
                || model.contains("google_sdk")
                || model.contains("emulator")
                || model.contains("android sdk built for x86")
                || model.contains("sdk_gphone")
                || manufacturer.contains("genymotion")
                || hardware.contains("goldfish")
                || hardware.contains("ranchu")
                || hardware.contains("virtio")
                || product.contains("sdk")
                || product.contains("google_sdk")
                || product.contains("sdk_gphone")
                || product.contains("vbox86p")
                || (brand.contains("google") && product.contains("generic")))
    }
}

