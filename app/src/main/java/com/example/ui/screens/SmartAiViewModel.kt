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
    val time: String = "",
    val isError: Boolean = false
)

sealed interface SmartAiUiState {
    data object Idle : SmartAiUiState
    data object Loading : SmartAiUiState
    data class Streaming(val text: String) : SmartAiUiState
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
            sb.appendLine("عدد الرعية: ${store.suppliers.size}")
            store.suppliers.take(40).forEach { sup ->
                sb.appendLine("- راعي: ${sup.name}, الرصيد: ${sup.balance}")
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
        val systemInstruction = content {
            text("أنت مساعد ذكاء اصطناعي خبير ومحترف لتطبيق 'الإداري الشامل للقات'. ستحصل في رسائل المستخدم على ملخص محدّث لبيانات المتجر والحسابات (البياعين، الرعية، الصناديق، والمخازن). أجب المستخدم بدقة ووضوح باللغة العربية، وساعده في معرفة الأرصدة، الحسابات، وإعداد الكشوفات والفواتير بدقة.")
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

    /**
     * Builds a Gemini-compliant chat history: skips greeting/error messages,
     * guarantees the first turn has role "user", strictly alternates roles,
     * and ends with role "model" before the new user prompt is sent.
     */
    private fun buildSanitizedHistory(priorMessages: List<ChatMessage>) = buildList {
        var lastRole: String? = null
        // Skip the initial greeting message (index 0) and any error messages
        for (msg in priorMessages.drop(1)) {
            if (msg.isError || msg.text.isBlank()) continue
            val role = if (msg.sender == "user") "user" else "model"
            if (isEmpty() && role != "user") continue
            if (role == lastRole) continue
            add(content(role) { text(msg.text) })
            lastRole = role
        }
        if (lastRole == "user" && isNotEmpty()) {
            removeAt(lastIndex)
        }
    }

    private fun friendlyAiError(e: Exception): String {
        val raw = e.localizedMessage ?: e.javaClass.simpleName
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "403" in lower ->
                "تعذر التحقق من صلاحية الذكاء الاصطناعي (App Check / 403). تأكد من تحديث التطبيق وإعادة التشغيل. ($raw)"
            "quota" in lower || "429" in lower ->
                "تم تجاوز حد الاستخدام المؤقت للذكاء الاصطناعي. حاول مرة أخرى بعد لحظات."
            "network" in lower || "unable to resolve host" in lower || "connect" in lower ->
                "تعذر الاتصال بالإنترنت. يرجى التحقق من الشبكة والمحاولة مرة أخرى."
            else ->
                "عذراً، تعذر إتمام الطلب ($raw). يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى."
        }
    }

    fun sendMessage(userPrompt: String) {
        val trimmed = userPrompt.trim()
        if (trimmed.isBlank()) return
        if (_uiState.value is SmartAiUiState.Loading || _uiState.value is SmartAiUiState.Streaming) return

        val priorMessages = _messages.value
        val currentList = priorMessages.toMutableList()
        currentList.add(ChatMessage("user", trimmed, nowLabel()))
        _messages.value = currentList
        _uiState.value = SmartAiUiState.Loading

        viewModelScope.launch {
            var streamingMsgIndex = -1
            try {
                val history = buildSanitizedHistory(priorMessages)
                val summary = getStoreContextSummary()
                val enrichedPrompt = "ملخص بيانات المتجر الحالية:\n$summary\n\nسؤال المستخدم:\n$trimmed"

                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = history)
                    val accumulatedText = StringBuilder()
                    chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulatedText.append(delta)
                            val partial = accumulatedText.toString()
                            _uiState.value = SmartAiUiState.Streaming(partial)
                            val list = _messages.value.toMutableList()
                            if (streamingMsgIndex == -1) {
                                list.add(ChatMessage("model", partial, nowLabel()))
                                streamingMsgIndex = list.lastIndex
                            } else if (streamingMsgIndex in list.indices) {
                                list[streamingMsgIndex] = list[streamingMsgIndex].copy(text = partial)
                            }
                            _messages.value = list
                        }
                    }
                    accumulatedText.toString()
                }

                if (replyText.isNotBlank()) {
                    _uiState.value = SmartAiUiState.Success(_messages.value)
                } else {
                    val updatedList = _messages.value.toMutableList()
                    if (streamingMsgIndex in updatedList.indices) {
                        updatedList[streamingMsgIndex] = ChatMessage("model", "عذراً، لم يتم تلقي رد من نموذج الذكاء الاصطناعي.", nowLabel(), isError = true)
                    } else {
                        updatedList.add(ChatMessage("model", "عذراً، لم يتم تلقي رد من نموذج الذكاء الاصطناعي.", nowLabel(), isError = true))
                    }
                    _messages.value = updatedList
                    _uiState.value = SmartAiUiState.Error("استجابة فارغة.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                val updatedList = _messages.value.toMutableList()
                val errMsg = ChatMessage("model", "انتهت مهلة الاتصال بالذكاء الاصطناعي. يرجى المحاولة مرة أخرى.", nowLabel(), isError = true)
                if (streamingMsgIndex in updatedList.indices) {
                    updatedList[streamingMsgIndex] = errMsg
                } else {
                    updatedList.add(errMsg)
                }
                _messages.value = updatedList
                _uiState.value = SmartAiUiState.Error("انتهت المهلة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                val friendly = friendlyAiError(e)
                val updatedList = _messages.value.toMutableList()
                val errMsg = ChatMessage("model", friendly, nowLabel(), isError = true)
                if (streamingMsgIndex in updatedList.indices) {
                    updatedList[streamingMsgIndex] = errMsg
                } else {
                    updatedList.add(errMsg)
                }
                _messages.value = updatedList
                _uiState.value = SmartAiUiState.Error(e.localizedMessage ?: e.javaClass.simpleName)
            }
        }
    }
}
