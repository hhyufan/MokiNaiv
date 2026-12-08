package com.mokidown.novelaiv5.data

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.mokidown.novelaiv5.parser.PromptLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal sealed interface GoogleModelState {
    data object Missing : GoogleModelState
    data object Downloading : GoogleModelState
    data object Ready : GoogleModelState
    data class Failed(val code: Int?) : GoogleModelState
}

internal class GoogleOfflineTranslation {
    private val _state = MutableStateFlow<GoogleModelState>(GoogleModelState.Missing)
    val state = _state.asStateFlow()

    init {
        RemoteModelManager.getInstance()
            .isModelDownloaded(TranslateRemoteModel.Builder(TranslateLanguage.CHINESE).build())
            .addOnSuccessListener { downloaded ->
                if (downloaded) _state.compareAndSet(GoogleModelState.Missing, GoogleModelState.Ready)
            }
    }

    @Synchronized
    fun download(wifiOnly: Boolean) {
        if (_state.value == GoogleModelState.Ready || _state.value == GoogleModelState.Downloading) return
        _state.value = GoogleModelState.Downloading
        val conditions = DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
        val translator = newTranslator(PromptLanguage.ENGLISH)
        translator.downloadModelIfNeeded(conditions).addOnCompleteListener { result ->
            translator.close()
            _state.value = if (result.isSuccessful) GoogleModelState.Ready
            else GoogleModelState.Failed((result.exception as? MlKitException)?.errorCode)
        }
    }

    suspend fun translate(target: PromptLanguage, texts: List<String>): List<String> {
        val translator = newTranslator(target)
        try {
            return texts.map { translator.translate(it).awaitResult() }
        } catch (error: MlKitException) {
            if (error.errorCode == MlKitException.NOT_FOUND) {
                _state.compareAndSet(GoogleModelState.Ready, GoogleModelState.Missing)
            }
            throw error
        } finally {
            translator.close()
        }
    }

    private fun newTranslator(target: PromptLanguage) = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(if (target == PromptLanguage.ENGLISH) TranslateLanguage.CHINESE else TranslateLanguage.ENGLISH)
            .setTargetLanguage(if (target == PromptLanguage.ENGLISH) TranslateLanguage.ENGLISH else TranslateLanguage.CHINESE)
            .build(),
    )

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { completed ->
            if (completed.isSuccessful) continuation.resume(completed.result)
            else continuation.resumeWithException(completed.exception ?: IOException("Translation task was interrupted"))
        }
    }
}
