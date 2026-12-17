package com.ecosoft.app.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.ReportCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WasteCategorySheet(
    categories: List<ReportCategory>,
    selectedId: Int?,
    onDismiss: () -> Unit,
    onSelect: (ReportCategory) -> Unit,
    correcting: Boolean = false,
    loading: Boolean = false,
    error: String? = null,
    onRetry: () -> Unit = {},
) {
    var choice by rememberSaveable(selectedId) { mutableIntStateOf(selectedId ?: -1) }
    val groups = categories.groupBy { it.stream.name }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = EcoSpacing.page)) {
            Text(if (correcting) "Corregir tipo de residuo" else "Elige el tipo de residuo", style = EcoType.headlineLg)
            Text(
                if (correcting) "La prioridad se actualizará y la municipalidad verá el cambio."
                else "Elige el material que más se parezca a lo que viste.",
                style = EcoType.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (loading || error != null || categories.isEmpty()) {
                Text(
                    error ?: if (loading) "Cargando tipos de residuo…" else "Por ahora no hay tipos disponibles.",
                    style = EcoType.bodyMd,
                    modifier = Modifier.padding(vertical = EcoSpacing.md),
                )
                if (!loading) EcoTextAction("Reintentar", onRetry)
            } else {
                LazyColumn(
                    Modifier.heightIn(max = 400.dp),
                    contentPadding = PaddingValues(vertical = EcoSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
                ) {
                    groups.forEach { (name, options) ->
                        item(key = "stream-$name") {
                            Text(
                                name,
                                style = EcoType.labelLg,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = EcoSpacing.sm, bottom = EcoSpacing.xs),
                            )
                        }
                        items(options, key = { it.id }) { category ->
                            val selected = choice == category.id
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = EcoShape.md,
                                modifier = Modifier.fillMaxWidth().clip(EcoShape.md).selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        if (correcting) choice = category.id else onSelect(category)
                                    },
                                ),
                            ) {
                                Row(
                                    Modifier.padding(EcoSpacing.md),
                                    horizontalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(wasteCategoryIcon(category.iconKey), null, Modifier.size(20.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(category.name, style = EcoType.titleMd)
                                        if (category.examples.isNotEmpty()) {
                                            Text(
                                                category.examples.take(3).joinToString(", "),
                                                style = EcoType.bodySm,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (selected) Icon(EcoIcons.Check, null, Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (correcting && !loading && error == null) {
                val newCategory = categories.firstOrNull { it.id == choice && it.id != selectedId }
                EcoPrimaryButton(
                    text = "Guardar corrección",
                    onClick = { newCategory?.let(onSelect) },
                    enabled = newCategory != null,
                    fullWidth = true,
                    modifier = Modifier.padding(vertical = EcoSpacing.sm),
                )
            }
        }
    }
}
