package com.ecosoft.app.ui.common

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.ecosoft.app.core.network.ReportApi
import com.ecosoft.app.core.network.ReportAssistantRequest
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.component.EcoTextField
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.ReportDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
internal class ReportAssistantViewModel @Inject constructor(private val api: ReportApi) : ViewModel() {
    suspend fun expand(topic: String, guidance: String): String? = try {
        api.askAssistant(ReportAssistantRequest(topic, guidance)).body()?.answer
    } catch (_: IOException) {
        null
    }
}

private fun assistantTopic(question: String, detail: ReportDetail?): String? {
    val key = Normalizer.normalize(question.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    return when {
        detail != null && ("prioridad" in key || "puntaje" in key) -> "priority"
        detail != null && ("zona" in key || "colegio" in key) -> "zone"
        detail != null && ("cercan" in key || "repet" in key) -> "nearby"
        "severidad" in key || "grave" in key || "urgente" in key -> "severity"
        "residuo" in key || "tipo" in key || "categoria" in key -> "category"
        "foto" in key || "ubicacion" in key -> "photo"
        else -> null
    }
}

internal fun reportAssistantReply(question: String, detail: ReportDetail?, category: String?): String {
    val automatic = "La prioridad orienta la atención. La entidad municipal decide cuándo y cómo atender el incidente."
    return when (assistantTopic(question, detail)) {
        "priority" -> detail!!.let {
            "El reporte quedó con prioridad ${detail.priority.label.lowercase()} y un puntaje de ${detail.priorityScore} sobre 100. " +
                "La severidad registrada es ${detail.severity.label.lowercase()}. " +
                (detail.nearestZone?.let { "Zona sensible más cercana: ${it.name}. " }
                    ?: "EcoSoft no muestra una zona sensible asociada. ") +
                "Hay ${(detail.activeCount - 1).coerceAtLeast(0)} reportes activos adicionales en el grupo. $automatic"
        }
        "zone" ->
            (detail!!.nearestZone?.let { "La zona asociada es ${it.name}." }
                ?: "El detalle disponible no identifica una zona sensible asociada.") + " $automatic"
        "nearby" ->
            "El grupo tiene ${(detail!!.activeCount - 1).coerceAtLeast(0)} reportes activos además de este. $automatic"
        "severity" ->
            "Elige baja si es un foco pequeño sin riesgo inmediato. Elige media si ocupa parte del paso o es una acumulación considerable. Elige alta si hay un riesgo inmediato o el paso queda bloqueado. Ajusta según lo que ves en el lugar."
        "category" ->
            (category?.let { "La categoría seleccionada es $it. " } ?: "") +
                "Selecciona lo que predomina en la foto. Si aparecen varios tipos y ninguno predomina, usa Residuos mixtos. Para cables o aparatos dañados, elige la categoría de electrónicos."
        "photo" ->
            "Toma una foto nítida del punto sin incluir rostros y verifica que el pin señale el lugar donde están los residuos."
        else ->
            "Puedo ayudarte con el tipo de residuo, la severidad, la foto o la ubicación. En el detalle también explico la prioridad, las zonas y los reportes cercanos."
    }
}

@Composable
internal fun ReportAssistant(
    detail: ReportDetail? = null,
    category: String? = null,
    viewModel: ReportAssistantViewModel = hiltViewModel(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var question by rememberSaveable { mutableStateOf("") }
    var conversation by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var onlineAssistance by rememberSaveable { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val network = context.getSystemService(ConnectivityManager::class.java)
    val online = network?.getNetworkCapabilities(network.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

    fun ask(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || waiting) return
        val reply = reportAssistantReply(trimmed, detail, category)
        conversation = ArrayList(conversation.takeLast(18) + listOf(trimmed, reply))
        question = ""
        val topic = assistantTopic(trimmed, detail)
        if (online && onlineAssistance && topic != null) {
            waiting = true
            scope.launch {
                try {
                    val expanded = viewModel.expand(topic, reply)
                    if (expanded != null && onlineAssistance) {
                        conversation = ArrayList(conversation.dropLast(1) + "$reply\n\nGemini · $expanded")
                    }
                } finally {
                    waiting = false
                }
            }
        }
    }

    EcoTextAction(if (detail == null) "Ayuda para completar el reporte" else "¿Por qué esta prioridad?", {
        if (detail != null && conversation.isEmpty()) ask("¿Por qué esta prioridad?")
        open = true
    })
    if (!open) return
    LaunchedEffect(conversation.size, open) { scroll.animateScrollTo(scroll.maxValue) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Asistente de EcoSoft") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                if (!online) Text("Sin internet. La guía local sigue disponible.", style = EcoType.caption)
                if (online) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = onlineAssistance, onCheckedChange = { onlineAssistance = it })
                    Text("Pedir a Gemini una explicación adicional", style = EcoType.caption)
                }
                val prompts = if (detail == null) listOf("¿Qué tipo de residuo elijo?", "¿Qué severidad elijo?")
                    else listOf("¿Qué zona influyó?", "¿Hay reportes cercanos?")
                prompts.forEach { prompt -> EcoTextAction(prompt, { ask(prompt) }) }
                Column(
                    Modifier.heightIn(max = 220.dp).verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
                ) {
                    conversation.forEachIndexed { index, message ->
                        Text(if (index % 2 == 0) "Tú · $message" else message, style = EcoType.bodyMd)
                    }
                }
                EcoTextField(question, { question = it.take(200) }, "Escribe tu pregunta", modifier = Modifier.fillMaxWidth())
                if (waiting) Text("Consultando a Gemini…", style = EcoType.caption)
            }
        },
        confirmButton = { EcoTextAction("Preguntar", { ask(question) }, enabled = question.isNotBlank() && !waiting) },
        dismissButton = { EcoTextAction("Cerrar", { open = false }) },
    )
}
