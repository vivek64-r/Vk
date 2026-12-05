package com.example.data.repository

import android.util.Log
import kotlinx.coroutines.CancellationException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is SupabaseException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val msg = rootError.message ?: rootError.toString()
    Log.e("SupabaseError", "Op=${operationType.value} path=$path error=$msg")
    return msg
}

fun extractFirestoreMessage(error: Throwable, fallback: String): String {
    val supabaseError = generateSequence(error) { it.cause }
        .filterIsInstance<SupabaseException>()
        .firstOrNull()
    val root = supabaseError ?: error
    return root.localizedMessage?.takeIf { it.isNotBlank() }
        ?: root.message?.takeIf { it.isNotBlank() }
        ?: fallback
}
