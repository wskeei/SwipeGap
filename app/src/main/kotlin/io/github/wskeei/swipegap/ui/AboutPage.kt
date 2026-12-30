package io.github.wskeei.swipegap.ui

import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OfflineDocument
import io.github.wskeei.swipegap.ui.component.OfflineReader
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.RotatingLoadingIcon
import io.github.wskeei.swipegap.ui.component.SettingItem
import io.github.wskeei.swipegap.ui.component.SettingsCalloutBanner
import io.github.wskeei.swipegap.ui.component.SettingsIconBadge
import io.github.wskeei.swipegap.ui.component.SettingsSectionHeaderRow
import io.github.wskeei.swipegap.ui.component.SettingsStatusPill
import io.github.wskeei.swipegap.ui.component.SettingsTone
import io.github.wskeei.swipegap.ui.component.TextListDialog
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.ISSUES_URL
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.RELEASES_PAGE_URL
import io.github.wskeei.swipegap.util.REPOSITORY_URL
import io.github.wskeei.swipegap.util.format
import io.github.wskeei.swipegap.util.getShareApkFile
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.openUri
import io.github.wskeei.swipegap.util.projectWebsite
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.tryStartActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
data object AboutRoute : NavKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutPage() {
    val pageResources = LocalResources.current
    val context = LocalActivity.current as MainActivity
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AboutVm>()
    var document by rememberSaveable { mutableStateOf<OfflineDocument?>(null) }
    document?.let { OfflineReader(it) { document = null } }
    val chinese = pageResources.configuration.locales[0].language == "zh"
    val site = projectWebsite(chinese)

    var showInfoDlg by vm.showInfoDlgFlow.asMutableState()
    if (showInfoDlg) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showInfoDlg = false },
            title = { Text(text = pageResources.getString(R.string.i18n_pages_version_information)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BuildInfoItem(
                        label = pageResources.getString(R.string.i18n_pages_build_channel),
                        value = pageResources.getString(R.string.channel_direct),
                    )
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    BuildInfoItem(
                        label = pageResources.getString(R.string.i18n_pages_version_name),
                        value = META.versionName,
                        tabularNumbers = true,
                    )
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    BuildInfoItem(
                        label = pageResources.getString(R.string.i18n_pages_version_code),
                        value = META.versionCode.toString(),
                        tabularNumbers = true,
                    )
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = pageResources.getString(
                                if (META.tagName == null) R.string.i18n_pages_commit_history else R.string.source_tag
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { openUri(META.commitUrl) }
                                .padding(vertical = 2.dp),
                            text = META.tagName ?: META.commitId.substring(0, 16),
                            color = MaterialTheme.colorScheme.primary,
                            style = LocalTextStyle.current.copy(
                                fontFeatureSettings = "tnum",
                                textDecoration = TextDecoration.Underline,
                            ),
                        )
                    }
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    BuildInfoItem(
                        label = pageResources.getString(R.string.i18n_pages_commit_time),
                        value = META.commitTime.format("yyyy-MM-dd HH:mm:ss ZZ"),
                        tabularNumbers = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDlg = false }) {
                    Text(text = pageResources.getString(R.string.i18n_pages_close))
                }
            },
        )
    }

    var showShareAppDlg by vm.showShareAppDlgFlow.asMutableState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val checkUpdating by mainVm.updateStatus.checkUpdatingFlow.collectAsState()

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_about)) },
                actions = {
                    PerfIconButton(
                        imageVector = PerfIcon.Share,
                        contentDescription = pageResources.getString(R.string.about_apk),
                        onClick = { showShareAppDlg = true },
                    )
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = contentPadding.calculateTopPadding() + 8.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
            ) {
                AboutBrandHeroCard(
                    onLogoTap = { toast(context.getString(R.string.app_motto)) },
                    onBuildDetailsClick = { showInfoDlg = true },
                    onDiagnosticsClick = { mainVm.showShareLogDlgFlow.value = true },
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                )

                // Section 1: Offline reading & compliance
                SettingsSectionHeaderRow(title = pageResources.getString(R.string.about_section_legal))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    OfflineDocument.entries.forEachIndexed { index, item ->
                        if (index > 0) {
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                        }
                        val (icon, tone) = when (item) {
                            OfflineDocument.Privacy -> PerfIcon.VerifiedUser to SettingsTone.Green
                            OfflineDocument.Terms -> PerfIcon.FormatListBulleted to SettingsTone.Blue
                            OfflineDocument.Changes -> PerfIcon.History to SettingsTone.Teal
                            OfflineDocument.Licenses -> PerfIcon.Subscriptions to SettingsTone.Indigo
                        }
                        SettingItem(
                            title = pageResources.getString(item.title),
                            leadingContent = {
                                SettingsIconBadge(imageVector = icon, tone = tone)
                            },
                            trailingContent = if (item == OfflineDocument.Changes) {
                                {
                                    SettingsStatusPill(
                                        text = META.versionName,
                                        tone = SettingsTone.Neutral,
                                        tabularNumbers = true,
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = { document = item },
                        )
                    }
                }

                // Section 2: Open source & guides
                SettingsSectionHeaderRow(title = pageResources.getString(R.string.about_section_project))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_source_code),
                        imageVector = PerfIcon.OpenInNew,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Api, tone = SettingsTone.Indigo)
                        },
                        onClick = { mainVm.openUrl(REPOSITORY_URL) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.website_visit),
                        imageVector = PerfIcon.OpenInNew,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Home, tone = SettingsTone.Teal)
                        },
                        onClick = { mainVm.openUrl(site) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_user_guide),
                        imageVector = PerfIcon.OpenInNew,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Subscriptions, tone = SettingsTone.Blue)
                        },
                        onClick = { mainVm.openUrl(ProjectLinks.GUIDE) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.support_start),
                        imageVector = PerfIcon.OpenInNew,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.CenterFocusWeak, tone = SettingsTone.Green)
                        },
                        onClick = { mainVm.openUrl("${site}start/") },
                    )
                }

                // Section 3: Feedback & support triage
                SettingsSectionHeaderRow(title = pageResources.getString(R.string.i18n_pages_feedback))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingsCalloutBanner(
                        text = pageResources.getString(R.string.no_public_zip),
                        tone = SettingsTone.Orange,
                        icon = PerfIcon.WarningAmber,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                    )
                    val supportLinks = listOf(
                        Triple(R.string.support_discuss, "$REPOSITORY_URL/discussions", PerfIcon.HelpOutline to SettingsTone.Blue),
                        Triple(R.string.support_search, ISSUES_URL, PerfIcon.Search to SettingsTone.Neutral),
                        Triple(R.string.i18n_pages_report_an_issue, "$ISSUES_URL/new?template=bug_report.yml", PerfIcon.WarningAmber to SettingsTone.Orange),
                        Triple(R.string.support_feature, "$ISSUES_URL/new?template=feature_request.yml", PerfIcon.Eco to SettingsTone.Green),
                        Triple(R.string.support_private, "$REPOSITORY_URL/security/advisories/new", PerfIcon.Lock to SettingsTone.Red),
                    )
                    supportLinks.forEachIndexed { index, (labelRes, url, badge) ->
                        if (index > 0) {
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                        }
                        SettingItem(
                            title = pageResources.getString(labelRes),
                            imageVector = PerfIcon.OpenInNew,
                            leadingContent = {
                                SettingsIconBadge(imageVector = badge.first, tone = badge.second)
                            },
                            onClick = { mainVm.openUrl(url) },
                        )
                    }
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_export_logs),
                        imageVector = PerfIcon.KeyboardArrowRight,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Share, tone = SettingsTone.Indigo)
                        },
                        onClick = { mainVm.showShareLogDlgFlow.value = true },
                    )
                }

                // Section 4: Distribution & updates
                SettingsSectionHeaderRow(title = pageResources.getString(R.string.about_section_distribution))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_check_for_updates),
                        subtitle = pageResources.getString(R.string.stable_check_hint),
                        imageVector = null,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Autorenew, tone = SettingsTone.Blue)
                        },
                        trailingContent = {
                            RotatingLoadingIcon(loading = checkUpdating)
                        },
                        onClick = { mainVm.updateStatus.checkUpdate(true) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_swipegap_releases),
                        subtitle = pageResources.getString(R.string.stable_updates),
                        imageVector = PerfIcon.OpenInNew,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Download, tone = SettingsTone.Teal)
                        },
                        onClick = { mainVm.openUrl(RELEASES_PAGE_URL) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.about_apk),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Share, tone = SettingsTone.Green)
                        },
                        onClick = { showShareAppDlg = true },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.support_site),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.OpenInNew, tone = SettingsTone.Indigo)
                        },
                        onClick = {
                            context.tryStartActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, site)
                                    },
                                    pageResources.getString(R.string.support_site),
                                )
                            )
                        },
                    )
                }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + EmptyHeight * 0.5f))
            }
        }
    }

    if (showShareAppDlg) {
        TextListDialog(
            onDismiss = { showShareAppDlg = false },
            textList = listOf(
                pageResources.getString(R.string.i18n_pages_share_to_another_app) to mainVm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    context.shareFile(getShareApkFile(), pageResources.getString(R.string.i18n_pages_share_installer))
                },
                pageResources.getString(R.string.i18n_pages_save_to_downloads) to mainVm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    context.saveFileToDownloads(getShareApkFile())
                },
                pageResources.getString(R.string.i18n_pages_swipegap_releases) to {
                    mainVm.openUrl(RELEASES_PAGE_URL)
                },
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutBrandHeroCard(
    onLogoTap: () -> Unit,
    onBuildDetailsClick: () -> Unit,
    onDiagnosticsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val dark = LocalDarkTheme.current
    val mintColor = colorResource(R.color.swipegap_mint)
    val glowBrush = remember(dark, mintColor) {
        Brush.verticalGradient(
            colors = listOf(
                mintColor.copy(alpha = if (dark) 0.14f else 0.16f),
                Color.Transparent,
            ),
        )
    }

    LiquidGlassGroupedCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(glowBrush)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SwipeGapHeroLogo(onTap = onLogoTap)

            Text(
                text = META.appName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SettingsStatusPill(
                    text = resources.getString(R.string.about_version_badge, META.versionName, META.versionCode),
                    tone = SettingsTone.Teal,
                    tabularNumbers = true,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = resources.getString(R.string.about_build),
                            onClick = throttle(fn = onBuildDetailsClick),
                        ),
                )
                SettingsStatusPill(
                    text = resources.getString(R.string.channel_direct),
                    tone = SettingsTone.Neutral,
                )
            }

            Text(
                text = resources.getString(R.string.app_motto),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(2.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassTonalButton(
                    onClick = throttle(fn = onBuildDetailsClick),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Info,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(text = resources.getString(R.string.about_build))
                }
                LiquidGlassTonalButton(
                    onClick = throttle(fn = onDiagnosticsClick),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Share,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(text = resources.getString(R.string.about_diagnostics_short))
                }
            }
        }
    }
}

@Composable
private fun SwipeGapHeroLogo(
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val view = LocalView.current
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val bgTint = colorResource(R.color.ic_launcher_background_tint)
    val mintTint = colorResource(R.color.swipegap_mint)
    val logoShape = RoundedCornerShape(18.dp)
    val actionLabel = resources.getString(R.string.about_logo_action)

    var pulseTrigger by remember { mutableIntStateOf(0) }
    var atEnd by remember { mutableStateOf(false) }
    val animation = AnimatedImageVector.animatedVectorResource(id = R.drawable.ic_anim_logo)
    val painter = rememberAnimatedVectorPainter(animation, atEnd)

    LaunchedEffect(pulseTrigger, reduceMotion) {
        if (reduceMotion) {
            atEnd = false
            return@LaunchedEffect
        }
        if (pulseTrigger > 0) {
            atEnd = true
            delay(animation.totalDuration.toLong())
            atEnd = false
        }
    }

    Box(
        modifier = modifier
            .size(68.dp)
            .clip(logoShape)
            .background(bgTint)
            .border(
                border = BorderStroke(1.dp, mintTint.copy(alpha = 0.42f)),
                shape = logoShape,
            )
            .semantics { contentDescription = actionLabel }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = actionLabel,
                onClick = throttle {
                    LiquidGlassHaptics.softTap(view)
                    if (!reduceMotion) {
                        pulseTrigger++
                    }
                    onTap()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(44.dp),
            painter = painter,
            contentDescription = null,
            tint = mintTint,
        )
    }
}

@Composable
private fun BuildInfoItem(
    label: String,
    value: String,
    tabularNumbers: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.let { base ->
                if (tabularNumbers) base.copy(fontFeatureSettings = "tnum") else base
            },
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
