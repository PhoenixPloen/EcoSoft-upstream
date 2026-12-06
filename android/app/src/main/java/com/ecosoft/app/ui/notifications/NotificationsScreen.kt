package com.ecosoft.app.ui.notifications

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoEmptyState
import com.ecosoft.app.core.designsystem.component.EcoErrorState
import com.ecosoft.app.core.designsystem.component.EcoLoading
import com.ecosoft.app.core.designsystem.component.EcoSnackbar
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.AppNotification
import android.text.format.DateUtils

/**
 * In-app notification inbox (D8). Tapping an unread notification marks it
 * read and opens the report detail.
 */
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenReport: (String) -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EcoTopBar(
            title = "Notificaciones",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = onBack,
            actions = {
                TextButton(
                    onClick = {
                        // Convenience entry to the system channel settings; the
                        // in-app tray never depends on this permission.
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            },
                        )
                    },
                ) {
                    Text(text = "Ajustes", style = EcoType.labelLg)
                }
                TextButton(
                    enabled = state.unreadCount > 0 && !state.markingAll,
                    onClick = viewModel::markAllRead,
                ) {
                    Text(text = "Marcar todas", style = EcoType.labelLg)
                }
            },
        )

        state.error?.let { message ->
            EcoSnackbar(
                message = message,
                modifier = Modifier.padding(horizontal = EcoSpacing.page, vertical = EcoSpacing.xs),
            )
        }

        when {
            state.loading || (state.refreshing && state.items.isEmpty()) -> EcoLoading(rows = 4)
            state.error != null && state.items.isEmpty() -> EcoErrorState(
                message = state.error.orEmpty(),
                onRetry = viewModel::refresh,
            )
            state.showEmpty -> EcoEmptyState(
                icon = EcoIcons.NotificationsOff,
                title = "Aún no tienes avisos",
                body = "Te avisaremos cuando tu reporte cambie de estado.",
            )
            else -> NotificationList(
                state = state,
                onOpenNotification = { notification ->
                    viewModel.markRead(notification.id)
                    notification.reportId?.let(onOpenReport)
                },
                onLoadMore = viewModel::loadMore,
            )
        }
    }
}

@Composable
private fun NotificationList(
    state: NotificationsViewModel.UiState,
    onOpenNotification: (AppNotification) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = EcoSpacing.page,
            vertical = EcoSpacing.sm,
        ),
        verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
    ) {
        items(state.items, key = { it.id }) { notification ->
            NotificationRow(
                notification = notification,
                onClick = { onOpenNotification(notification) },
            )
        }
        if (!state.endReached) {
            item(key = "load-more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = EcoSpacing.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                    )
                }
                androidx.compose.runtime.LaunchedEffect(Unit) { onLoadMore() }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: AppNotification,
    onClick: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = EcoShape.default,
    ) {
        Row(
            modifier = Modifier.padding(EcoSpacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            if (notification.isUnread) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                androidx.compose.ui.graphics.Color.Transparent
                            },
                            CircleShape,
                        ),
                )
            }
            Spacer(Modifier.width(EcoSpacing.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    text = notification.title,
                    style = EcoType.titleMd,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = notification.body,
                    style = EcoType.bodyMd,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = relativeDate(notification.createdAt),
                    style = EcoType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = EcoSpacing.xs),
                )
            }
        }
    }
}

private fun relativeDate(createdAt: java.time.Instant): String {
    val millis = createdAt.toEpochMilli()
    return DateUtils.getRelativeTimeSpanString(
        millis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
}
