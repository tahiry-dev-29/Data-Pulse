package com.example.feature.about

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.DataPulseTheme
import com.example.core.util.AppVersionInfo
import com.example.core.util.ExternalLinkLauncher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AboutScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun versionBadge_displaysBuildConfigVersionAndCode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = AppVersionInfo.fromBuildConfig()
        assertEquals("0.1.0", BuildConfig.VERSION_NAME)
        val expected = context.getString(R.string.about_version_format, info.versionName)

        composeTestRule.setContent {
            DataPulseTheme {
                AboutScreen(
                    onBack = {},
                    onShowMessage = {},
                    versionInfo = info,
                    openUrl = { true },
                    sendEmail = { _, _, _ -> true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(expected).assertIsDisplayed()
    }

    @Test
    fun developerLinks_openExpectedUrls() {
        val openedUrls = mutableListOf<String>()
        composeTestRule.setContent {
            DataPulseTheme {
                AboutScreen(
                    onBack = {},
                    onShowMessage = {},
                    openUrl = { url ->
                        openedUrls.add(url)
                        true
                    },
                    sendEmail = { _, _, _ -> true }
                )
            }
        }
        composeTestRule.waitForIdle()

        listOf(
            "about_link_portfolio" to AboutConstants.PORTFOLIO_URL,
            "about_link_github" to AboutConstants.GITHUB_URL,
            "about_link_linkedin" to AboutConstants.LINKEDIN_URL
        ).forEach { (tag, expectedUrl) ->
            composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).performClick()
            composeTestRule.waitForIdle()
            assertTrue("Expected $expectedUrl in $openedUrls", openedUrls.contains(expectedUrl))
        }
    }

    @Test
    fun supportEmailRows_prefillRecipientSubjectAndDiagnostics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val info = AppVersionInfo(versionName = "0.1.0", versionCode = 1, osRelease = "15", sdkInt = 35)
        val sent = mutableListOf<Triple<String, String, String>>()

        composeTestRule.setContent {
            DataPulseTheme {
                AboutScreen(
                    onBack = {},
                    onShowMessage = {},
                    versionInfo = info,
                    openUrl = { true },
                    sendEmail = { to, subject, body ->
                        sent.add(Triple(to, subject, body))
                        true
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("about_row_support_email"))
        composeTestRule.onNodeWithTag("about_row_support_email").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, sent.size)
        val (to, subject, body) = sent.first()
        assertEquals(AboutConstants.SUPPORT_EMAIL, to)
        assertEquals(
            context.getString(R.string.about_email_support_subject, appName, info.versionName),
            subject
        )
        assertTrue(body.contains("0.1.0"))
        assertTrue(body.contains("Android: 15"))
    }

    @Test
    fun linkAndEmailFailures_showErrorMessageInsteadOfCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val messages = mutableListOf<String>()

        composeTestRule.setContent {
            DataPulseTheme {
                AboutScreen(
                    onBack = {},
                    onShowMessage = { messages.add(it) },
                    openUrl = { false },
                    sendEmail = { _, _, _ -> false }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("about_link_portfolio"))
        composeTestRule.onNodeWithTag("about_link_portfolio").performClick()
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("about_row_support_email"))
        composeTestRule.onNodeWithTag("about_row_support_email").performClick()
        composeTestRule.waitForIdle()

        assertEquals(
            listOf(
                context.getString(R.string.about_error_open_link),
                context.getString(R.string.about_error_open_email)
            ),
            messages
        )
    }

    @Test
    fun externalLinkLauncher_rejectsUnsafeSchemesAndHandlesMissingApps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(ExternalLinkLauncher.openUrl(context, "javascript:alert(1)"))
        assertFalse(ExternalLinkLauncher.openUrl(context, "not a url"))
        // Robolectric default PackageManager has no registered email or browser apps
        assertFalse(ExternalLinkLauncher.openUrl(context, AboutConstants.PORTFOLIO_URL))
        assertFalse(
            ExternalLinkLauncher.sendEmail(
                context = context,
                recipient = AboutConstants.SUPPORT_EMAIL,
                subject = "Support Data Pulse 0.1.0",
                body = "Diagnostics"
            )
        )
        val diag = ExternalLinkLauncher.buildDiagnosticBody(
            appName = "Data Pulse",
            versionInfo = AppVersionInfo("0.1.0", 1, "15", 35)
        )
        assertTrue(diag.contains("Data Pulse: 0.1.0 (Build 1)"))
        assertTrue(diag.contains("Android: 15 (API 35)"))
    }

    @Test
    fun externalLinkLauncher_routesHttpsLinksToDefaultBrowserWhenAvailable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowPm = org.robolectric.Shadows.shadowOf(context.packageManager)
        val browserFilter = android.content.IntentFilter(android.content.Intent.ACTION_VIEW).apply {
            addCategory(android.content.Intent.CATEGORY_DEFAULT)
            addCategory(android.content.Intent.CATEGORY_BROWSABLE)
            addDataScheme("https")
        }
        val component = android.content.ComponentName("org.mozilla.firefox", "org.mozilla.firefox.App")
        shadowPm.addActivityIfNotPresent(component)
        shadowPm.addIntentFilterForActivity(component, browserFilter)

        assertTrue(ExternalLinkLauncher.openUrl(context, AboutConstants.GITHUB_URL))
        val launched = org.robolectric.Shadows.shadowOf(context as android.app.Application).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_VIEW, launched.action)
        assertEquals(AboutConstants.GITHUB_URL, launched.dataString)
        assertTrue(launched.categories.contains(android.content.Intent.CATEGORY_BROWSABLE))
    }
}
