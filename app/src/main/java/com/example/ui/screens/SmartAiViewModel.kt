package com.example.ui.screens

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StoreRepository
import com.example.data.nowLabel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "SmartAiViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ChatMessage(
    val sender: String, // "user" or "model"
    val text: String,
    val time: String = ""
)

sealed interface SmartAiUiState {
    data object Idle : SmartAiUiState
    data object Loading : SmartAiUiState
    data class Success(val messages: List<ChatMessage>) : SmartAiUiState
    data class Error(val message: String) : SmartAiUiState
}

class SmartAiViewModel : ViewModel() {
    private val _messages = mutableStateOf<List<ChatMessage>>(
        listOf(
            ChatMessage("model", "أهلاً بك! أنا مساعد الذكاء الاصطناعي الذكي لتطبيق 'الإداري الشامل للقات'. يمكنك سؤالي عن أي بيانات، أرصدة، حسابات، أو طلب إنشاء كشوفات وفواتير تلقائياً.", nowLabel())
        )
    )
    val messages: List<ChatMessage> get() = _messages.value

    private val _uiState = MutableStateFlow<SmartAiUiState>(SmartAiUiState.Idle)
    val uiState: StateFlow<SmartAiUiState> = _uiState.asStateFlow()

    private fun getStoreContextSummary(): String {
        return runCatching {
            val store = StoreRepository.store.value
            val sb = StringBuilder()
            sb.appendLine("اسم المتجر: ${store.settings.store}")
            sb.appendLine("العملة: ${store.settings.currency}")
            sb.appendLine("عدد البياعين: ${store.customers.size}")
            store.customers.take(40).forEach { c ->
                sb.appendLine("- بياع: ${c.name}, الرصيد: ${c.balance}")
            }
            sb.appendLine("عدد الموردين: ${store.suppliers.size}")
            store.suppliers.take(40).forEach { sup ->
                sb.appendLine("- مورد: ${sup.name}, الرصيد: ${sup.balance}")
            }
            sb.appendLine("الصناديق المالية:")
            store.cashboxes.forEach { box ->
                sb.appendLine("- صندوق: ${box.name} (${box.scope}), الافتتاحي: ${box.opening}")
            }
            sb.appendLine("المخازن والأصابيع:")
            store.warehouses.forEach { wh ->
                sb.appendLine("- مخزن: ${wh.name}")
            }
            sb.toString()
        }.getOrDefault("بيانات المتجر الأساسية متاحة.")
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val summary = getStoreContextSummary()
        val systemInstruction = content {
            text("أنت مساعد ذكاء اصطناعي خبير ومحترف لتطبيق 'الإداري الشامل للقات'. لديك ملخص كامل لبيانات المتجر والحسابات:\n\n$summary\n\nأجب المستخدم بدقة باللغة العربية، وساعده في معرفة الأرصدة، الحسابات، وإعداد الكشوفات والفواتير بدقة.")
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 4096
            }
        )
    }

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendMessage(userPrompt: String) {
        if (userPrompt.isBlank()) return
        val currentList = _messages.value.toMutableList()
        currentList.add(ChatMessage("user", userPrompt, nowLabel()))
        _messages.value = currentList
        _uiState.value = SmartAiUiState.Loading

        viewModelScope.launch {
            try {
                val history = currentList.dropLast(1).map { msg ->
                    content(if (msg.sender == "user") "user" else "model") { text(msg.text) }
                }

                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = history)
                    val accumulatedText = StringBuilder()
                    chat.sendMessageStream(userPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulatedText.append(delta)
                        }
                    }
                    accumulatedText.toString()
                }

                val finalReply = if (replyText.isNotBlank()) replyText else "عذراً، لم يتم تلقي رد من نموذج الذكاء الاصطناعي."
                val updatedList = _messages.value.toMutableList()
                updatedList.add(ChatMessage("model", finalReply, nowLabel()))
                _messages.value = updatedList
                _uiState.value = SmartAiUiState.Success(updatedList)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                val updatedList = _messages.value.toMutableList()
                updatedList.add(ChatMessage("model", "انتهت مهلة الاتصال بالذكاء الاصطناعي. يرجى المحاولة مرة أخرى.", nowLabel()))
                _messages.value = updatedList
                _uiState.value = SmartAiUiState.Error("انتهت المهلة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                val errReason = e.localizedMessage ?: e.javaClass.simpleName
                val updatedList = _messages.value.toMutableList()
                updatedList.add(ChatMessage("model", "عذراً، تعذر إتمام الطلب ($errReason). يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى.", nowLabel()))
                _messages.value = updatedList
                _uiState.value = SmartAiUiState.Error(errReason)
            }
        }
    }
}
