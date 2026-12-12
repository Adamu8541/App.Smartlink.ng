package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.NetworkBannerStatus
import com.example.network.NetworkStatusUiState
import com.example.ui.theme.CrimsonError

private val OnlineBannerGreen = Color(0xFF059669)
private val PoorBannerAmber = Color(0xFFB45309)

@Composable
fun NetworkStatusBanner(
    state: NetworkStatusUiState,
    onRecheckClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVisible = state.bannerStatus != NetworkBannerStatus.HIDDEN
    val targetBg = when (state.bannerStatus) {
        NetworkBannerStatus.OFFLINE -> CrimsonError
        NetworkBannerStatus.BACK_ONLINE -> OnlineBannerGreen
        NetworkBannerStatus.POOR -> PoorBannerAmber
        NetworkBannerStatus.HIDDEN -> OnlineBannerGreen
    }
    val containerColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 250),
        label = "network_banner_bg"
    )

    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically(expandFrom = Alignment.Top, animationSpec = tween(240)) +
            fadeIn(animationSpec = tween(220)),
        exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(240)) +
            fadeOut(animationSpec = tween(200)),
        modifier = modifier
    ) {
        val isRecheckable = state.bannerStatus == NetworkBannerStatus.OFFLINE ||
            state.bannerStatus == NetworkBannerStatus.POOR

        val title = when (state.bannerStatus) {
            NetworkBannerStatus.OFFLINE -> stringResource(R.string.network_status_offline)
            NetworkBannerStatus.BACK_ONLINE -> stringResource(R.string.network_status_back_online)
            NetworkBannerStatus.POOR -> stringResource(R.string.network_status_poor)
            NetworkBannerStatus.HIDDEN -> ""
        }
        val detail = when (state.bannerStatus) {
            NetworkBannerStatus.OFFLINE -> stringResource(R.string.network_status_offline_detail)
            NetworkBannerStatus.BACK_ONLINE -> stringResource(R.string.network_status_back_online_detail)
            NetworkBannerStatus.POOR -> stringResource(R.string.network_status_poor_detail)
            NetworkBannerStatus.HIDDEN -> ""
        }
        val icon = when (state.bannerStatus) {
            NetworkBannerStatus.OFFLINE -> Icons.Default.WifiOff
            NetworkBannerStatus.BACK_ONLINE -> Icons.Default.CheckCircle
            NetworkBannerStatus.POOR -> Icons.Default.WarningAmber
            NetworkBannerStatus.HIDDEN -> Icons.Default.CheckCircle
        }

        Surface(
            color = containerColor,
            contentColor = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("network_status_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(
                        if (isRecheckable) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClickLabel = "Recheck network connection",
                                onClick = onRecheckClick
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (detail.isNotEmpty()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                when (state.bannerStatus) {
                    NetworkBannerStatus.POOR -> {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    NetworkBannerStatus.OFFLINE -> {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Tap to recheck connection",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    else -> {
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                }
            }
        }
    }
}
