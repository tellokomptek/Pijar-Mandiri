package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ConnectionSettings
import com.example.data.local.NewsEntity
import com.example.data.local.UserSessionEntity
import com.example.data.sync.SyncState
import com.example.ui.components.PijarCard
import com.example.ui.components.SyncStatusPill
import com.example.ui.screens.modules.resolveCoilImageModel
import com.example.ui.theme.PijarTheme
import com.example.ui.util.formatNewsExcerpt
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme

@Composable
fun HomeScreen(
    session: UserSessionEntity?,
    settings: ConnectionSettings,
    syncState: SyncState,
    pendingCount: Int,
    newsList: List<NewsEntity>,
    isLoadingNews: Boolean,
    onNewsClick: (NewsEntity) -> Unit,
    onRefreshNews: () -> Unit,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewLogo = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_pijar_icon_1798533026888)
    } else null

    val previewNews = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_news_1798533028484)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Brand Header + Live Sync Status
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF076447),
                            modifier = Modifier.size(44.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.img_pijar_icon_1798533026888,
                                contentDescription = stringResource(R.string.cd_app_logo),
                                placeholder = previewLogo,
                                error = previewLogo,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Halo, ${session?.fullName ?: "Pengguna"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SyncStatusPill(
                        isSyncing = syncState.isSyncing,
                        isServerConfigured = settings.isServerConfigured,
                        pendingCount = pendingCount,
                        onClick = onSyncClick
                    )
                }
            }

            // Compact Welcome Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    PijarTheme.accents.heroStart,
                                    PijarTheme.accents.heroEnd
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = Color(0xFFFDEBD3).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (session?.authMode == "ONLINE") {
                                    "Terhubung • ${settings.databaseName}"
                                } else {
                                    "Mode Lokal • SQLite ${settings.databaseName}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFDEBD3),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Portal Berita & Informasi",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Pembaruan resmi koperasi dan informasi SDM Pijar Mandiri akan hadir di halaman ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD5F2E8)
                        )
                    }
                }
            }

            // Section Title + Refresh Action
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Newspaper,
                            contentDescription = "Berita",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Berita Terbaru",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${newsList.size} berita",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = onRefreshNews,
                            enabled = !isLoadingNews,
                            modifier = Modifier.testTag("home_refresh_news_icon")
                        ) {
                            if (isLoadingNews) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Muat ulang berita",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (newsList.isEmpty()) {
                // Empty News State
                item {
                    PijarCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_empty_news_card"),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Soft rounded mat so the editorial illustration sits naturally in both Dark and Light modes
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFFF3F6F4),
                                modifier = Modifier.fillMaxWidth(0.78f)
                            ) {
                                AsyncImage(
                                    model = R.drawable.img_empty_news_1798533028484,
                                    contentDescription = stringResource(R.string.cd_empty_news),
                                    placeholder = previewNews,
                                    error = previewNews,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Belum Ada Berita",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Isi berita dan pengumuman terbaru dari Pijar Mandiri sementara belum tersedia. Silakan periksa kembali secara berkala.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            OutlinedButton(
                                onClick = onRefreshNews,
                                enabled = !isLoadingNews,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("refresh_news_button")
                            ) {
                                if (isLoadingNews) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Segarkan",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isLoadingNews) "Memuat Berita..." else "Periksa Pembaruan")
                            }
                        }
                    }
                }
            } else {
                items(newsList, key = { it.id }) { news ->
                    NewsPreviewCard(
                        news = news,
                        onClick = { onNewsClick(news) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsPreviewCard(
    news: NewsEntity,
    onClick: () -> Unit
) {
    val excerpt = remember(news.content) {
        formatNewsExcerpt(news.content, maxChars = 95)
    }
    val imageModel = remember(news.imageSource) {
        resolveCoilImageModel(news.imageSource)
    }

    PijarCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("news_item_${news.id}"),
        containerColor = MaterialTheme.colorScheme.surface,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(82.dp)
                    .clip(RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ) {
                if (imageModel != null) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = news.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Newspaper,
                            contentDescription = "Foto berita",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = news.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (excerpt.isNotBlank()) {
                    Text(
                        text = excerpt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (news.dateText.isNotBlank()) {
                    Text(
                        text = news.dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Baca berita",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Preview(name = "Home Berita - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Home Berita - Light", showBackground = true)
@Composable
private fun HomeScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        HomeScreen(
            session = PreviewFixtures.sessionFullAccess,
            settings = PreviewFixtures.settings,
            syncState = PreviewFixtures.syncState,
            pendingCount = 2,
            newsList = PreviewFixtures.newsList,
            isLoadingNews = false,
            onNewsClick = {},
            onRefreshNews = {},
            onSyncClick = {}
        )
    }
}

@Preview(name = "Home Kosong - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenEmptyPreview() {
    PijarMandiriTheme(darkTheme = true) {
        HomeScreen(
            session = PreviewFixtures.sessionFullAccess,
            settings = PreviewFixtures.settings,
            syncState = PreviewFixtures.syncState,
            pendingCount = 0,
            newsList = emptyList(),
            isLoadingNews = false,
            onNewsClick = {},
            onRefreshNews = {},
            onSyncClick = {}
        )
    }
}


