package com.placeverify.common

sealed class Resource<out T>(
    val data: T? = null,
    val message: String? = null,
    val isOffline: Boolean = false
) {
    class Success<out T>(data: T, isOffline: Boolean = false) : Resource<T>(data = data, isOffline = isOffline)
    class Error<out T>(message: String, data: T? = null, isOffline: Boolean = false) : Resource<T>(data = data, message = message, isOffline = isOffline)
    class Loading<out T>(data: T? = null) : Resource<T>(data = data)
}

