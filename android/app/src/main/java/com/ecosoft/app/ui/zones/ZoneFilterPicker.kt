package com.ecosoft.app.ui.zones

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ecosoft.app.core.designsystem.component.EcoTextField
import com.ecosoft.app.core.designsystem.component.FilterPill
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.SensitiveZone
import java.text.Normalizer

@Composable
internal fun ZoneFilterPicker(zones: List<SensitiveZone>, selectedId: String?, onSelect: (String?) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val normalized = remember(query) { query.trim().zoneSearchKey() }
    val activeZones = remember(zones) {
        zones.filter { it.isActive }.sortedWith(compareBy({ !it.isSanMarcosPilot }, { it.name.zoneSearchKey() }))
    }
    val matches = remember(activeZones, normalized) {
        activeZones.filter { it.name.zoneSearchKey().contains(normalized) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
        Text("Zona sensible", style = EcoType.labelLg)
        FilterPill("Cualquier zona", selectedId == null, { onSelect(null) })
        activeZones.firstOrNull { it.id == selectedId }?.let { selected ->
            Text("Seleccionada · ${selected.name}", style = EcoType.bodySm)
        }
        if (activeZones.isNotEmpty()) {
            EcoTextField(query, { query = it }, "Buscar zona por nombre", modifier = Modifier.fillMaxWidth())
            if (matches.isEmpty()) {
                Text("No hay zonas con ese nombre.", style = EcoType.bodySm, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.heightIn(max = 180.dp), verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
                    items(matches, key = { it.id }) { zone ->
                        FilterPill(zone.name, zone.id == selectedId, { onSelect(zone.id) })
                    }
                }
            }
        }
    }
}

private val diacritics = Regex("\\p{M}+")
private fun String.zoneSearchKey(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(diacritics, "")
