package com.example.feature.about

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.CircularBorderedIconButton
import com.example.core.util.AppVersionInfo
import com.example.core.util.ExternalLinkLauncher

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    versionInfo: AppVersionInfo = remember { AppVersionInfo.fromBuildConfig() },
    openUrl: (String) -> Boolean = run {
        val ctx = LocalContext.current
        { url -> ExternalLinkLauncher.openUrl(ctx, url) }
    },
    sendEmail: (recipient: String, subject: String, body: String) -> Boolean = run {
        val ctx = LocalContext.current
        { to, subject, body -> ExternalLinkLauncher.sendEmail(ctx, to, subject, body) }
    }
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val linkErrorMsg = stringResource(R.string.about_error_open_link)
    val emailErrorMsg = stringResource(R.string.about_error_open_email)
    val supportSubject = stringResource(R.string.about_email_support_subject, appName, versionInfo.versionName)
    val bugSubject = stringResource(R.string.about_email_bug_subject, appName, versionInfo.versionName)
    val featureSubject = stringResource(R.string.about_email_feature_subject, appName, versionInfo.versionName)
    val diagBody = remember(appName, versionInfo) {
        ExternalLinkLauncher.buildDiagnosticBody(appName, versionInfo)
    }

    var showFaq by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    val licenses = remember(context) { LicenseAssetLoader.load(context) }

    fun launchUrl(url: String) {
        if (!openUrl(url)) onShowMessage(linkErrorMsg)
    }

    fun launchEmail(subject: String) {
        if (!sendEmail(AboutConstants.SUPPORT_EMAIL, subject, diagBody)) {
            onShowMessage(emailErrorMsg)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularBorderedIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    onClick = onBack,
                    modifier = Modifier.testTag("about_back_button")
                )
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

        Box(modifier = Modifier.fillMaxSize().weight(1f)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                item(key = "hero") {
                    AboutHeroCard(versionInfo = versionInfo)
                }

                item(key = "changelog") {
                    val bulletLines = stringResource(R.string.about_changelog_items)
                        .lines()
                        .map { it.removePrefix("•").trim() }
                        .filter { it.isNotEmpty() }
                    AboutSectionCard(title = stringResource(R.string.about_section_changelog)) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.about_changelog_headline, versionInfo.versionName),
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                bulletLines.forEach { line ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 14.sp,
                                                lineHeight = 20.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "developer") {
                    AboutSectionCard(title = stringResource(R.string.about_section_developer)) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = AboutConstants.DEVELOPER_NAME,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.about_developer_role),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = AboutConstants.DEVELOPER_LOCATION,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.Language,
                            title = stringResource(R.string.about_portfolio),
                            subtitle = AboutConstants.PORTFOLIO_URL,
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tag = "about_link_portfolio",
                            onClick = { launchUrl(AboutConstants.PORTFOLIO_URL) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.Code,
                            title = stringResource(R.string.about_github),
                            subtitle = AboutConstants.GITHUB_URL,
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tag = "about_link_github",
                            onClick = { launchUrl(AboutConstants.GITHUB_URL) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            iconPainter = painterResource(id = R.drawable.ic_linkedin),
                            title = stringResource(R.string.about_linkedin),
                            subtitle = "linkedin.com/in/tahirinirina-kevin-randriamalala",
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tag = "about_link_linkedin",
                            onClick = { launchUrl(AboutConstants.LINKEDIN_URL) }
                        )
                    }
                }

                item(key = "support") {
                    AboutSectionCard(title = stringResource(R.string.about_section_support)) {
                        AboutLinkRow(
                            icon = Icons.AutoMirrored.Outlined.HelpOutline,
                            title = stringResource(R.string.about_faq_title),
                            tag = "about_row_faq",
                            onClick = { showFaq = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.Email,
                            title = stringResource(R.string.about_contact_support),
                            subtitle = AboutConstants.SUPPORT_EMAIL,
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tag = "about_row_support_email",
                            onClick = { launchEmail(supportSubject) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.BugReport,
                            title = stringResource(R.string.about_report_bug),
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tag = "about_row_report_bug",
                            onClick = { launchEmail(bugSubject) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.Lightbulb,
                            title = stringResource(R.string.about_suggest_improvement),
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tag = "about_row_suggest_improvement",
                            onClick = { launchEmail(featureSubject) }
                        )
                    }
                }

                item(key = "legal") {
                    AboutSectionCard(title = stringResource(R.string.about_section_legal)) {
                        AboutLinkRow(
                            icon = Icons.Outlined.Policy,
                            title = stringResource(R.string.about_privacy_policy),
                            tag = "about_row_privacy",
                            onClick = { showPrivacy = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.Description,
                            title = stringResource(R.string.about_terms_of_use),
                            tag = "about_row_terms",
                            onClick = { showTerms = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.AutoMirrored.Outlined.LibraryBooks,
                            title = stringResource(R.string.about_licenses_title),
                            tag = "about_row_licenses",
                            onClick = { showLicenses = true }
                        )
                    }
                }

                item(key = "copyright") {
                    Text(
                        text = stringResource(R.string.about_copyright),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (showFaq) AboutFaqDialog(onDismiss = { showFaq = false })
    if (showPrivacy) {
        AboutTextDialog(
            title = stringResource(R.string.about_privacy_policy),
            body = stringResource(R.string.about_privacy_body),
            onDismiss = { showPrivacy = false }
        )
    }
    if (showTerms) {
        AboutTextDialog(
            title = stringResource(R.string.about_terms_of_use),
            body = stringResource(R.string.about_terms_body),
            onDismiss = { showTerms = false }
        )
    }
    if (showLicenses) {
        AboutLicensesDialog(
            licenses = licenses,
            onOpenUrl = ::launchUrl,
            onDismiss = { showLicenses = false }
        )
    }
}
