package com.iaoffline.app

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import java.io.File

/** Roda o modelo de linguagem direto no aparelho (sem internet). */
class LlmEngine(private val context: Context) {

    private var llm: LlmInference? = null

    val modelFile: File get() = File(context.filesDir, "model.task")

    fun hasModel(): Boolean = modelFile.exists() && modelFile.length() > 0

    fun load() {
        if (llm != null) return
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(modelFile.absolutePath)
            .setMaxTokens(1024)
            .build()
        llm = LlmInference.createFromOptions(context, options)
    }

    fun generate(prompt: String): String =
        (llm ?: error("Modelo não carregado")).generateResponse(prompt)

    fun close() {
        llm?.close()
        llm = null
    }
}
