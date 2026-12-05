package com.example.ui.viewmodel

import com.example.data.repository.SupabaseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun <T> Flow<T>.asUiState(fallbackMessage: String): Flow<UiState<T>> =
    this.map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val supabaseError = generateSequence(error) { it.cause }
                .filterIsInstance<SupabaseException>()
                .firstOrNull()
            if (supabaseError == null && error is CancellationException) throw error
            val rootError = supabaseError ?: error
            emit(UiState.Error(rootError.localizedMessage ?: rootError.message ?: fallbackMessage))
        }
