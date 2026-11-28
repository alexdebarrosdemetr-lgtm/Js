package com.iaoffline.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class Msg(val text: String, val fromUser: Boolean)

enum class UiState { SEM_MODELO, COPIANDO, CARREGANDO, PRONTO, GERANDO, ERRO }

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val engine = LlmEngine(app)

    val messages = mutableStateListOf<Msg>()
    var state by mutableStateOf(UiState.SEM_MODELO)
        private set
    var errorText by mutableStateOf("")
        private set

    init {
        if (engine.hasModel()) loadModel()
    }

    /** Copia o arquivo .task escolhido para a memória do app (só na primeira vez). */
    fun importModel(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                state = UiState.COPIANDO
                engine.close()
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { input ->
                    engine.modelFile.outputStream().use { output -> input.copyTo(output) }
                }
                loadInternal()
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    private fun loadModel() {
        viewModelScope.launch(Dispatchers.IO) { loadInternal() }
    }

    private fun loadInternal() {
        try {
            state = UiState.CARREGANDO
            engine.load()
            state = UiState.PRONTO
        } catch (e: Exception) {
            fail(e)
        }
    }

    fun send(text: String) {
        if (text.isBlank() || state != UiState.PRONTO) return
        messages.add(Msg(text.trim(), true))
        state = UiState.GERANDO
        val prompt = buildPrompt()
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val answer = engine.generate(prompt).trim()
                messages.add(Msg(answer.ifEmpty { "(sem resposta)" }, false))
                state = UiState.PRONTO
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    fun clearChat() = messages.clear()

    /** Formato de conversa do Gemma, com as últimas mensagens como contexto. */
    private fun buildPrompt(): String {
        val sb = StringBuilder()
        messages.takeLast(6).forEach {
            val role = if (it.fromUser) "user" else "model"
            sb.append("<start_of_turn>$role\n${it.text}<end_of_turn>\n")
        }
        sb.append("<start_of_turn>model\n")
        return sb.toString()
    }

    private fun fail(e: Exception) {
        errorText = e.message ?: e.toString()
        state = UiState.ERRO
    }

    override fun onCleared() {
        engine.close()
    }
}
