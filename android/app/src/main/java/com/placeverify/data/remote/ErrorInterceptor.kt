package com.placeverify.data.remote

import com.placeverify.data.models.ErrorResponseDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

class ApiException(val code: String, message: String) : IOException(message)

@Singleton
class ErrorInterceptor @Inject constructor() : Interceptor {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())

        if (!response.isSuccessful) {
            val bodyString = response.body?.string() ?: ""
            var errorMessage = "Server error occurred (${response.code})"
            var errorCode = "http_${response.code}"

            if (bodyString.isNotBlank()) {
                try {
                    val adapter = moshi.adapter(ErrorResponseDto::class.java)
                    val errorDto = adapter.fromJson(bodyString)
                    errorDto?.error?.let {
                        errorCode = it.code
                        errorMessage = it.message
                    }
                } catch (e: Exception) {
                    // Fallback to raw message if not parseable
                    errorMessage = bodyString
                }
            }

            // Reconstruct body since it was consumed
            val newBody = okhttp3.ResponseBody.create(response.body?.contentType(), bodyString)
            val newResponse = response.newBuilder().body(newBody).build()

            if (response.code in 400..599) {
                // If not handled upstream, return response with reconstructed body
                return newResponse
            }
        }

        return response
    }
}

