package com.northfield.leasehawk.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.northfield.leasehawk.BuildConfig
import com.northfield.leasehawk.R
import com.northfield.leasehawk.data.billing.BillingPlanOffer
import com.northfield.leasehawk.data.prefs.ThemeMode
import com.northfield.leasehawk.domain.AppTier
import com.northfield.leasehawk.ui.state.LeaseHawkUiState
import com.northfield.leasehawk.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProAndSyncScreen(
    state: LeaseHawkUiState,
    activity: Activity?,
    onPurchasePlan: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    onToggleProPreview: (Boolean) -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSyncCloud: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onOpenStateRules: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ProHeroCard(state = state)

        BillingPlansCard(
            offers = state.billingState.offers,
            activeProductId = state.billingState.activeProductId,
            hasPending = state.billingState.hasPendingPurchase,
            statusMessage = state.billingState.statusMessage,
            canLaunchBilling = activity != null,
            onPurchasePlan = onPurchasePlan,
            onRestorePurchases = onRestorePurchases,
        )

        if (BuildConfig.DEBUG) {
            ProPreviewDebugCard(
                proPreviewEnabled = state.prefs.proPreviewEnabled,
                onToggleProPreview = onToggleProPreview,
            )
        }

        CloudSyncCard(
            state = state,
            canLaunchAuth = activity != null,
            onSignInGoogle = onSignInGoogle,
            onSignOut = onSignOut,
            onSyncCloud = onSyncCloud,
        )

        PreferencesCard(
            state = state,
            onSetThemeMode = onSetThemeMode,
            onSetDynamicColor = onSetDynamicColor,
            onOpenStateRules = onOpenStateRules,
        )

        TextButton(
            onClick = {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#leasehawk"),
                )
                runCatching { context.startActivity(intent) }
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(stringResource(R.string.privacy_policy_org))
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ProHeroCard(state: LeaseHawkUiState) {
    val isPro = state.appTier == AppTier.PRO
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isPro) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(
                    if (isPro) R.string.pro_hero_overline_active else R.string.pro_hero_overline_free,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = if (isPro) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Text(
                text = stringResource(
                    if (isPro) R.string.pro_hero_title_active else R.string.pro_hero_title_free,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.pro_hero_subcopy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BillingPlansCard(
    offers: List<BillingPlanOffer>,
    activeProductId: String?,
    hasPending: Boolean,
    statusMessage: String?,
    canLaunchBilling: Boolean,
    onPurchasePlan: (String) -> Unit,
    onRestorePurchases: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.billing_plans_title),
                style = MaterialTheme.typography.titleMedium,
            )
            offers.forEach { offer ->
                val isCurrent = activeProductId == offer.productId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (offer.isBestValue) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        width = if (offer.isBestValue) 1.5.dp else 1.dp,
                        color = if (offer.isBestValue) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = offer.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(
                                    R.string.billing_offer_price,
                                    offer.displayPrice,
                                    offer.cadenceLabel,
                                ),
                                style = MaterialTheme.typography.bodySmall.merge(TabularNumericStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = { onPurchasePlan(offer.productId) },
                            enabled = canLaunchBilling && !isCurrent,
                            modifier = Modifier.testTag("btn_buy_${offer.productId}"),
                        ) {
                            Text(
                                stringResource(
                                    if (isCurrent) R.string.billing_status_active else R.string.billing_action_choose,
                                ),
                            )
                        }
                    }
                }
            }

            if (hasPending) {
                Text(
                    text = stringResource(R.string.billing_pending_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedButton(
                onClick = onRestorePurchases,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_restore_purchases"),
            ) {
                Text(stringResource(R.string.restore_purchases))
            }
        }
    }
}

@Composable
private fun ProPreviewDebugCard(
    proPreviewEnabled: Boolean,
    onToggleProPreview: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.qa_preview_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.qa_preview_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = proPreviewEnabled,
                onCheckedChange = onToggleProPreview,
                modifier = Modifier.testTag("switch_pro_preview"),
            )
        }
    }
}

@Composable
private fun CloudSyncCard(
    state: LeaseHawkUiState,
    canLaunchAuth: Boolean,
    onSignInGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSyncCloud: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.cloud_sync_title),
                style = MaterialTheme.typography.titleMedium,
            )
            val fallbackTenant = stringResource(R.string.cloud_sync_default_tenant)
            Text(
                text = if (state.accountState.isSignedIn) {
                    val userLabel = state.accountState.userEmail
                        ?: state.accountState.userDisplayName
                        ?: fallbackTenant
                    stringResource(R.string.cloud_sync_signed_in_as, userLabel)
                } else {
                    stringResource(R.string.cloud_sync_sign_in_prompt)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!state.accountState.statusMessage.isNullOrBlank()) {
                Text(
                    text = state.accountState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.accountState.isSignedIn) {
                    Button(
                        onClick = onSyncCloud,
                        enabled = !state.accountState.isSyncing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            stringResource(
                                if (state.accountState.isSyncing) {
                                    R.string.cloud_sync_in_progress
                                } else {
                                    R.string.cloud_sync_now
                                },
                            ),
                        )
                    }
                    OutlinedButton(onClick = onSignOut) {
                        Text(stringResource(R.string.cloud_sync_sign_out))
                    }
                } else {
                    OutlinedButton(
                        onClick = onSignInGoogle,
                        enabled = canLaunchAuth && !state.accountState.isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.cloud_sync_continue_google))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferencesCard(
    state: LeaseHawkUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onOpenStateRules: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.prefs_title), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val modeRes = when (mode) {
                        ThemeMode.SYSTEM -> R.string.theme_system
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.DARK -> R.string.theme_dark
                    }
                    FilterChip(
                        selected = state.prefs.themeMode == mode,
                        onClick = { onSetThemeMode(mode) },
                        label = { Text(stringResource(modeRes)) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.prefs_dynamic_color_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stringResource(R.string.prefs_dynamic_color_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.prefs.useDynamicColor,
                    onCheckedChange = onSetDynamicColor,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OutlinedButton(
                onClick = onOpenStateRules,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.prefs_default_jurisdiction, state.prefs.defaultStateCode))
            }
        }
    }
}
