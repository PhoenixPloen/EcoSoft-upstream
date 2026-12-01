package com.ecosoft.app.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoErrorState
import com.ecosoft.app.core.designsystem.component.EcoLoading
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.component.FilterPill
import com.ecosoft.app.core.designsystem.component.PriorityChip
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.core.designsystem.theme.streamFor
import com.ecosoft.app.domain.map.StreamSection
import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.ui.common.categoryIcon

/** Catálogo (D5-T7): 12 categories grouped by normative stream with colours. */
@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EcoTopBar(
            title = "Categorías",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EcoSpacing.page),
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.md),
        ) {
            Text(
                text = "Así clasificamos los residuos según la NTP 900.058:2019 y su prioridad referencial.",
                style = EcoType.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Separa según el color del contenedor. La prioridad de atención la calcula el sistema con el tipo de residuo, la severidad, las zonas sensibles y la recurrencia.",
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when {
                state.loading -> EcoLoading(rows = 4)
                state.error != null -> EcoErrorState(
                    message = state.error.orEmpty(),
                    onRetry = viewModel::retry,
                )
                else -> state.sections.forEach { section ->
                    StreamHeader(section)
                    section.categories.chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
                        ) {
                            row.forEach { category ->
                                CategoryCard(category, Modifier.weight(1f))
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(EcoSpacing.lg))
        }
    }
}

@Composable
private fun StreamHeader(section: StreamSection) {
    val colors = EcoTheme.colors.streamFor(section.stream.colorToken)
    Column(
        modifier = Modifier.padding(top = EcoSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(colors.color),
            )
            Spacer(Modifier.width(EcoSpacing.sm))
            Text(
                text = section.stream.name,
                style = EcoType.titleMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(EcoSpacing.sm))
            Text(
                text = "${section.categories.size} categorías",
                style = EcoType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (section.stream.description.isNotBlank()) {
            Text(
                text = section.stream.description,
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (section.stream.examples.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
            ) {
                items(section.stream.examples) { example ->
                    FilterPill(label = example, selected = false, onClick = {})
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(category: ReportCategory, modifier: Modifier = Modifier) {
    EcoCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIcon(category.iconKey),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(EcoSpacing.sm))
        Text(
            text = category.name,
            style = EcoType.titleMd,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = category.description,
            style = EcoType.bodySm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(EcoSpacing.xs))
        PriorityChip(category.referencePriority)
        if (!category.handlingNote.isNullOrBlank()) {
            Spacer(Modifier.height(EcoSpacing.xs))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    EcoIcons.Info,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = category.handlingNote,
                    style = EcoType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
