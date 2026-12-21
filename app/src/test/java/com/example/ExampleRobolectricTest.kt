package com.example

import android.content.Context
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.input.ImeAction
import androidx.test.core.app.ApplicationProvider
import com.example.data.FdroidRepoRepository
import com.example.data.SettingsRepository
import com.example.model.AppThemeMode
import com.example.model.RepoApp
import com.example.model.RepoAppVersion
import com.example.model.RepoConfig
import com.example.model.RepoFilterSortUtil
import com.example.model.RepoSortMode
import com.example.model.ServerSettings
import com.example.model.SortMode
import com.example.model.UiFormFactorMode
import com.example.model.WebDavServerProfile
import android.app.Activity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.example.model.InstalledAppInfo
import com.example.model.InstalledStoreStatus
import coil.ImageLoader
import com.example.data.DeviceAppManager
import com.example.data.StoreRepository
import com.example.data.WebDavClient
import com.example.model.BackupTimestampUtil
import com.example.model.ExternalAppStore
import com.example.model.FavoriteAppEntry
import com.example.model.FavoritesUtil
import com.example.model.InstalledAppPermission
import com.example.model.PermissionLabelUtil
import com.example.model.StoreApp
import com.example.model.StoreFilterMode
import com.example.model.StoreVersion
import com.example.ui.MainUiState
import com.example.ui.components.TvAdaptiveOutlinedTextField
import com.example.ui.components.rememberTvKeyboardActions
import com.example.ui.components.tvTextFieldExit
import com.example.model.RepoSubTab
import com.example.model.RepoUpdateCandidate
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.InstalledAppDetailScreen
import com.example.ui.screens.InstalledAppsScreen
import com.example.ui.screens.RepoAppDetailScreen
import com.example.ui.screens.RepositoriesScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.StoreScreen
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.data.UpdateNotificationManager
import com.example.model.PendingInstallRecord
import com.example.model.RepoBatchPhase
import com.example.model.RepoBatchUpdateState
import com.example.model.RepoUpdateDownloadStatus
import com.example.model.RepoUpdateItemState
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.example.model.GitHubRepoProject
import com.example.model.GitHubReposUtil
import com.example.model.InstalledAppOriginHint
import com.example.model.RepoApkAsset
import com.example.model.RepoSignatureUtil
import com.example.model.RepoVersionCompareUtil
import com.example.ui.screens.AddGitHubRepoDialog
import com.example.ui.screens.RepositoriesManagerDialog
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import android.net.Uri
import com.example.data.RepoSyncService
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun resetFileProviderCache() {
        androidx.core.content.FileProvider::class.java.declaredFields.forEach { field ->
            if (java.lang.reflect.Modifier.isStatic(field.modifiers) &&
                MutableMap::class.java.isAssignableFrom(field.type)
            ) {
                runCatching {
                    field.isAccessible = true
                    (field.get(null) as? MutableMap<*, *>)?.clear()
                }
            }
        }
    }

    @Test
    fun `app name matches wdAndroidStore`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("wdAndroidStore", appName)
    }

    @Test
    fun `export and import json preserves names values and types`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        val original = ServerSettings(
            activeServerId = "srv2",
            servers = listOf(
                WebDavServerProfile(
                    id = "default",
                    name = "Casa",
                    activeRootUrl = "http://192.168.1.116/dav/store/android/",
                    rootUrls = listOf(
                        "http://192.168.1.116/dav/store/android/",
                        "http://192.168.1.116/dav/store/invitado/"
                    ),
                    username = "admin",
                    password = "secret"
                ),
                WebDavServerProfile(
                    id = "srv2",
                    name = "Nube",
                    activeRootUrl = "https://dav.example.com/apps/",
                    rootUrls = listOf("https://dav.example.com/apps/"),
                    username = "user2",
                    password = "pw2"
                )
            ),
            themeMode = AppThemeMode.LIGHT,
            uiMode = UiFormFactorMode.TV,
            storeSortMode = SortMode.NAME_ASC,
            installedSortMode = SortMode.SIZE_DESC,
            hasRequestedInitialPermissions = true
        )

        val json = repo.exportSettingsToJson(original)
        val result = repo.importSettingsFromJson(json)
        assertTrue(result.isSuccess)
        val imported = result.getOrThrow()
        assertEquals(original, imported)
        assertEquals(original, repo.getSettings())
    }

    @Test
    fun `invalid json or wrong types do not modify existing settings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.saveServerCredentials("http://192.168.1.116/dav/store/android/", "alice", "1234")
        val before = repo.getSettings()

        // Malformed JSON
        assertTrue(repo.importSettingsFromJson("{broken").isFailure)
        // Trailing text
        val validJson = repo.exportSettingsToJson(before)
        assertTrue(repo.importSettingsFromJson("$validJson extra").isFailure)
        // Wrong type: boolean passed as string
        val wrongBoolType = validJson.replace(": false", ": \"false\"").replace(": true", ": \"true\"")
        assertTrue(repo.importSettingsFromJson(wrongBoolType).isFailure)

        assertEquals(before, repo.getSettings())
    }

    @Test
    fun `allMoveDestinations includes current server other roots and other servers`() {
        val settings = ServerSettings(
            activeServerId = "s1",
            servers = listOf(
                WebDavServerProfile(
                    id = "s1",
                    name = "Principal",
                    activeRootUrl = "http://192.168.1.116/dav/a/",
                    rootUrls = listOf("http://192.168.1.116/dav/a/", "http://192.168.1.116/dav/b/")
                ),
                WebDavServerProfile(
                    id = "s2",
                    name = "Remoto",
                    activeRootUrl = "https://other.dav/x/",
                    rootUrls = listOf("https://other.dav/x/", "https://other.dav/y/")
                )
            )
        )

        val destinations = settings.allMoveDestinations()
        assertEquals(3, destinations.size)
        assertTrue(destinations[0].isSameServer)
        assertEquals("http://192.168.1.116/dav/b/", destinations[0].rootUrl)
        assertEquals("s2", destinations[1].serverId)
        assertEquals("s2", destinations[2].serverId)
    }

    @Test
    fun `default repositories include fdroid and izzyondroid and deleting them persists`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)

        val initial = settingsRepo.getSettings()
        assertEquals(2, initial.repositories.size)
        assertTrue(initial.repositories.any { it.id == "fdroid_official" && it.name == "F-Droid" })
        assertTrue(initial.repositories.any { it.id == "izzyondroid" && it.name == "IzzyOnDroid" })
        assertEquals(RepoSortMode.RECENTLY_UPDATED, initial.repoSortMode)
        assertFalse(initial.unattendedInstallEnabled)

        // Delete F-Droid and IzzyOnDroid and verify they stay deleted
        settingsRepo.removeRepository("fdroid_official")
        settingsRepo.removeRepository("izzyondroid")
        assertTrue(settingsRepo.getSettings().repositories.isEmpty())

        // Add custom repo & enable unattended install
        val added = settingsRepo.addRepository("Mi Repo", "https://example.org/fdroid/repo/")
        settingsRepo.setUnattendedInstallEnabled(true)
        settingsRepo.setRepoSortMode(RepoSortMode.NAME_ASC)

        val updated = settingsRepo.getSettings()
        assertEquals(1, updated.repositories.size)
        assertEquals(added.id, updated.repositories.first().id)
        assertEquals("https://example.org/fdroid/repo", updated.repositories.first().normalizedBaseUrl)
        assertTrue(updated.unattendedInstallEnabled)
        assertEquals(RepoSortMode.NAME_ASC, updated.repoSortMode)
    }

    @Test
    fun `fdroid index v1 parser extracts versions screenshots links and permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repoClient = FdroidRepoRepository(context)
        val repoCfg = RepoConfig(
            id = "izzy",
            name = "IzzyOnDroid",
            url = "https://apt.izzysoft.de/fdroid/repo"
        )
        val sampleJson = """
            {
              "repo": { "description": "IzzyOnDroid F-Droid Repo" },
              "apps": [
                {
                  "packageName": "org.example.app",
                  "name": "Example App",
                  "summary": "Short summary",
                  "description": "<p>Full description</p>",
                  "icon": "org.example.app.10.png",
                  "authorName": "Dev",
                  "license": "GPL-3.0-only",
                  "sourceCode": "https://github.com/example/app",
                  "webSite": "https://example.org",
                  "issueTracker": "https://github.com/example/app/issues",
                  "added": 1700000000000,
                  "lastUpdated": 1710000000000,
                  "localized": {
                    "es-ES": {
                      "name": "App Ejemplo",
                      "summary": "Resumen corto",
                      "phoneScreenshots": ["1.png", "2.png"]
                    }
                  }
                }
              ],
              "packages": {
                "org.example.app": [
                  {
                    "apkName": "org.example.app_10.apk",
                    "versionName": "1.0",
                    "versionCode": 10,
                    "size": 1048576,
                    "minSdkVersion": 24,
                    "added": 1700000000000,
                    "uses-permission": [["android.permission.INTERNET", null]]
                  },
                  {
                    "apkName": "org.example.app_20.apk",
                    "versionName": "2.0",
                    "versionCode": 20,
                    "size": 2097152,
                    "minSdkVersion": 26,
                    "added": 1710000000000,
                    "uses-permission": [["android.permission.INTERNET", null], ["android.permission.CAMERA", null]]
                  }
                ]
              }
            }
        """.trimIndent()

        val (apps, desc) = repoClient.parseIndexV1Stream(
            ByteArrayInputStream(sampleJson.toByteArray(Charsets.UTF_8)),
            repoCfg
        )
        assertEquals("IzzyOnDroid F-Droid Repo", desc)
        assertEquals(1, apps.size)
        val app = apps.first()
        assertEquals("App Ejemplo", app.name)
        assertEquals("Resumen corto", app.summary)
        assertEquals("Full description", app.description)
        assertEquals("https://github.com/example/app", app.sourceCodeUrl)
        assertEquals(2, app.screenshots.size)
        assertEquals(2, app.versions.size)
        assertEquals(20L, app.latest.versionCode)
        assertEquals("2.0", app.latest.versionName)
        assertEquals(2, app.latest.permissions.size)
        assertEquals(10L, app.versions[1].versionCode)
    }

    @Test
    fun `libretranslate settings normalize endpoint persist and roundtrip in json`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)

        assertEquals("http://192.168.1.116:5001/translate", repo.getSettings().libreTranslateEndpoint())

        repo.setLibreTranslateConfig("192.168.1.116:5001/translate/", "secret-key-123")
        val updated = repo.getSettings()
        assertEquals("http://192.168.1.116:5001/", updated.libreTranslateUrl)
        assertEquals("http://192.168.1.116:5001/translate", updated.libreTranslateEndpoint())
        assertEquals("secret-key-123", updated.libreTranslateApiKey)

        val exported = repo.exportSettingsToJson(updated)
        val imported = repo.importSettingsFromJson(exported).getOrThrow()
        assertEquals(updated, imported)
    }

    @Test
    fun `navigation labels match Repositorios wdStore Instaladas`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Repositorios", context.getString(R.string.nav_repositories))
        assertEquals("wdStore", context.getString(R.string.nav_store))
        assertEquals("Instaladas", context.getString(R.string.nav_installed))
    }

    @Test
    fun `repo filter and sort util orders consistently for prev next navigation`() {
        val v1 = RepoAppVersion(
            versionName = "1.0",
            versionCode = 1,
            apkName = "a.apk",
            apkUrl = "https://x/a.apk",
            sizeBytes = 100L,
            addedMillis = 100L
        )
        val appA = RepoApp(
            key = "fdroid_official:org.a",
            repoId = "fdroid_official",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "org.a",
            name = "Zeta",
            summary = "Alpha tool",
            description = "",
            iconUrl = null,
            fallbackIconUrl = null,
            authorName = "Dev",
            license = "MIT",
            categories = emptyList(),
            sourceCodeUrl = "",
            webSiteUrl = "",
            issueTrackerUrl = "",
            changelogUrl = "",
            donateUrl = "",
            addedMillis = 100L,
            lastUpdatedMillis = 300L,
            screenshots = emptyList(),
            versions = listOf(v1),
            latest = v1
        )
        val appB = appA.copy(
            key = "izzyondroid:org.b",
            repoId = "izzyondroid",
            repoName = "IzzyOnDroid",
            packageName = "org.b",
            name = "Alpha",
            addedMillis = 400L,
            lastUpdatedMillis = 200L
        )
        val sortedByName = RepoFilterSortUtil.filterAndSortExplore(
            apps = listOf(appA, appB),
            query = "",
            sourceId = null,
            sortMode = RepoSortMode.NAME_ASC
        )
        assertEquals(listOf("org.b", "org.a"), sortedByName.map { it.packageName })

        val filteredBySource = RepoFilterSortUtil.filterAndSortExplore(
            apps = listOf(appA, appB),
            query = "alpha",
            sourceId = "izzyondroid",
            sortMode = RepoSortMode.RECENTLY_UPDATED
        )
        assertEquals(listOf("org.b"), filteredBySource.map { it.packageName })
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tvTextFieldExit advances focus through credentials on Enter DpadDown and IME Next`() {
        composeTestRule.setContent {
            var url by remember { mutableStateOf("http://192.168.1.116/dav/") }
            var user by remember { mutableStateOf("") }
            var pass by remember { mutableStateOf("") }
            val urlFocus = remember { FocusRequester() }
            val userFocus = remember { FocusRequester() }
            val passFocus = remember { FocusRequester() }
            val saveFocus = remember { FocusRequester() }

            Column {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = rememberTvKeyboardActions(isFinalField = false, nextFocusRequester = userFocus),
                    modifier = Modifier
                        .focusRequester(urlFocus)
                        .tvTextFieldExit(isFinalField = false, nextFocusRequester = userFocus)
                        .testTag("tv_url")
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = rememberTvKeyboardActions(isFinalField = false, nextFocusRequester = passFocus),
                    modifier = Modifier
                        .focusRequester(userFocus)
                        .tvTextFieldExit(isFinalField = false, nextFocusRequester = passFocus, previousFocusRequester = urlFocus)
                        .testTag("tv_user")
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = rememberTvKeyboardActions(isFinalField = true, nextFocusRequester = saveFocus),
                    modifier = Modifier
                        .focusRequester(passFocus)
                        .tvTextFieldExit(isFinalField = true, nextFocusRequester = saveFocus, previousFocusRequester = userFocus)
                        .testTag("tv_pass")
                )
                Button(
                    onClick = {},
                    modifier = Modifier
                        .focusRequester(saveFocus)
                        .testTag("tv_save")
                ) {
                    Text("Guardar")
                }
            }
        }

        // Focus URL input, press hardware/TV Enter -> advances to Usuario
        composeTestRule.onNodeWithTag("tv_url").performClick()
        composeTestRule.onNodeWithTag("tv_url").assertIsFocused()
        composeTestRule.onNodeWithTag("tv_url").performKeyInput { pressKey(Key.Enter) }
        composeTestRule.onNodeWithTag("tv_user").assertIsFocused()

        // Press IME Next on Usuario -> advances to Contraseña
        composeTestRule.onNodeWithTag("tv_user").performImeAction()
        composeTestRule.onNodeWithTag("tv_pass").assertIsFocused()

        // Press D-pad Down on Contraseña -> advances out to Guardar button
        composeTestRule.onNodeWithTag("tv_pass").performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.onNodeWithTag("tv_save").assertIsFocused()
    }

    @Test
    fun `tvAdaptiveOutlinedTextField confirms URL on IME_ACTION_DONE closes dialog and advances focus`() {
        var latestUrl = ""
        var latestUser = ""

        composeTestRule.setContent {
            var url by remember { mutableStateOf("http://192.168.1.116/dav/") }
            var user by remember { mutableStateOf("") }
            val urlFocus = remember { FocusRequester() }
            val userFocus = remember { FocusRequester() }
            val saveFocus = remember { FocusRequester() }

            Column {
                TvAdaptiveOutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        latestUrl = it
                    },
                    label = "URL del servidor WebDAV",
                    isTvMode = true,
                    imeAction = ImeAction.Next,
                    focusRequester = urlFocus,
                    nextFocusRequester = userFocus,
                    testTagName = "tv_adaptive_url"
                )
                TvAdaptiveOutlinedTextField(
                    value = user,
                    onValueChange = {
                        user = it
                        latestUser = it
                    },
                    label = "Usuario WebDAV",
                    isTvMode = true,
                    imeAction = ImeAction.Done,
                    focusRequester = userFocus,
                    nextFocusRequester = saveFocus,
                    testTagName = "tv_adaptive_user"
                )
                Button(
                    onClick = {},
                    modifier = Modifier
                        .focusRequester(saveFocus)
                        .testTag("tv_adaptive_save")
                ) {
                    Text("Guardar")
                }
            }
        }

        // Open TV editor dialog for URL
        composeTestRule.onNodeWithTag("tv_adaptive_url").performClick()
        composeTestRule.onNodeWithTag("tv_text_entry_dialog").assertIsDisplayed()

        // Find the active EditText inside the dialog window and trigger IME_ACTION_DONE (TV Enter/Listo)
        composeTestRule.runOnIdle {
            val editText = findAllWindowEditTexts().firstOrNull()
            assertTrue("Expected EditText inside TV text entry dialog", editText != null)
            editText!!.setText("http://192.168.1.250/dav/")
            editText.onEditorAction(EditorInfo.IME_ACTION_DONE)
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tv_text_entry_dialog").assertDoesNotExist()
        assertEquals("http://192.168.1.250/dav/", latestUrl)
        composeTestRule.onNodeWithText("http://192.168.1.250/dav/").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tv_adaptive_user").assertIsFocused()

        // Open TV editor dialog for Usuario and confirm via "Aceptar"
        composeTestRule.onNodeWithTag("tv_adaptive_user").performClick()
        composeTestRule.onNodeWithTag("tv_text_entry_dialog").assertIsDisplayed()
        composeTestRule.runOnIdle {
            val editText = findAllWindowEditTexts().firstOrNull()
            assertTrue(editText != null)
            editText!!.setText("tv_admin")
        }
        composeTestRule.onNodeWithTag("tv_text_entry_confirm").performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tv_text_entry_dialog").assertDoesNotExist()
        assertEquals("tv_admin", latestUser)
        composeTestRule.onNodeWithTag("tv_adaptive_save").assertIsFocused()
    }

    private fun findAllWindowEditTexts(): List<EditText> {
        val wmGlobalClass = Class.forName("android.view.WindowManagerGlobal")
        val getInstance = wmGlobalClass.getMethod("getInstance")
        val wmInstance = getInstance.invoke(null)
        val viewsField = wmGlobalClass.getDeclaredField("mViews").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val rootViews = viewsField.get(wmInstance) as? List<android.view.View> ?: emptyList()
        val found = mutableListOf<EditText>()
        fun walk(v: android.view.View) {
            if (v is EditText && v.isShown) {
                found.add(v)
            } else if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    walk(v.getChildAt(i))
                }
            }
        }
        rootViews.asReversed().forEach(::walk)
        return found
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `settingsDialog in TV mode exits URL on Enter and allows D-pad navigation to select Probar and Guardar`() {
        var testedUrl: String? = null
        var savedUrl: String? = null
        var dismissed = false

        val initialState = MainUiState(
            settings = ServerSettings(
                uiMode = UiFormFactorMode.TV
            )
        )

        composeTestRule.setContent {
            SettingsDialog(
                uiState = initialState,
                onDismiss = { dismissed = true },
                onTestConnection = { u, _, _ -> testedUrl = u },
                onSaveServer = { u, _, _ -> savedUrl = u },
                onSelectServer = {},
                onAddServer = { _, _, _, _ -> },
                onUpdateServer = { _, _, _, _, _ -> },
                onRemoveServer = {},
                onSelectRootUrl = {},
                onAddRootUrl = {},
                onRemoveRootUrl = {},
                onMoveOrCopyStoreToTarget = { _, _, _, _ -> },
                onExportJson = { "{}" },
                onImportJson = { _, _, _ -> },
                onThemeChange = {},
                onUiModeChange = {},
                onCleanupTempFiles = {},
                onDeleteAllOldVersions = {},
                onOpenRepositoriesManager = {},
                onUnattendedInstallChange = {},
                onSaveLibreTranslate = { _, _ -> }
            )
        }

        // Open URL input -> type URL -> confirm via IME_ACTION_DONE
        composeTestRule.onNodeWithTag("settings_url_input").performClick()
        composeTestRule.onNodeWithTag("tv_text_entry_dialog").assertIsDisplayed()
        composeTestRule.runOnIdle {
            val editText = findAllWindowEditTexts().firstOrNull()
            assertTrue("Expected EditText in TV text entry dialog", editText != null)
            editText!!.setText("http://192.168.1.222/dav/")
            editText.onEditorAction(EditorInfo.IME_ACTION_DONE)
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tv_text_entry_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_user_input").assertIsFocused()

        // Navigate D-pad Down from Usuario -> Contraseña -> Probar
        composeTestRule.onNodeWithTag("settings_user_input").performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.onNodeWithTag("settings_password_input").assertIsFocused()

        composeTestRule.onNodeWithTag("settings_password_input").performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.onNodeWithTag("settings_test_button").assertIsFocused()

        // Press D-pad Center / OK on Probar -> invokes onTestConnection with updated URL
        composeTestRule.onNodeWithTag("settings_test_button").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals("http://192.168.1.222/dav/", testedUrl)

        // Move D-pad Right to Guardar -> press Enter -> invokes onSaveServer and onDismiss
        composeTestRule.onNodeWithTag("settings_test_button").performKeyInput { pressKey(Key.DirectionRight) }
        composeTestRule.onNodeWithTag("settings_save_button").assertIsFocused()
        composeTestRule.onNodeWithTag("settings_save_button").performKeyInput { pressKey(Key.Enter) }
        assertEquals("http://192.168.1.222/dav/", savedUrl)
        assertTrue(dismissed)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `installedAppsScreen in TV mode toggles backup check with Dpad OK and reaches Backup button`() {
        val sampleApps = (1..20).map { i ->
            InstalledAppInfo(
                packageName = "com.app.item$i",
                appName = "App $i",
                versionName = "1.0.$i",
                versionCode = i.toLong(),
                apkPath = "/data/app/$i.apk",
                apkSizeBytes = 1024L * i,
                lastUpdateTime = (1000L - i) * 1000L,
                minSdk = 24,
                targetSdk = 35,
                isSystemApp = false,
                storeStatus = InstalledStoreStatus.NOT_IN_STORE
            )
        }
        var backupTriggeredWith: Set<String> = emptySet()

        composeTestRule.setContent {
            var state by remember {
                mutableStateOf(
                    MainUiState(
                        installedApps = sampleApps,
                        settings = ServerSettings(uiMode = UiFormFactorMode.TV)
                    )
                )
            }
            InstalledAppsScreen(
                uiState = state,
                isTvMode = true,
                loadIcon = { null },
                onSearchChange = {},
                onSortChange = {},
                onFilterChange = {},
                onGrantUsageStats = {},
                onToggleSelect = { pkg ->
                    val next = if (pkg in state.selectedPackages) state.selectedPackages - pkg else state.selectedPackages + pkg
                    state = state.copy(selectedPackages = next)
                },
                onSelectAllVisible = {},
                onClearSelection = { state = state.copy(selectedPackages = emptySet()) },
                onBackupSelected = { backupTriggeredWith = state.selectedPackages },
                onUninstallSelected = {},
                onCancelUninstallMode = {},
                onShareSingleApp = {},
                onShareSelected = {},
                onCancelShareMode = {}
            )
        }

        // Focus first installed app checkbox and press D-pad Center (OK) -> must toggle checkbox for backup!
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.item1", useUnmergedTree = true).assertIsOff()
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.item1")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.item1")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.onNodeWithTag("installed_checkbox_com.app.item1", useUnmergedTree = true).assertIsOn()

        // Move Up from row 1 -> reaches top_backup_selected_button directly and activates Backup
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.item1")
            .performKeyInput { pressKey(Key.DirectionUp) }
        composeTestRule.onNodeWithTag("top_backup_selected_button")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.Enter) }

        assertEquals(setOf("com.app.item1"), backupTriggeredWith)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `installedAppsScreen in TV uninstall mode navigates from grid to Desinstalar via Dpad Up and Down`() {
        val sampleApps = (1..2).map { i ->
            InstalledAppInfo(
                packageName = "com.app.del$i",
                appName = "DeleteApp $i",
                versionName = "1.0",
                versionCode = 1L,
                apkPath = "/data/app/del$i.apk",
                apkSizeBytes = 2048L,
                lastUpdateTime = (100L - i) * 1000L,
                minSdk = 24,
                targetSdk = 35,
                isSystemApp = false,
                storeStatus = InstalledStoreStatus.NOT_IN_STORE
            )
        }
        var uninstallCalls = 0
        var lastUninstalled: Set<String> = emptySet()

        composeTestRule.setContent {
            var state by remember {
                mutableStateOf(
                    MainUiState(
                        installedApps = sampleApps,
                        isUninstallMode = true,
                        settings = ServerSettings(uiMode = UiFormFactorMode.TV)
                    )
                )
            }
            InstalledAppsScreen(
                uiState = state,
                isTvMode = true,
                loadIcon = { null },
                onSearchChange = {},
                onSortChange = {},
                onFilterChange = {},
                onGrantUsageStats = {},
                onToggleSelect = { pkg ->
                    val next = if (pkg in state.selectedPackages) state.selectedPackages - pkg else state.selectedPackages + pkg
                    state = state.copy(selectedPackages = next)
                },
                onSelectAllVisible = {},
                onClearSelection = {},
                onBackupSelected = {},
                onUninstallSelected = {
                    uninstallCalls++
                    lastUninstalled = state.selectedPackages
                },
                onCancelUninstallMode = {},
                onShareSingleApp = {},
                onShareSelected = {},
                onCancelShareMode = {}
            )
        }

        // Select app 1 via its checkbox in uninstall mode using D-pad OK
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.del1")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.del1")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.del1", useUnmergedTree = true).assertIsOn()

        // Path A: D-pad Up from grid reaches top Desinstalar button immediately
        composeTestRule.onNodeWithTag("installed_checkbox_com.app.del1")
            .performKeyInput { pressKey(Key.DirectionUp) }
        composeTestRule.onNodeWithTag("top_uninstall_selected_button")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(1, uninstallCalls)
        assertEquals(setOf("com.app.del1"), lastUninstalled)

        // Path B: D-pad Down through last grid item reaches non-overlapping bottom bar and Desinstalar button
        composeTestRule.onNodeWithTag("installed_app_card_com.app.del1")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeTestRule.onNodeWithTag("installed_app_card_com.app.del1")
            .performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.onNodeWithTag("installed_app_card_com.app.del2")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.onNodeWithTag("uninstall_selected_button")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.Enter) }
        assertEquals(2, uninstallCalls)
    }

    @Test
    fun `webDavClient handles 401 Basic challenge without credentials on bodyless MKCOL`() = runBlocking {
        val seenMethodsAndAuth = CopyOnWriteArrayList<Triple<String, String?, Boolean>>()
        val serverSocket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            while (!serverSocket.isClosed) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                runCatching {
                    socket.use { s ->
                        val input = BufferedInputStream(s.getInputStream())
                        val reqLines = mutableListOf<String>()
                        while (true) {
                            val line = readAsciiLine(input) ?: break
                            if (line.isEmpty()) break
                            reqLines.add(line)
                        }
                        val firstLine = reqLines.firstOrNull().orEmpty()
                        val method = firstLine.substringBefore(' ')
                        val auth = reqLines.firstOrNull { it.startsWith("Authorization:", ignoreCase = true) }
                            ?.substringAfter(':')?.trim()
                        val hasContentLength = reqLines.any { it.startsWith("Content-Length:", ignoreCase = true) }
                        seenMethodsAndAuth.add(Triple(method, auth, hasContentLength))

                        val out = s.getOutputStream()
                        val responseBytes = if (auth == null) {
                            (
                                "HTTP/1.1 401 Unauthorized\r\n" +
                                    "WWW-Authenticate: Basic realm=\"webdav\"\r\n" +
                                    "Content-Length: 0\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray()
                        } else {
                            (
                                "HTTP/1.1 201 Created\r\n" +
                                    "Content-Length: 0\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray()
                        }
                        out.write(responseBytes)
                        out.flush()
                    }
                }
            }
        }

        try {
            val client = WebDavClient()
            client.updateSettings(
                ServerSettings(
                    servers = listOf(
                        WebDavServerProfile(
                            id = "s1",
                            name = "HTTP Test",
                            activeRootUrl = "http://127.0.0.1:${serverSocket.localPort}/dav/",
                            username = "",
                            password = ""
                        )
                    )
                )
            )
            client.mkcol("http://127.0.0.1:${serverSocket.localPort}/dav/apks/TestApp/")

            assertEquals(2, seenMethodsAndAuth.size)
            assertEquals("MKCOL", seenMethodsAndAuth[0].first)
            assertEquals(null, seenMethodsAndAuth[0].second)
            assertFalse("RFC 4918 bodyless MKCOL must not send Content-Length", seenMethodsAndAuth[0].third)
            assertEquals("MKCOL", seenMethodsAndAuth[1].first)
            assertEquals("Basic Og==", seenMethodsAndAuth[1].second)
        } finally {
            serverSocket.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun `storeRepository uploadApkToStore skips MKCOL when folder exists and falls back to PUT if MKCOL returns 401`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempApk = File(context.cacheDir, "test_backup.apk").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        val recordedRequests = CopyOnWriteArrayList<String>()
        val serverSocket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            while (!serverSocket.isClosed) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                runCatching {
                    socket.use { s ->
                        val input = BufferedInputStream(s.getInputStream())
                        val reqLines = mutableListOf<String>()
                        while (true) {
                            val line = readAsciiLine(input) ?: break
                            if (line.isEmpty()) break
                            reqLines.add(line)
                        }
                        val firstLine = reqLines.firstOrNull().orEmpty()
                        val parts = firstLine.split(' ')
                        val method = parts.getOrElse(0) { "" }
                        val path = parts.getOrElse(1) { "" }
                        val contentLength = reqLines
                            .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                            ?.substringAfter(':')?.trim()?.toIntOrNull() ?: 0
                        if (contentLength > 0) {
                            var remaining = contentLength
                            val skipBuf = ByteArray(1024)
                            while (remaining > 0) {
                                val r = input.read(skipBuf, 0, minOf(remaining, skipBuf.size))
                                if (r <= 0) break
                                remaining -= r
                            }
                        }
                        recordedRequests.add("$method $path")

                        val resp = when {
                            method == "PROPFIND" && path.contains("/apks/ExistingApp/") -> {
                                val xml = """<?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:"><D:response><D:href>$path</D:href><D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response></D:multistatus>"""
                                val bytes = xml.toByteArray(Charsets.UTF_8)
                                "HTTP/1.1 207 Multi-Status\r\nContent-Type: application/xml\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray() + bytes
                            }
                            method == "PROPFIND" -> {
                                "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                            }
                            method == "MKCOL" -> {
                                // Simulate server disallowing MKCOL with 401 without Basic/Digest
                                "HTTP/1.1 401 Unauthorized\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                            }
                            method == "PUT" || method == "GET" -> {
                                if (method == "GET") {
                                    "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                                } else {
                                    "HTTP/1.1 201 Created\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                                }
                            }
                            else -> "HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                        }
                        s.getOutputStream().apply {
                            write(resp)
                            flush()
                        }
                    }
                }
            }
        }

        try {
            val baseUrl = "http://127.0.0.1:${serverSocket.localPort}/dav/"
            val settings = ServerSettings(
                servers = listOf(
                    WebDavServerProfile(
                        id = "s1",
                        name = "HTTP Test",
                        activeRootUrl = baseUrl,
                        username = "",
                        password = ""
                    )
                )
            )
            val repo = StoreRepository(WebDavClient(), SettingsRepository(context))

            // Case A: Existing folder -> must NOT emit MKCOL for ExistingApp
            val uploadedExisting = repo.uploadApkToStore(
                settings = settings,
                appNameRaw = "ExistingApp",
                versionRaw = "1.0",
                apkFile = tempApk,
                packageName = "com.example.existing",
                versionCode = 1L,
                minSdk = 24,
                iconPngBytes = null,
                customMarkdown = null,
                allowDuplicateRename = true,
                onProgress = { _, _ -> }
            )
            assertTrue(
                "Expected backup filename with date and time stamp, got $uploadedExisting",
                uploadedExisting.matches(Regex("""1\.0-\d{8}-\d{6}\.apk"""))
            )
            assertFalse(
                "MKCOL should be skipped when app directory already exists via PROPFIND",
                recordedRequests.any { it.startsWith("MKCOL") && it.contains("ExistingApp") }
            )

            // Case B: Missing folder & MKCOL blocked with 401 -> fallback PUT succeeds cleanly
            recordedRequests.clear()
            val uploadedFallback = repo.uploadApkToStore(
                settings = settings,
                appNameRaw = "NewApp",
                versionRaw = "2.0",
                apkFile = tempApk,
                packageName = "com.example.newapp",
                versionCode = 2L,
                minSdk = 24,
                iconPngBytes = null,
                customMarkdown = null,
                allowDuplicateRename = true,
                onProgress = { _, _ -> }
            )
            assertTrue(
                "Expected fallback backup filename with date and time stamp, got $uploadedFallback",
                uploadedFallback.matches(Regex("""2\.0-\d{8}-\d{6}\.apk"""))
            )
            assertTrue(recordedRequests.any { it == "PUT /dav/apks/NewApp/$uploadedFallback" })
        } finally {
            serverSocket.close()
            serverThread.join(1000)
            tempApk.delete()
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `settingsDialog in TV mode navigates Dpad Right to delete inactive default root URL`() {
        val removedUrls = mutableListOf<String>()
        val customUrl = "http://192.168.1.50/dav/"
        val initialState = MainUiState(
            settings = ServerSettings(
                activeServerId = ServerSettings.DEFAULT_SERVER_ID,
                servers = listOf(
                    WebDavServerProfile(
                        id = ServerSettings.DEFAULT_SERVER_ID,
                        name = "Principal",
                        activeRootUrl = customUrl,
                        rootUrls = listOf(ServerSettings.DEFAULT_WEBDAV_URL, customUrl)
                    )
                ),
                uiMode = UiFormFactorMode.TV
            )
        )

        composeTestRule.setContent {
            SettingsDialog(
                uiState = initialState,
                onDismiss = {},
                onTestConnection = { _, _, _ -> },
                onSaveServer = { _, _, _ -> },
                onSelectServer = {},
                onAddServer = { _, _, _, _ -> },
                onUpdateServer = { _, _, _, _, _ -> },
                onRemoveServer = {},
                onSelectRootUrl = {},
                onAddRootUrl = {},
                onRemoveRootUrl = { removedUrls.add(it) },
                onMoveOrCopyStoreToTarget = { _, _, _, _ -> },
                onExportJson = { "{}" },
                onImportJson = { _, _, _ -> },
                onThemeChange = {},
                onUiModeChange = {},
                onCleanupTempFiles = {},
                onDeleteAllOldVersions = {},
                onOpenRepositoriesManager = {},
                onUnattendedInstallChange = {},
                onSaveLibreTranslate = { _, _ -> }
            )
        }

        // Focus inactive default root card -> D-pad Right -> delete button ("papelera") -> Center -> removes default URL
        composeTestRule.onNodeWithTag("settings_root_card_0")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeTestRule.onNodeWithTag("settings_root_card_0")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionRight) }

        composeTestRule.onNodeWithTag("settings_remove_root_button_0")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionCenter) }

        assertEquals(listOf(ServerSettings.DEFAULT_WEBDAV_URL), removedUrls)
    }

    @Test
    fun `backupTimestampUtil extracts date and time from filenames and strips backup suffix`() {
        val older = BackupTimestampUtil.extractTimestampMillis("1.2.3-20261119-091500.apk")
        val newer = BackupTimestampUtil.extractTimestampMillis("1.2.3-20261120-163143.apk")
        val dotted = BackupTimestampUtil.extractTimestampMillis("2026.11.20-163143.apk")
        val dashed = BackupTimestampUtil.extractTimestampMillis("app_2026-11-20_16-31-43.apk")
        val none = BackupTimestampUtil.extractTimestampMillis("1.2.3.apk")

        assertTrue(older > 0L)
        assertTrue(newer > older)
        assertEquals(newer, dotted)
        assertEquals(newer, dashed)
        assertEquals(0L, none)
        assertEquals("1.2.3", BackupTimestampUtil.stripTrailingTimestamp("1.2.3-20261120-163143"))
    }

    @Test
    fun `storeScreen orders newest backup copies first by filename timestamp even when installed app update time is newer`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        val oldBackupApp = StoreApp(
            key = "app_old",
            name = "App Antigua",
            packageName = "com.test.old",
            mdUrl = "http://localhost/md/old.md",
            versions = listOf(
                StoreVersion(
                    fileName = "1.0-20261110-100000.apk",
                    label = "1.0-20261110-100000",
                    url = "http://localhost/apks/old/1.0-20261110-100000.apk",
                    sizeBytes = 1000L,
                    lastModifiedMillis = 1000L
                )
            ),
            latest = StoreVersion(
                fileName = "1.0-20261110-100000.apk",
                label = "1.0-20261110-100000",
                url = "http://localhost/apks/old/1.0-20261110-100000.apk",
                sizeBytes = 1000L,
                lastModifiedMillis = 1000L
            )
        )

        val newBackupApp = StoreApp(
            key = "app_new",
            name = "App Reciente",
            packageName = "com.test.new",
            mdUrl = "http://localhost/md/new.md",
            versions = listOf(
                StoreVersion(
                    fileName = "2.0-20261120-184500.apk",
                    label = "2.0-20261120-184500",
                    url = "http://localhost/apks/new/2.0-20261120-184500.apk",
                    sizeBytes = 1000L,
                    lastModifiedMillis = 1000L
                )
            ),
            latest = StoreVersion(
                fileName = "2.0-20261120-184500.apk",
                label = "2.0-20261120-184500",
                url = "http://localhost/apks/new/2.0-20261120-184500.apk",
                sizeBytes = 1000L,
                lastModifiedMillis = 1000L
            )
        )

        // Matched installed app on device has a much newer Android lastUpdateTime for oldBackupApp
        val installedList = listOf(
            InstalledAppInfo(
                packageName = "com.test.old",
                appName = "App Antigua",
                versionName = "1.0",
                versionCode = 1L,
                apkPath = "/data/app/old.apk",
                apkSizeBytes = 1000L,
                minSdk = 24,
                targetSdk = 35,
                isSystemApp = false,
                lastUpdateTime = Long.MAX_VALUE / 2
            ),
            InstalledAppInfo(
                packageName = "com.test.new",
                appName = "App Reciente",
                versionName = "2.0",
                versionCode = 2L,
                apkPath = "/data/app/new.apk",
                apkSizeBytes = 1000L,
                minSdk = 24,
                targetSdk = 35,
                isSystemApp = false,
                lastUpdateTime = 1000L
            )
        )

        composeTestRule.setContent {
            StoreScreen(
                uiState = MainUiState(
                    storeApps = listOf(oldBackupApp, newBackupApp),
                    installedApps = installedList,
                    isLoadingStore = false,
                    settings = ServerSettings(uiMode = UiFormFactorMode.MOBILE)
                ),
                isTvMode = false,
                imageLoader = imageLoader,
                onSearchChange = {},
                onSortChange = {},
                onFilterChange = {},
                onGrantUsageStats = {},
                onRefresh = {},
                onOpenSettings = {},
                onPickLocalApk = {},
                onOpenAppDetail = {},
                onInstallLatest = { _, _ -> },
                onUploadUpdateCandidate = {}
            )
        }

        val oldBounds = composeTestRule.onNodeWithTag("store_app_card_app_old").fetchSemanticsNode().boundsInRoot
        val newBounds = composeTestRule.onNodeWithTag("store_app_card_app_new").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Newest backup copy (20261120-184500) must appear above older backup (20261110-100000): new.top=${newBounds.top}, old.top=${oldBounds.top}",
            newBounds.top < oldBounds.top
        )
    }

    @Test
    fun `favoritesUtil toggles serializes and matches store and repo apps across devices`() {
        val storeApp = StoreApp(
            key = "termux",
            name = "Termux",
            packageName = "com.termux",
            mdUrl = "http://localhost/md/Termux.md",
            versions = listOf(
                StoreVersion("1.0.apk", "1.0", "http://localhost/apks/Termux/1.0.apk", 100L, 100L)
            ),
            latest = StoreVersion("1.0.apk", "1.0", "http://localhost/apks/Termux/1.0.apk", 100L, 100L)
        )
        val repoVer = RepoAppVersion(
            versionName = "1.0",
            versionCode = 1L,
            apkName = "termux.apk",
            apkUrl = "https://f-droid.org/repo/termux.apk",
            sizeBytes = 100L,
            addedMillis = 0L
        )
        val repoApp = RepoApp(
            key = "fdroid::com.termux",
            repoId = "fdroid",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "com.termux",
            name = "Termux",
            summary = "Terminal emulator",
            description = "Terminal emulator app",
            versions = listOf(repoVer),
            latest = repoVer
        )

        val added = FavoritesUtil.toggleRepoAppFavorite(repoApp, emptyList(), nowMillis = 12345L)
        assertTrue(FavoritesUtil.isRepoAppFavorite(repoApp, added))
        assertTrue(FavoritesUtil.isStoreAppFavorite(storeApp, added))

        val json = FavoritesUtil.serializeFavoritesJson(added, updatedAtMillis = 12345L)
        val parsed = FavoritesUtil.parseFavoritesJson(json)
        assertEquals(1, parsed.size)
        assertEquals("com.termux", parsed.first().packageName)
        assertTrue(FavoritesUtil.isStoreAppFavorite(storeApp, parsed))
        assertTrue(FavoritesUtil.isRepoAppFavorite(repoApp, parsed))

        val removed = FavoritesUtil.toggleStoreAppFavorite(storeApp, parsed)
        assertTrue(removed.isEmpty())
    }

    @Test
    fun `storeRepository saves and loads favoritos json at webdav root directory`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storedBodies = java.util.concurrent.ConcurrentHashMap<String, String>()
        val serverSocket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            while (!serverSocket.isClosed) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                runCatching {
                    socket.use { s ->
                        val input = BufferedInputStream(s.getInputStream())
                        val reqLines = mutableListOf<String>()
                        while (true) {
                            val line = readAsciiLine(input) ?: break
                            if (line.isEmpty()) break
                            reqLines.add(line)
                        }
                        val firstLine = reqLines.firstOrNull().orEmpty()
                        val parts = firstLine.split(' ')
                        val method = parts.getOrElse(0) { "" }
                        val path = parts.getOrElse(1) { "" }
                        val contentLength = reqLines
                            .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                            ?.substringAfter(':')?.trim()?.toIntOrNull() ?: 0
                        val bodyBytes = if (contentLength > 0) {
                            val buf = ByteArray(contentLength)
                            var offset = 0
                            while (offset < contentLength) {
                                val r = input.read(buf, offset, contentLength - offset)
                                if (r <= 0) break
                                offset += r
                            }
                            buf
                        } else ByteArray(0)

                        val resp = when (method) {
                            "PUT" -> {
                                storedBodies[path] = bodyBytes.toString(Charsets.UTF_8)
                                "HTTP/1.1 201 Created\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                            }
                            "GET" -> {
                                val body = storedBodies[path]
                                if (body == null) {
                                    "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                                } else {
                                    val bytes = body.toByteArray(Charsets.UTF_8)
                                    "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray() + bytes
                                }
                            }
                            else -> "HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                        }
                        s.getOutputStream().apply {
                            write(resp)
                            flush()
                        }
                    }
                }
            }
        }

        try {
            val baseUrl = "http://127.0.0.1:${serverSocket.localPort}/dav/store/android/"
            val settings = ServerSettings(
                servers = listOf(
                    WebDavServerProfile(
                        id = "s1",
                        name = "HTTP Test",
                        activeRootUrl = baseUrl
                    )
                )
            )
            val repo = StoreRepository(WebDavClient(), SettingsRepository(context))

            assertNull(repo.loadFavorites(settings))

            val favList = listOf(
                FavoriteAppEntry(
                    packageName = "org.example.fav",
                    name = "Mi App Favorita",
                    storeKey = "mi app favorita",
                    addedAtMillis = 999L
                )
            )
            repo.saveFavorites(settings, favList)

            assertTrue(storedBodies.containsKey("/dav/store/android/favoritos.json"))
            val reloaded = repo.loadFavorites(settings)
            assertNotNull(reloaded)
            assertEquals(1, reloaded!!.size)
            assertEquals("org.example.fav", reloaded.first().packageName)
            assertEquals("Mi App Favorita", reloaded.first().name)
        } finally {
            serverSocket.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun `repoAppDetailScreen renders favorite star left of prev and next buttons and toggles state`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)
        val demoVer = RepoAppVersion(
            versionName = "1.0",
            versionCode = 1L,
            apkName = "demo.apk",
            apkUrl = "https://f-droid.org/repo/demo.apk",
            sizeBytes = 1000L,
            addedMillis = 0L
        )
        val repoApp = RepoApp(
            key = "fdroid::org.fdroid.demo",
            repoId = "fdroid",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "org.fdroid.demo",
            name = "Demo App",
            summary = "Demo summary",
            description = "Demo description",
            sourceCodeUrl = "https://example.com/src",
            versions = listOf(demoVer),
            latest = demoVer
        )

        var favState by mutableStateOf(false)
        composeTestRule.setContent {
            RepoAppDetailScreen(
                app = repoApp,
                installedApp = null,
                transferProgress = com.example.model.TransferProgress(),
                translationState = null,
                hasPreviousApp = true,
                hasNextApp = true,
                imageLoader = imageLoader,
                isFavorite = favState,
                isTvMode = false,
                onBack = {},
                onToggleFavorite = { favState = !favState },
                onPreviousApp = {},
                onNextApp = {},
                onTranslateAbout = {},
                onInstallVersion = { _, _ -> },
                onOpenInstalledApp = {},
                onUninstallApp = {},
                onCancelTransfer = {}
            )
        }

        val starBounds = composeTestRule.onNodeWithTag("repo_detail_favorite_button").fetchSemanticsNode().boundsInRoot
        val prevBounds = composeTestRule.onNodeWithTag("repo_detail_prev_button").fetchSemanticsNode().boundsInRoot
        val nextBounds = composeTestRule.onNodeWithTag("repo_detail_next_button").fetchSemanticsNode().boundsInRoot

        assertTrue("Star button must be to the left of < button", starBounds.right <= prevBounds.left + 1f)
        assertTrue("< button must be to the left of > button", prevBounds.right <= nextBounds.left + 1f)

        composeTestRule.onNodeWithTag("repo_detail_favorite_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(favState)
        composeTestRule.onNodeWithContentDescription("Quitar de favoritos").assertIsDisplayed()
    }

    @Test
    fun `appDetailScreen renders favorite star left of prev and next buttons and toggles state`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)
        val storeApp = StoreApp(
            key = "demo_store",
            name = "Store Demo",
            packageName = "com.example.store",
            mdUrl = "http://localhost/md/StoreDemo.md",
            versions = listOf(StoreVersion("1.0.apk", "1.0", "http://localhost/apks/StoreDemo/1.0.apk", 1000L, 1000L)),
            latest = StoreVersion("1.0.apk", "1.0", "http://localhost/apks/StoreDemo/1.0.apk", 1000L, 1000L)
        )

        var favState by mutableStateOf(false)
        composeTestRule.setContent {
            AppDetailScreen(
                app = storeApp,
                markdownContent = "Desc",
                isMarkdownLoading = false,
                markdownError = null,
                transferProgress = com.example.model.TransferProgress(),
                moveDestinations = emptyList(),
                imageLoader = imageLoader,
                isFavorite = favState,
                hasPreviousApp = true,
                hasNextApp = true,
                isTvMode = false,
                onBack = {},
                onToggleFavorite = { favState = !favState },
                onPreviousApp = {},
                onNextApp = {},
                onInstallVersion = { _, _ -> },
                onShareVersion = { _, _ -> },
                onMoveOrCopyApp = { _, _, _, _ -> },
                onCancelTransfer = {},
                onSaveMarkdown = { _, _ -> },
                onAppendLinks = { _, _ -> },
                onDeleteVersion = { _, _ -> }
            )
        }

        val starBounds = composeTestRule.onNodeWithTag("detail_favorite_button").fetchSemanticsNode().boundsInRoot
        val prevBounds = composeTestRule.onNodeWithTag("detail_prev_button").fetchSemanticsNode().boundsInRoot
        val nextBounds = composeTestRule.onNodeWithTag("detail_next_button").fetchSemanticsNode().boundsInRoot

        assertTrue("Star button must be to the left of < button", starBounds.right <= prevBounds.left + 1f)
        assertTrue("< button must be to the left of > button", prevBounds.right <= nextBounds.left + 1f)

        composeTestRule.onNodeWithTag("detail_favorite_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(favState)
    }

    @Test
    fun `storeScreen filters strictly only favorite apps when StoreFilterMode FAVORITES is selected`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        val favApp = StoreApp(
            key = "fav_app",
            name = "App Favorita",
            packageName = "com.test.fav",
            mdUrl = "http://localhost/md/fav.md",
            versions = listOf(StoreVersion("1.0-20261120-120000.apk", "1.0-20261120-120000", "http://localhost/a.apk", 1000L, 1000L)),
            latest = StoreVersion("1.0-20261120-120000.apk", "1.0-20261120-120000", "http://localhost/a.apk", 1000L, 1000L)
        )
        val otherApp = StoreApp(
            key = "other_app",
            name = "App Normal",
            packageName = "com.test.other",
            mdUrl = "http://localhost/md/other.md",
            versions = listOf(StoreVersion("1.0-20261121-120000.apk", "1.0-20261121-120000", "http://localhost/b.apk", 1000L, 1000L)),
            latest = StoreVersion("1.0-20261121-120000.apk", "1.0-20261121-120000", "http://localhost/b.apk", 1000L, 1000L)
        )

        composeTestRule.setContent {
            StoreScreen(
                uiState = MainUiState(
                    storeApps = listOf(favApp, otherApp),
                    storeFilterMode = StoreFilterMode.FAVORITES,
                    favorites = listOf(FavoriteAppEntry(packageName = "com.test.fav", name = "App Favorita", storeKey = "fav_app")),
                    settings = ServerSettings(uiMode = UiFormFactorMode.MOBILE)
                ),
                isTvMode = false,
                imageLoader = imageLoader,
                onSearchChange = {},
                onSortChange = {},
                onFilterChange = {},
                onGrantUsageStats = {},
                onRefresh = {},
                onOpenSettings = {},
                onPickLocalApk = {},
                onOpenAppDetail = {},
                onInstallLatest = { _, _ -> },
                onUploadUpdateCandidate = {}
            )
        }

        composeTestRule.onNodeWithTag("store_app_card_fav_app").assertIsDisplayed()
        composeTestRule.onNodeWithTag("store_app_card_other_app").assertDoesNotExist()
    }

    @Test
    fun `repoFilterSortUtil and repositoriesScreen show only favorite apps when RepoSortMode FAVORITES is selected`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        val favVer = RepoAppVersion("1.0", 1L, "fav.apk", "https://f-droid.org/repo/fav.apk", 1000L, 1000L)
        val favRepoApp = RepoApp(
            key = "fdroid::org.example.fav",
            repoId = "fdroid",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "org.example.fav",
            name = "App Repo Favorita",
            summary = "Favorita",
            description = "Desc",
            lastUpdatedMillis = 2000L,
            versions = listOf(favVer),
            latest = favVer
        )
        val otherVer = RepoAppVersion("2.0", 2L, "other.apk", "https://f-droid.org/repo/other.apk", 1000L, 1000L)
        val otherRepoApp = RepoApp(
            key = "fdroid::org.example.other",
            repoId = "fdroid",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "org.example.other",
            name = "Otra App Repo",
            summary = "Normal",
            description = "Desc",
            lastUpdatedMillis = 3000L,
            versions = listOf(otherVer),
            latest = otherVer
        )

        val favorites = listOf(
            FavoriteAppEntry(packageName = "org.example.fav", name = "App Repo Favorita")
        )

        val filteredExplore = RepoFilterSortUtil.filterAndSortExplore(
            apps = listOf(favRepoApp, otherRepoApp),
            query = "",
            sourceId = null,
            sortMode = RepoSortMode.FAVORITES,
            favorites = favorites
        )
        assertEquals(listOf("fdroid::org.example.fav"), filteredExplore.map { it.key })

        composeTestRule.setContent {
            RepositoriesScreen(
                uiState = MainUiState(
                    repoApps = listOf(favRepoApp, otherRepoApp),
                    favorites = favorites,
                    settings = ServerSettings(
                        uiMode = UiFormFactorMode.MOBILE,
                        repoSortMode = RepoSortMode.FAVORITES
                    )
                ),
                isTvMode = false,
                imageLoader = imageLoader,
                onSelectSubTab = {},
                onSearchChange = {},
                onCloseSearch = {},
                onClearSourceFilter = {},
                onSyncRepositories = {},
                onCancelSyncRepositories = {},
                onOpenRepoSettings = {},
                onOpenAppDetail = {},
                onInstallApp = { _, _ -> },
                onUpdateAll = {},
                onCancelUpdateAll = {}
            )
        }

        composeTestRule.onNodeWithTag("repo_app_card_fdroid::org.example.fav").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_app_card_fdroid::org.example.other").assertDoesNotExist()
    }

    @Config(qualifiers = "w411dp-h915dp")
    @Test
    fun `installedAppsScreen multiselects only via checkbox while card area opens detail or launches in Abrir mode`() {
        val sampleApp = InstalledAppInfo(
            packageName = "com.demo.one",
            appName = "Demo One",
            versionName = "1.2.3",
            versionCode = 12L,
            apkPath = "/data/app/demo.apk",
            apkSizeBytes = 2048L,
            minSdk = 24,
            targetSdk = 35,
            isSystemApp = false,
            lastUpdateTime = 1000L,
            storeStatus = InstalledStoreStatus.NOT_IN_STORE
        )
        var openedDetailPkg: String? = null
        var launchedPkg: String? = null
        var backupCount = 0
        var deleteCount = 0

        composeTestRule.setContent {
            var state by remember {
                mutableStateOf(
                    MainUiState(
                        installedApps = listOf(sampleApp),
                        settings = ServerSettings(uiMode = UiFormFactorMode.MOBILE)
                    )
                )
            }
            Column {
                Button(
                    onClick = { state = state.copy(isOpenAppMode = !state.isOpenAppMode) },
                    modifier = Modifier.testTag("test_toggle_open_mode")
                ) {
                    Text("Toggle Abrir")
                }
                InstalledAppsScreen(
                    uiState = state,
                    isTvMode = false,
                    loadIcon = { null },
                    onSearchChange = {},
                    onSortChange = {},
                    onFilterChange = {},
                    onGrantUsageStats = {},
                    onToggleSelect = { pkg ->
                        val next = if (pkg in state.selectedPackages) state.selectedPackages - pkg else state.selectedPackages + pkg
                        state = state.copy(selectedPackages = next)
                    },
                    onSelectAllVisible = {},
                    onClearSelection = { state = state.copy(selectedPackages = emptySet()) },
                    onBackupSelected = { backupCount++ },
                    onUninstallSelected = { deleteCount++ },
                    onCancelUninstallMode = {},
                    onShareSingleApp = {},
                    onShareSelected = {},
                    onCancelShareMode = {},
                    onOpenAppDetail = { openedDetailPkg = it.packageName },
                    onLaunchApp = { launchedPkg = it }
                )
            }
        }

        // 1. Clicking card area in normal mode opens detail screen, NOT checkbox
        composeTestRule.onNodeWithTag("installed_app_card_com.demo.one").performClick()
        assertEquals("com.demo.one", openedDetailPkg)
        composeTestRule.onNodeWithTag("installed_checkbox_com.demo.one").assertIsOff()

        // 2. Clicking checkbox toggles multiselection and exposes Backup + Borrar + Compartir without opening detail or launching
        openedDetailPkg = null
        composeTestRule.onNodeWithTag("installed_checkbox_com.demo.one").performClick()
        composeTestRule.onNodeWithTag("installed_checkbox_com.demo.one").assertIsOn()
        assertNull(openedDetailPkg)
        assertNull(launchedPkg)

        composeTestRule.onNodeWithTag("backup_selected_button").assertIsDisplayed().performClick()
        assertEquals(1, backupCount)
        composeTestRule.onNodeWithTag("delete_selected_inline_button").assertIsDisplayed().performClick()
        assertEquals(1, deleteCount)
        composeTestRule.onNodeWithTag("share_selected_inline_button").assertIsDisplayed()

        // 3. Enable Abrir mode -> clicking card area launches app directly, while checkbox still toggles multiselect
        composeTestRule.onNodeWithTag("test_toggle_open_mode").performClick()
        openedDetailPkg = null
        composeTestRule.onNodeWithTag("installed_app_card_com.demo.one").performClick()
        assertEquals("com.demo.one", launchedPkg)
        assertNull(openedDetailPkg)
        composeTestRule.onNodeWithTag("installed_checkbox_com.demo.one").assertIsOn()

        // Clicking checkbox in Abrir mode unchecks without launching
        launchedPkg = null
        composeTestRule.onNodeWithTag("installed_checkbox_com.demo.one").performClick()
        composeTestRule.onNodeWithTag("installed_checkbox_com.demo.one").assertIsOff()
        assertNull(launchedPkg)
    }

    @Test
    fun `installedTabTopBarActions places Abrir button to the left of Share button`() {
        var openModeClicks = 0
        composeTestRule.setContent {
            androidx.compose.foundation.layout.Row {
                InstalledTabTopBarActions(
                    isOpenAppMode = false,
                    isShareMode = false,
                    isUninstallMode = false,
                    isTvMode = false,
                    onToggleOpenAppMode = { openModeClicks++ },
                    onShareClick = {},
                    onToggleUninstallMode = {}
                )
            }
        }

        val openBounds = composeTestRule.onNodeWithTag("top_open_mode_button").fetchSemanticsNode().boundsInRoot
        val shareBounds = composeTestRule.onNodeWithTag("top_share_mode_button").fetchSemanticsNode().boundsInRoot
        val uninstallBounds = composeTestRule.onNodeWithTag("top_uninstall_mode_button").fetchSemanticsNode().boundsInRoot

        assertTrue("Abrir icon must be to the left of Share icon", openBounds.right <= shareBounds.left + 1f)
        assertTrue("Share icon must be to the left of Uninstall icon", shareBounds.right <= uninstallBounds.left + 1f)

        composeTestRule.onNodeWithTag("top_open_mode_button").performClick()
        assertEquals(1, openModeClicks)
    }

    @Test
    fun `installedAppDetailScreen renders Abrir Compartir Backup Desinstalar Favorito and prev next controls`() {
        val sampleApp = InstalledAppInfo(
            packageName = "com.demo.detail",
            appName = "Detail App",
            versionName = "2.5.0",
            versionCode = 25L,
            apkPath = "/data/app/detail.apk",
            apkSizeBytes = 4096L,
            cacheSizeBytes = 512L,
            minSdk = 26,
            targetSdk = 35,
            isSystemApp = false,
            lastUpdateTime = 1_700_000_000_000L,
            storeStatus = InstalledStoreStatus.BACKED_UP_SAME_VERSION,
            matchedStoreAppName = "Detail App"
        )
        var launched: String? = null
        var shared: String? = null
        var backedUp: String? = null
        var uninstalled: String? = null
        var favToggled = false

        composeTestRule.setContent {
            InstalledAppDetailScreen(
                app = sampleApp,
                transferProgress = com.example.model.TransferProgress(),
                loadIcon = { null },
                hasPreviousApp = true,
                hasNextApp = true,
                isFavorite = false,
                isTvMode = false,
                onBack = {},
                onToggleFavorite = { favToggled = true },
                onPreviousApp = {},
                onNextApp = {},
                onLaunchApp = { launched = it },
                onShareApp = { shared = it.packageName },
                onBackupApp = { backedUp = it.packageName },
                onUninstallApp = { uninstalled = it },
                onCancelTransfer = {}
            )
        }

        val starBounds = composeTestRule.onNodeWithTag("installed_detail_favorite_button").fetchSemanticsNode().boundsInRoot
        val prevBounds = composeTestRule.onNodeWithTag("installed_detail_prev_button").fetchSemanticsNode().boundsInRoot
        val nextBounds = composeTestRule.onNodeWithTag("installed_detail_next_button").fetchSemanticsNode().boundsInRoot
        assertTrue("Favorite star must be left of <", starBounds.right <= prevBounds.left + 1f)
        assertTrue("< must be left of >", prevBounds.right <= nextBounds.left + 1f)

        composeTestRule.onNodeWithTag("installed_detail_favorite_button").performClick()
        assertTrue(favToggled)

        composeTestRule.onNodeWithTag("installed_detail_open_button").performClick()
        assertEquals("com.demo.detail", launched)

        composeTestRule.onNodeWithTag("installed_detail_share_button").performClick()
        assertEquals("com.demo.detail", shared)

        composeTestRule.onNodeWithTag("installed_detail_backup_button").performClick()
        assertEquals("com.demo.detail", backedUp)

        composeTestRule.onNodeWithTag("installed_detail_uninstall_button").performClick()
        assertEquals("com.demo.detail", uninstalled)
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `installedAppDetailScreen shows store selector right of Info sistema and Permissions section at bottom`() {
        val sampleApp = InstalledAppInfo(
            packageName = "org.mozilla.firefox",
            appName = "Firefox",
            versionName = "132.0",
            versionCode = 1320L,
            apkPath = "/data/app/firefox.apk",
            apkSizeBytes = 90_000_000L,
            cacheSizeBytes = 1024L,
            minSdk = 24,
            targetSdk = 35,
            isSystemApp = false,
            lastUpdateTime = 1_700_000_000_000L,
            storeStatus = InstalledStoreStatus.NOT_IN_STORE
        )
        val perms = listOf(
            InstalledAppPermission(
                name = "android.permission.INTERNET",
                label = "Acceso completo a internet",
                isGranted = true
            ),
            InstalledAppPermission(
                name = "android.permission.CAMERA",
                label = "Tomar fotos y vídeos (Cámara)",
                isGranted = false
            )
        )
        var pickedStore: ExternalAppStore? = null

        composeTestRule.setContent {
            InstalledAppDetailScreen(
                app = sampleApp,
                permissions = perms,
                installedExternalStores = setOf(ExternalAppStore.PLAY_STORE, ExternalAppStore.DROID_IFY),
                transferProgress = com.example.model.TransferProgress(),
                loadIcon = { null },
                isTvMode = false,
                onBack = {},
                onLaunchApp = {},
                onShareApp = {},
                onBackupApp = {},
                onUninstallApp = {},
                onOpenAppSystemInfo = {},
                onOpenInStore = { _, store -> pickedStore = store },
                onCancelTransfer = {}
            )
        }

        val sysInfoBounds = composeTestRule.onNodeWithTag("installed_detail_sysinfo_button").fetchSemanticsNode().boundsInRoot
        val storePickerBounds = composeTestRule.onNodeWithTag("installed_detail_store_picker_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Store picker button must be placed to the right of Info sistema",
            storePickerBounds.left >= sysInfoBounds.right - 2f
        )

        // Open store selector dropdown and verify Play Store, F-Droid, Droid-ify appear and trigger callback
        composeTestRule.onNodeWithTag("installed_detail_store_picker_button").performClick()
        composeTestRule.onNodeWithTag("external_store_option_play_store").assertIsDisplayed()
        composeTestRule.onNodeWithTag("external_store_option_f_droid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("external_store_option_droid_ify").assertIsDisplayed().performClick()
        assertEquals(ExternalAppStore.DROID_IFY, pickedStore)

        // Verify Permissions section renders below with granted/not-granted states
        composeTestRule.onNodeWithTag("installed_detail_permissions_section").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1/2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Acceso completo a internet").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("android.permission.INTERNET").assertIsDisplayed()
        composeTestRule.onNodeWithText("Concedido").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tomar fotos y vídeos (Cámara)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("No concedido").assertIsDisplayed()
    }

    @Test
    fun `storeTabTopBarRefreshAction is omitted on Instaladas tab and visible on wdStore tab`() {
        composeTestRule.setContent {
            var tab by remember { mutableStateOf(2) }
            Column {
                Button(
                    onClick = { tab = 1 },
                    modifier = Modifier.testTag("switch_to_store_tab")
                ) { Text("Store") }
                StoreTabTopBarRefreshAction(
                    selectedTab = tab,
                    isTvMode = false,
                    onRefresh = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("top_refresh_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("switch_to_store_tab").performClick()
        composeTestRule.onNodeWithTag("top_refresh_button").assertIsDisplayed()
    }

    @Test
    fun `deviceAppManager builds web fallback intents and permission labels cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = DeviceAppManager(context, SettingsRepository(context))

        val playIntent = manager.buildExternalStoreIntent("org.example.app", ExternalAppStore.PLAY_STORE)
        assertNotNull(playIntent)
        assertEquals("https://play.google.com/store/apps/details?id=org.example.app", playIntent?.dataString)

        val fdroidIntent = manager.buildExternalStoreIntent("org.example.app", ExternalAppStore.F_DROID)
        assertNotNull(fdroidIntent)
        assertEquals("https://f-droid.org/packages/org.example.app/", fdroidIntent?.dataString)

        val izzyIntent = manager.buildExternalStoreIntent("org.example.app", ExternalAppStore.IZZY_WEB)
        assertNotNull(izzyIntent)
        assertEquals("https://apt.izzysoft.de/fdroid/index/apk/org.example.app", izzyIntent?.dataString)

        val systemChooserIntent = manager.buildExternalStoreIntent("org.example.app", ExternalAppStore.SYSTEM_CHOOSER)
        assertNotNull(systemChooserIntent)
        assertEquals(android.content.Intent.ACTION_CHOOSER, systemChooserIntent?.action)

        assertEquals(
            "Acceso completo a internet",
            PermissionLabelUtil.formatSpanishOrFallback("android.permission.INTERNET")
        )
        assertEquals(
            "Tomar fotos y vídeos (Cámara)",
            PermissionLabelUtil.formatSpanishOrFallback("android.permission.CAMERA")
        )
    }

    @Test
    fun `updateNotificationManager posts independent notifications per app with Install action and store sync status`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = UpdateNotificationManager(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        nm.cancelAll()

        manager.showDownloadProgress(
            packageName = "com.demo.alpha",
            appName = "Alpha App",
            versionName = "2.0",
            downloadedBytes = 500_000L,
            totalBytes = 1_000_000L
        )
        manager.showDownloadProgress(
            packageName = "com.demo.beta",
            appName = "Beta App",
            versionName = "3.1",
            downloadedBytes = 250_000L,
            totalBytes = 1_000_000L
        )

        val alphaId = UpdateNotificationManager.notificationIdForPackage("com.demo.alpha")
        val betaId = UpdateNotificationManager.notificationIdForPackage("com.demo.beta")
        assertTrue("Distinct packages must use independent notification IDs", alphaId != betaId)

        val alphaProgressNotif = shadowNm.getNotification(alphaId)
        val betaProgressNotif = shadowNm.getNotification(betaId)
        assertNotNull(alphaProgressNotif)
        assertNotNull(betaProgressNotif)
        assertTrue(
            alphaProgressNotif!!.extras.getString(android.app.Notification.EXTRA_TITLE)
                ?.contains("Alpha App") == true
        )
        assertTrue(
            betaProgressNotif!!.extras.getString(android.app.Notification.EXTRA_TITLE)
                ?.contains("Beta App") == true
        )

        manager.showDownloadCompleteReadyToInstall(
            packageName = "com.demo.alpha",
            appName = "Alpha App",
            versionName = "2.0",
            versionCode = 200L
        )

        val alphaReadyNotif = shadowNm.getNotification(alphaId)!!
        val installAction = alphaReadyNotif.actions?.firstOrNull { it.title?.toString() == "Instalar" }
        assertNotNull("Completed download notification must include Instalar action", installAction)
        val actionIntent = Shadows.shadowOf(installAction!!.actionIntent).savedIntent
        assertEquals(UpdateNotificationManager.ACTION_INSTALL_DOWNLOADED_UPDATE, actionIntent.action)
        assertEquals("com.demo.alpha", actionIntent.getStringExtra(UpdateNotificationManager.EXTRA_PACKAGE_NAME))
        assertEquals(200L, actionIntent.getLongExtra(UpdateNotificationManager.EXTRA_VERSION_CODE, -1L))

        manager.showStoreRefreshing("http://nas.local/webdav/")
        val syncNotif = shadowNm.getNotification(UpdateNotificationManager.NOTIFICATION_ID_STORE_REFRESH)
        assertNotNull(syncNotif)
        assertTrue(
            syncNotif!!.extras.getString(android.app.Notification.EXTRA_TITLE)
                ?.contains("WebDAV") == true
        )

        manager.showStoreRefreshComplete(appCount = 12, updateCount = 2)
        val doneSyncNotif = shadowNm.getNotification(UpdateNotificationManager.NOTIFICATION_ID_STORE_REFRESH)!!
        assertEquals(
            "wdStore actualizada",
            doneSyncNotif.extras.getString(android.app.Notification.EXTRA_TITLE)
        )
    }

    @Test
    fun `deviceAppManager findDownloadedApkRecord returns valid local APK and cleans up stale records`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val manager = DeviceAppManager(context, settingsRepo)

        val validApk = File(context.cacheDir, "cached_update_v42.apk").apply {
            writeBytes(ByteArray(256) { 7 })
        }
        val staleRecord = PendingInstallRecord(
            packageName = "com.demo.cached",
            versionCode = 42L,
            appName = "Cached App",
            fileUriString = "file:///nonexistent/stale.apk",
            filePath = File(context.cacheDir, "missing_stale.apk").absolutePath
        )
        val validRecord = PendingInstallRecord(
            packageName = "com.demo.cached",
            versionCode = 42L,
            appName = "Cached App",
            fileUriString = "file://${validApk.absolutePath}",
            filePath = validApk.absolutePath
        )

        settingsRepo.addPendingInstall(staleRecord)
        settingsRepo.addPendingInstall(validRecord)

        val found = manager.findDownloadedApkRecord("com.demo.cached", 42L)
        assertNotNull(found)
        assertEquals(validApk.absolutePath, found!!.filePath)

        val remaining = settingsRepo.getPendingInstalls()
        assertFalse(remaining.any { it.filePath == staleRecord.filePath })
        assertTrue(remaining.any { it.filePath == validApk.absolutePath })

        validApk.delete()
        settingsRepo.removePendingInstalls(remaining)
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `repositoriesScreen displays update statuses cached badge sequential install and non-overlapping scroll button`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        fun makeCandidate(pkg: String, name: String): RepoUpdateCandidate {
            val installed = InstalledAppInfo(
                packageName = pkg,
                appName = name,
                versionName = "1.0",
                versionCode = 10L,
                apkPath = "/data/app/$pkg.apk",
                apkSizeBytes = 1024L,
                cacheSizeBytes = 0L,
                minSdk = 21,
                targetSdk = 34,
                isSystemApp = false,
                lastUpdateTime = 1_000L,
                storeStatus = InstalledStoreStatus.NOT_IN_STORE
            )
            val version = RepoAppVersion(
                versionName = "2.0",
                versionCode = 20L,
                apkName = "$pkg.apk",
                apkUrl = "https://example.org/$pkg.apk",
                sizeBytes = 2_048_000L,
                addedMillis = 2_000L
            )
            val repoApp = RepoApp(
                key = "fdroid::$pkg",
                repoId = "fdroid",
                repoName = "F-Droid",
                repoBaseUrl = "https://f-droid.org/repo",
                packageName = pkg,
                name = name,
                summary = "Resumen de $name",
                description = "",
                iconUrl = null,
                fallbackIconUrl = null,
                categories = emptyList(),
                lastUpdatedMillis = 2_000L,
                latest = version,
                versions = listOf(version)
            )
            return RepoUpdateCandidate(repoApp = repoApp, installedApp = installed)
        }

        val candidates = listOf(
            makeCandidate("com.upd.pending", "App Pending"),
            makeCandidate("com.upd.downloading", "App Downloading"),
            makeCandidate("com.upd.downloaded", "App Downloaded"),
            makeCandidate("com.upd.error", "App Error")
        )
        val itemStates = mapOf(
            "com.upd.pending" to RepoUpdateItemState(
                packageName = "com.upd.pending",
                appName = "App Pending",
                versionName = "2.0",
                versionCode = 20L,
                status = RepoUpdateDownloadStatus.PENDING
            ),
            "com.upd.downloading" to RepoUpdateItemState(
                packageName = "com.upd.downloading",
                appName = "App Downloading",
                versionName = "2.0",
                versionCode = 20L,
                status = RepoUpdateDownloadStatus.DOWNLOADING,
                bytesDownloaded = 450L,
                totalBytes = 1000L
            ),
            "com.upd.downloaded" to RepoUpdateItemState(
                packageName = "com.upd.downloaded",
                appName = "App Downloaded",
                versionName = "2.0",
                versionCode = 20L,
                status = RepoUpdateDownloadStatus.DOWNLOADED,
                bytesDownloaded = 1000L,
                totalBytes = 1000L
            ),
            "com.upd.error" to RepoUpdateItemState(
                packageName = "com.upd.error",
                appName = "App Error",
                versionName = "2.0",
                versionCode = 20L,
                status = RepoUpdateDownloadStatus.ERROR,
                errorMessage = "Fallo de red"
            )
        )

        var sequentialClicked = false
        var installedPkgClicked: String? = null
        val uiState = MainUiState(
            settings = ServerSettings(
                repositories = listOf(
                    RepoConfig(id = "fdroid", name = "F-Droid", url = "https://f-droid.org/repo", enabled = true)
                )
            ),
            selectedRepoSubTab = RepoSubTab.UPDATES,
            repoApps = candidates.map { it.repoApp },
            installedApps = candidates.map { it.installedApp },
            repoUpdates = candidates,
            repoUpdateItemStates = itemStates,
            repoBatchUpdateState = RepoBatchUpdateState()
        )

        composeTestRule.setContent {
            RepositoriesScreen(
                uiState = uiState,
                isTvMode = false,
                imageLoader = imageLoader,
                onSelectSubTab = {},
                onSearchChange = {},
                onCloseSearch = {},
                onClearSourceFilter = {},
                onSyncRepositories = {},
                onCancelSyncRepositories = {},
                onOpenRepoSettings = {},
                onOpenAppDetail = {},
                onInstallApp = { app, _ -> installedPkgClicked = app.packageName },
                onUpdateAll = {},
                onInstallDownloadedSequential = { sequentialClicked = true },
                onCancelUpdateAll = {}
            )
        }

        composeTestRule.onNodeWithTag("repo_update_status_pending_com.upd.pending", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_update_status_downloading_com.upd.downloading", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_update_downloaded_badge_com.upd.downloaded", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_update_status_error_com.upd.error", useUnmergedTree = true).assertIsDisplayed()

        // Clicking Instalar on DOWNLOADED item invokes install directly
        composeTestRule.onNodeWithTag("repo_update_action_button_com.upd.downloaded").performClick()
        assertEquals("com.upd.downloaded", installedPkgClicked)

        // Sequential install banner triggers onInstallDownloadedSequential
        composeTestRule.onNodeWithTag("repo_install_sequential_button").assertIsDisplayed().performClick()
        assertTrue(sequentialClicked)

        // Verify scroll-to-bottom button does not overlap Descargar todo FAB
        val fabBounds = composeTestRule.onNodeWithTag("repo_update_all_fab").fetchSemanticsNode().boundsInRoot
        val scrollBottomBounds = composeTestRule.onNodeWithTag("repo_scroll_bottom_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "repo_scroll_bottom_button (${scrollBottomBounds.bottom}) must sit above repo_update_all_fab (${fabBounds.top})",
            scrollBottomBounds.bottom <= fabBounds.top + 4f
        )
        composeTestRule.onNodeWithText("Descargar todo (2)").assertIsDisplayed()
    }

    @Test
    fun `repoAppDetailScreen shows cached APK indicator and installs without downloading`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)
        val version = RepoAppVersion(
            versionName = "2.4",
            versionCode = 24L,
            apkName = "app-24.apk",
            apkUrl = "https://example.org/app-24.apk",
            sizeBytes = 1_500_000L,
            addedMillis = 1_000L
        )
        val repoApp = RepoApp(
            key = "fdroid::com.detail.cached",
            repoId = "fdroid",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "com.detail.cached",
            name = "Cached Detail App",
            summary = "Resumen",
            description = "Descripción",
            iconUrl = null,
            fallbackIconUrl = null,
            categories = emptyList(),
            lastUpdatedMillis = 1_000L,
            latest = version,
            versions = listOf(version)
        )
        val installed = InstalledAppInfo(
            packageName = "com.detail.cached",
            appName = "Cached Detail App",
            versionName = "1.0",
            versionCode = 10L,
            apkPath = "/data/app/c.apk",
            apkSizeBytes = 1024L,
            cacheSizeBytes = 0L,
            minSdk = 21,
            targetSdk = 34,
            isSystemApp = false,
            lastUpdateTime = 500L,
            storeStatus = InstalledStoreStatus.NOT_IN_STORE
        )
        var installClicked = false

        composeTestRule.setContent {
            RepoAppDetailScreen(
                app = repoApp,
                installedApp = installed,
                updateItemState = RepoUpdateItemState(
                    packageName = "com.detail.cached",
                    appName = "Cached Detail App",
                    versionName = "2.4",
                    versionCode = 24L,
                    status = RepoUpdateDownloadStatus.DOWNLOADED
                ),
                transferProgress = com.example.model.TransferProgress(),
                translationState = null,
                hasPreviousApp = false,
                hasNextApp = false,
                imageLoader = imageLoader,
                isFavorite = false,
                isTvMode = false,
                onBack = {},
                onToggleFavorite = {},
                onPreviousApp = {},
                onNextApp = {},
                onTranslateAbout = {},
                onInstallVersion = { _, _ -> installClicked = true },
                onOpenInstalledApp = {},
                onUninstallApp = {},
                onCancelTransfer = {}
            )
        }

        composeTestRule.onNodeWithTag("repo_detail_downloaded_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Instalar actualización v2.4").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_detail_install_button").performClick()
        assertTrue(installClicked)
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `storeScreen scroll edge buttons jump to end and start of long list and show refresh banner`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        val apps = (0 until 60).map { idx ->
            val v = StoreVersion(
                fileName = "app_${idx}.apk",
                label = "1.0.$idx",
                url = "http://localhost/apps/app_${idx}.apk",
                sizeBytes = 1_024_000L,
                lastModifiedMillis = 1_700_000_000_000L + idx * 1000L
            )
            StoreApp(
                key = "store_$idx",
                name = "Store Item ${idx.toString().padStart(2, '0')}",
                packageName = "com.longlist.app$idx",
                mdUrl = "http://localhost/md/app_$idx.md",
                iconUrl = null,
                versions = listOf(v),
                latest = v
            )
        }

        val uiState = MainUiState(
            settings = ServerSettings(
                storeSortMode = SortMode.NAME_ASC
            ),
            storeApps = apps,
            isLoadingStore = true,
            storeRefreshStatus = "Reconectando a http://nas.local/webdav/…"
        )
        lateinit var listState: androidx.compose.foundation.lazy.LazyListState

        composeTestRule.setContent {
            listState = rememberLazyListState()
            StoreScreen(
                uiState = uiState,
                isTvMode = false,
                imageLoader = imageLoader,
                listState = listState,
                onSearchChange = {},
                onSortChange = {},
                onFilterChange = {},
                onGrantUsageStats = {},
                onRefresh = {},
                onOpenSettings = {},
                onPickLocalApk = {},
                onOpenAppDetail = {},
                onInstallLatest = { _, _ -> },
                onUploadUpdateCandidate = {}
            )
        }

        // Refresh banner displays even with populated storeApps
        composeTestRule.onNodeWithTag("store_refresh_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Conectando con servidor WebDAV…").assertIsDisplayed()

        // Initially at start of list
        assertEquals(0, listState.firstVisibleItemIndex)
        composeTestRule.onNodeWithTag("store_scroll_bottom_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Expected scroll to bottom of long list, was index ${listState.firstVisibleItemIndex}",
            listState.firstVisibleItemIndex >= 40
        )

        composeTestRule.onNodeWithTag("store_scroll_top_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `installedAppsScreen scroll buttons sit above contextual bottom bar and scroll long list`() {
        val installedList = (0 until 55).map { idx ->
            InstalledAppInfo(
                packageName = "com.inst.item$idx",
                appName = "Installed App ${idx.toString().padStart(2, '0')}",
                versionName = "1.0",
                versionCode = 1L,
                apkPath = "/data/app/item$idx.apk",
                apkSizeBytes = 2_000_000L,
                cacheSizeBytes = 1024L,
                minSdk = 21,
                targetSdk = 34,
                isSystemApp = false,
                lastUpdateTime = 1_700_000_000_000L,
                storeStatus = InstalledStoreStatus.NOT_IN_STORE
            )
        }

        val uiState = MainUiState(
            settings = ServerSettings(installedSortMode = SortMode.NAME_ASC),
            installedApps = installedList,
            selectedPackages = setOf("com.inst.item0")
        )
        lateinit var listState: androidx.compose.foundation.lazy.LazyListState

        composeTestRule.setContent {
            listState = rememberLazyListState()
            InstalledAppsScreen(
                uiState = uiState,
                isTvMode = false,
                listState = listState,
                loadIcon = { null },
                onSearchChange = {},
                onSortChange = {},
                onFilterChange = {},
                onGrantUsageStats = {},
                onToggleSelect = {},
                onSelectAllVisible = {},
                onClearSelection = {},
                onBackupSelected = {},
                onUninstallSelected = {},
                onCancelUninstallMode = {},
                onShareSingleApp = {},
                onShareSelected = {},
                onCancelShareMode = {},
                onOpenAppDetail = {},
                onLaunchApp = {}
            )
        }

        val bottomBarBounds = composeTestRule.onNodeWithTag("backup_selected_button").fetchSemanticsNode().boundsInRoot
        val scrollBottomBounds = composeTestRule.onNodeWithTag("installed_scroll_bottom_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "installed_scroll_bottom_button (${scrollBottomBounds.bottom}) must sit above contextual bar (${bottomBarBounds.top})",
            scrollBottomBounds.bottom <= bottomBarBounds.top + 4f
        )

        composeTestRule.onNodeWithTag("installed_scroll_bottom_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Expected installed list to scroll to end, index=${listState.firstVisibleItemIndex}",
            listState.firstVisibleItemIndex >= 35
        )

        composeTestRule.onNodeWithTag("installed_scroll_top_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
    }

    @Test
    fun `storeTabTopBarRefreshAction shows spinner when refreshing and triggers callback`() {
        var refreshClicks = 0
        composeTestRule.setContent {
            var refreshing by remember { mutableStateOf(false) }
            StoreTabTopBarRefreshAction(
                selectedTab = 1,
                isTvMode = false,
                isRefreshing = refreshing,
                onRefresh = {
                    refreshClicks++
                    refreshing = true
                }
            )
        }

        composeTestRule.onNodeWithTag("top_refresh_button").assertIsDisplayed().performClick()
        assertEquals(1, refreshClicks)
        composeTestRule.onNodeWithTag("top_refresh_spinner").assertIsDisplayed()
    }

    @Test
    fun `webDavClient reconnect clears pool and propfind sends no-cache headers`() = runBlocking {
        val capturedHeaders = CopyOnWriteArrayList<String>()
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            runCatching {
                val client = server.accept()
                client.use { sock ->
                    val input = BufferedInputStream(sock.getInputStream())
                    while (true) {
                        val line = readAsciiLine(input) ?: break
                        if (line.isEmpty()) break
                        capturedHeaders.add(line)
                    }
                    val xmlBody = """<?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:"/>"""
                    val response = buildString {
                        append("HTTP/1.1 207 Multi-Status\r\n")
                        append("Content-Type: application/xml\r\n")
                        append("Content-Length: ${xmlBody.toByteArray().size}\r\n")
                        append("Connection: close\r\n\r\n")
                        append(xmlBody)
                    }
                    sock.getOutputStream().write(response.toByteArray())
                    sock.getOutputStream().flush()
                }
            }
        }

        val targetUrl = "http://127.0.0.1:${server.localPort}/webdav/"
        val client = WebDavClient()
        client.updateSettings(
            ServerSettings(
                servers = listOf(
                    WebDavServerProfile(
                        id = "nocache",
                        name = "NoCache",
                        activeRootUrl = targetUrl,
                        rootUrls = listOf(targetUrl)
                    )
                )
            )
        )
        client.reconnect()
        val entries = client.propfind(targetUrl)
        serverThread.join(3000)
        server.close()

        assertTrue(entries.isEmpty())
        assertTrue(capturedHeaders.any { it.equals("Cache-Control: no-cache", ignoreCase = true) })
        assertTrue(capturedHeaders.any { it.equals("Pragma: no-cache", ignoreCase = true) })
    }

    @Test
    fun `detail screens navigate previous and next on horizontal header swipe gestures`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        var storePrev = 0
        var storeNext = 0
        val storeApp = StoreApp(
            key = "swipe_store",
            name = "Swipe Store App",
            packageName = "com.swipe.store",
            mdUrl = "http://localhost/md/swipe.md",
            versions = listOf(StoreVersion("1.0.apk", "1.0", "http://localhost/1.apk", 1000L, 1000L)),
            latest = StoreVersion("1.0.apk", "1.0", "http://localhost/1.apk", 1000L, 1000L)
        )

        var repoPrev = 0
        var repoNext = 0
        val repoVer = RepoAppVersion("1.0", 1L, "r.apk", "https://example.org/r.apk", 1000L, 1000L)
        val repoApp = RepoApp(
            key = "fdroid::com.swipe.repo",
            repoId = "fdroid",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "com.swipe.repo",
            name = "Swipe Repo App",
            summary = "Resumen",
            description = "Desc",
            lastUpdatedMillis = 1000L,
            versions = listOf(repoVer),
            latest = repoVer
        )

        var instPrev = 0
        var instNext = 0
        val instApp = InstalledAppInfo(
            packageName = "com.swipe.inst",
            appName = "Swipe Inst App",
            versionName = "1.0",
            versionCode = 1L,
            apkPath = "/data/app/s.apk",
            apkSizeBytes = 1024L,
            minSdk = 21,
            targetSdk = 34,
            isSystemApp = false,
            lastUpdateTime = 1000L,
            storeStatus = InstalledStoreStatus.NOT_IN_STORE
        )

        composeTestRule.setContent {
            var which by remember { mutableStateOf(0) }
            Column {
                Button(onClick = { which = 1 }, modifier = Modifier.testTag("show_repo_detail")) { Text("Repo") }
                Button(onClick = { which = 2 }, modifier = Modifier.testTag("show_inst_detail")) { Text("Inst") }
                when (which) {
                    0 -> AppDetailScreen(
                        app = storeApp,
                        markdownContent = "",
                        isMarkdownLoading = false,
                        markdownError = null,
                        transferProgress = com.example.model.TransferProgress(),
                        moveDestinations = emptyList(),
                        imageLoader = imageLoader,
                        hasPreviousApp = true,
                        hasNextApp = true,
                        onBack = {},
                        onPreviousApp = { storePrev++ },
                        onNextApp = { storeNext++ },
                        onInstallVersion = { _, _ -> },
                        onShareVersion = { _, _ -> },
                        onMoveOrCopyApp = { _, _, _, _ -> },
                        onCancelTransfer = {},
                        onSaveMarkdown = { _, _ -> },
                        onAppendLinks = { _, _ -> },
                        onDeleteVersion = { _, _ -> }
                    )
                    1 -> RepoAppDetailScreen(
                        app = repoApp,
                        installedApp = null,
                        transferProgress = com.example.model.TransferProgress(),
                        translationState = null,
                        hasPreviousApp = true,
                        hasNextApp = true,
                        imageLoader = imageLoader,
                        onBack = {},
                        onPreviousApp = { repoPrev++ },
                        onNextApp = { repoNext++ },
                        onTranslateAbout = {},
                        onInstallVersion = { _, _ -> },
                        onOpenInstalledApp = {},
                        onUninstallApp = {},
                        onCancelTransfer = {}
                    )
                    else -> InstalledAppDetailScreen(
                        app = instApp,
                        transferProgress = com.example.model.TransferProgress(),
                        loadIcon = { null },
                        hasPreviousApp = true,
                        hasNextApp = true,
                        onBack = {},
                        onPreviousApp = { instPrev++ },
                        onNextApp = { instNext++ },
                        onLaunchApp = {},
                        onShareApp = {},
                        onBackupApp = {},
                        onUninstallApp = {},
                        onCancelTransfer = {}
                    )
                }
            }
        }

        // Swipe right-to-left => next (>), swipe left-to-right => previous (<)
        composeTestRule.onNodeWithTag("app_detail_header_card").performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithTag("app_detail_header_card").performTouchInput { swipeRight() }
        assertEquals(1, storeNext)
        assertEquals(1, storePrev)

        composeTestRule.onNodeWithTag("show_repo_detail").performClick()
        composeTestRule.onNodeWithTag("repo_detail_header_card").performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithTag("repo_detail_header_card").performTouchInput { swipeRight() }
        assertEquals(1, repoNext)
        assertEquals(1, repoPrev)

        composeTestRule.onNodeWithTag("show_inst_detail").performClick()
        composeTestRule.onNodeWithTag("installed_detail_header_card").performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithTag("installed_detail_header_card").performTouchInput { swipeRight() }
        assertEquals(1, instNext)
        assertEquals(1, instPrev)
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `signature mismatch shows origin repo and blocks install in updates tab and detail screen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repoRepo = FdroidRepoRepository(context)
        val imageLoader = ImageLoader(context)

        val fdroidSigner = "aaaa1111bbbb2222cccc3333dddd4444"
        val izzySigner = "99998888777766665555444433332222"

        val v1Json = """
            {
              "repo": {"name": "F-Droid"},
              "apps": [{"packageName": "org.sig.app", "name": "Sig App", "summary": "Test"}],
              "packages": {
                "org.sig.app": [
                  {"versionName": "1.0", "versionCode": 10, "apkName": "sig_10.apk", "size": 1000, "added": 1000, "signer": "$fdroidSigner"}
                ]
              }
            }
        """.trimIndent()
        val fdroidCfg = RepoConfig(id = "fdroid", name = "F-Droid", url = "https://f-droid.org/repo", enabled = true)
        val parsedFdroid = repoRepo.parseIndexV1Stream(ByteArrayInputStream(v1Json.toByteArray()), fdroidCfg).first
        assertEquals(fdroidSigner, parsedFdroid.single().latest.signerSha256)

        val v2Json = """
            {
              "repo": {"name": {"en-US": "IzzyOnDroid"}},
              "packages": {
                "org.sig.app": {
                  "metadata": {"name": {"en-US": "Sig App"}, "summary": {"en-US": "Test"}, "lastUpdated": 2000},
                  "versions": {
                    "v20": {
                      "added": 2000,
                      "file": {"name": "/sig_20.apk", "size": 1200},
                      "manifest": {"versionName": "2.0", "versionCode": 20, "signer": {"sha256": ["$izzySigner"]}}
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val izzyCfg = RepoConfig(id = "izzy", name = "IzzyOnDroid", url = "https://apt.izzysoft.de/fdroid/repo", enabled = true)
        val parsedIzzy = repoRepo.parseIndexV2Stream(ByteArrayInputStream(v2Json.toByteArray()), izzyCfg).first
        val izzyApp = parsedIzzy.single()
        assertEquals(izzySigner, izzyApp.latest.signerSha256)

        val installed = InstalledAppInfo(
            packageName = "org.sig.app",
            appName = "Sig App",
            versionName = "1.0",
            versionCode = 10L,
            apkPath = "/data/app/sig.apk",
            apkSizeBytes = 1000L,
            minSdk = 21,
            targetSdk = 34,
            isSystemApp = false,
            lastUpdateTime = 1000L,
            storeStatus = InstalledStoreStatus.NOT_IN_STORE,
            signerSha256 = fdroidSigner
        )

        val (originId, originName) = RepoSignatureUtil.resolveInstalledOrigin(
            installed = installed,
            allRepoApps = parsedFdroid + parsedIzzy,
            recordedHint = InstalledAppOriginHint("org.sig.app", "fdroid", "F-Droid", fdroidSigner)
        )
        assertEquals("fdroid", originId)
        assertEquals("F-Droid", originName)

        val (isCompat, reason) = RepoSignatureUtil.checkSignatureCompatibility(
            installed = installed.copy(installedOriginRepoId = originId, installedOriginRepoName = originName),
            candidateApp = izzyApp
        )
        assertFalse(isCompat)
        assertTrue(reason.contains("F-Droid"))

        val candidate = RepoUpdateCandidate(
            repoApp = izzyApp,
            installedApp = installed.copy(installedOriginRepoId = originId, installedOriginRepoName = originName),
            installedSignerSha256 = fdroidSigner,
            installedOriginRepoId = originId,
            installedOriginRepoName = originName,
            isSignatureCompatible = false,
            incompatibilityReason = reason
        )

        val uiState = MainUiState(
            settings = ServerSettings(repositories = listOf(fdroidCfg, izzyCfg)),
            selectedRepoSubTab = RepoSubTab.UPDATES,
            repoApps = parsedFdroid + parsedIzzy,
            installedApps = listOf(candidate.installedApp),
            repoUpdates = listOf(candidate)
        )

        composeTestRule.setContent {
            var showDetail by remember { mutableStateOf(false) }
            Column {
                Button(onClick = { showDetail = true }, modifier = Modifier.testTag("open_incompat_detail")) {
                    Text("Open Detail")
                }
                if (!showDetail) {
                    RepositoriesScreen(
                        uiState = uiState,
                        isTvMode = false,
                        imageLoader = imageLoader,
                        onSelectSubTab = {},
                        onSearchChange = {},
                        onCloseSearch = {},
                        onClearSourceFilter = {},
                        onSyncRepositories = {},
                        onCancelSyncRepositories = {},
                        onOpenRepoSettings = {},
                        onOpenAppDetail = {},
                        onInstallApp = { _, _ -> },
                        onUpdateAll = {},
                        onCancelUpdateAll = {}
                    )
                } else {
                    RepoAppDetailScreen(
                        app = izzyApp,
                        installedApp = candidate.installedApp,
                        transferProgress = com.example.model.TransferProgress(),
                        translationState = null,
                        hasPreviousApp = false,
                        hasNextApp = false,
                        imageLoader = imageLoader,
                        onBack = {},
                        onPreviousApp = {},
                        onNextApp = {},
                        onTranslateAbout = {},
                        onInstallVersion = { _, _ -> },
                        onOpenInstalledApp = {},
                        onUninstallApp = {},
                        onCancelTransfer = {}
                    )
                }
            }
        }

        // Incompatible update remains visible with origin badge and disabled button
        composeTestRule.onNodeWithTag("repo_update_origin_pill_org.sig.app", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_update_incompatible_badge_org.sig.app", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_update_incompatible_reason_org.sig.app", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_update_action_button_org.sig.app").assertIsNotEnabled()

        // Detail screen displays signature mismatch warning and disables install
        composeTestRule.onNodeWithTag("open_incompat_detail").performClick()
        composeTestRule.onNodeWithTag("repo_detail_origin_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_detail_signature_warning").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_detail_install_button").assertIsNotEnabled()
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `popular repositories catalog and RepositoriesManagerDialog allow adding presets and GitHub repos`() {
        val popular = RepoConfig.popularRepositories()
        assertTrue(popular.any { it.name.contains("Brave", ignoreCase = true) })
        assertTrue(popular.any { it.name.contains("F-Droid", ignoreCase = true) })
        assertTrue(popular.any { it.name.contains("IzzyOnDroid", ignoreCase = true) })
        assertTrue(popular.any { it.name.contains("NewPipe", ignoreCase = true) })
        assertTrue(popular.all { it.url.startsWith("https://") })

        var addedPreset: RepoConfig? = null
        var addedGitHubUrl: String? = null
        var addedGitHubName: String? = null

        composeTestRule.setContent {
            RepositoriesManagerDialog(
                repositories = listOf(RepoConfig.defaultRepositories().first()),
                gitHubRepos = listOf(
                    GitHubReposUtil.buildProject("TeamNewPipe", "NewPipe", "NewPipe GitHub")
                        .copy(knownPackageName = "org.schabi.newpipe", latestVersionTag = "v0.27.5")
                ),
                isTvMode = false,
                onDismiss = {},
                onAddRepository = { _, _, _ -> },
                onAddPresetRepository = { addedPreset = it },
                onUpdateRepository = { _, _, _, _, _ -> },
                onToggleEnabled = {},
                onRemoveRepository = {},
                onAddGitHubRepo = { u, n ->
                    addedGitHubUrl = u
                    addedGitHubName = n
                },
                onToggleGitHubRepo = {},
                onRemoveGitHubRepo = {},
                onRestoreDefaults = {},
                onSyncNow = {}
            )
        }

        // GitHub project card and popular preset button render and work
        composeTestRule.onNodeWithTag("github_repo_card_github:teamnewpipe/newpipe").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("popular_repo_add_preset_brave").performScrollTo().performClick()
        assertEquals("preset_brave", addedPreset?.id)

        // Open GitHub project dialog from manager and submit URL
        composeTestRule.onNodeWithTag("github_repo_add_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("github_repo_save_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("github_repo_url_input").performTextInput("https://github.com/bitwarden/android")
        composeTestRule.onNodeWithTag("github_repo_name_input").performTextInput("Bitwarden GitHub")
        composeTestRule.onNodeWithTag("github_repo_save_button").assertIsEnabled().performClick()
        assertEquals("https://github.com/bitwarden/android", addedGitHubUrl)
        assertEquals("Bitwarden GitHub", addedGitHubName)
    }

    @Test
    fun `githubReposUtil storeRepository webdav sync and fdroidRepoRepository releases parsing work end to end`() = runBlocking {
        // 1. URL parsing & repositorio_github.json roundtrip
        assertEquals("TeamNewPipe" to "NewPipe", GitHubReposUtil.parseGitHubRepoInput("https://github.com/TeamNewPipe/NewPipe.git/releases"))
        assertEquals("brave" to "brave-browser", GitHubReposUtil.parseGitHubRepoInput("brave/brave-browser"))
        assertNull(GitHubReposUtil.parseGitHubRepoInput("https://gitlab.com/foo/bar"))

        val project = GitHubReposUtil.buildProject("TeamNewPipe", "NewPipe", "NewPipe GitHub")
            .copy(knownPackageName = "org.schabi.newpipe", latestVersionTag = "v0.27.5")
        val json = GitHubReposUtil.serializeGitHubReposJson(listOf(project))
        val parsedList = GitHubReposUtil.parseGitHubReposJson(json)
        assertEquals(1, parsedList.size)
        assertEquals("org.schabi.newpipe", parsedList.single().knownPackageName)

        // 2. Semantic version comparison
        val candNew = RepoAppVersion("0.28.0", 99L, "NewPipe.apk", "https://example.org/n.apk", 1000L, 1000L, isSyntheticVersionCode = true)
        val installedOld = InstalledAppInfo(
            packageName = "org.schabi.newpipe",
            appName = "NewPipe",
            versionName = "0.27.5",
            versionCode = 999L,
            apkPath = "/data/app/n.apk",
            apkSizeBytes = 1000L,
            minSdk = 21,
            targetSdk = 34,
            isSystemApp = false,
            lastUpdateTime = 1000L,
            storeStatus = InstalledStoreStatus.NOT_IN_STORE
        )
        assertTrue(RepoVersionCompareUtil.isVersionNewer(candNew, installedOld, isGitHubSource = true))

        // 3. StoreRepository WebDAV PUT/GET for repositorio_github.json + GitHub API Releases sync
        var storedJsonBody = ""
        val releasesJson = """
            [
              {
                "tag_name": "v0.28.0",
                "name": "NewPipe 0.28.0",
                "prerelease": false,
                "draft": false,
                "published_at": "2026-11-01T12:00:00Z",
                "body": "## Changelog\n- Faster playback",
                "assets": [
                  {
                    "name": "NewPipe_v0.28.0.apk",
                    "browser_download_url": "https://github.com/TeamNewPipe/NewPipe/releases/download/v0.28.0/NewPipe_v0.28.0.apk",
                    "size": 9876543,
                    "content_type": "application/vnd.android.package-archive"
                  }
                ]
              }
            ]
        """.trimIndent()

        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            runCatching {
                repeat(3) {
                    val client = server.accept()
                    client.use { sock ->
                        val input = BufferedInputStream(sock.getInputStream())
                        val reqLine = readAsciiLine(input) ?: return@use
                        var contentLen = 0
                        while (true) {
                            val line = readAsciiLine(input) ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Content-Length:", ignoreCase = true)) {
                                contentLen = line.substringAfter(":").trim().toIntOrNull() ?: 0
                            }
                        }
                        val bodyBytes = if (contentLen > 0) input.readNBytes(contentLen) else ByteArray(0)
                        when {
                            reqLine.startsWith("PUT ") -> {
                                storedJsonBody = bodyBytes.toString(Charsets.UTF_8)
                                sock.getOutputStream().write("HTTP/1.1 201 Created\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                            }
                            reqLine.startsWith("GET /webdav/${StoreRepository.GITHUB_REPOS_FILE_NAME}") -> {
                                val bytes = storedJsonBody.toByteArray(Charsets.UTF_8)
                                val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                                sock.getOutputStream().write(hdr.toByteArray())
                                sock.getOutputStream().write(bytes)
                            }
                            reqLine.startsWith("GET /repos/TeamNewPipe/NewPipe/releases") -> {
                                val bytes = releasesJson.toByteArray(Charsets.UTF_8)
                                val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                                sock.getOutputStream().write(hdr.toByteArray())
                                sock.getOutputStream().write(bytes)
                            }
                            else -> {
                                sock.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                            }
                        }
                        sock.getOutputStream().flush()
                    }
                }
            }
        }

        val baseUrl = "http://127.0.0.1:${server.localPort}"
        val webDavClient = WebDavClient()
        val settings = ServerSettings(
            servers = listOf(
                WebDavServerProfile(
                    id = "gh_srv",
                    name = "GH Test",
                    activeRootUrl = "$baseUrl/webdav/",
                    rootUrls = listOf("$baseUrl/webdav/")
                )
            )
        )
        webDavClient.updateSettings(settings)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storeRepo = StoreRepository(webDavClient, SettingsRepository(context))
        storeRepo.saveGitHubRepos(settings, listOf(project))
        val loadedFromWebDav = storeRepo.loadGitHubRepos(settings)
        assertNotNull(loadedFromWebDav)
        assertEquals(1, loadedFromWebDav!!.size)
        assertEquals("TeamNewPipe", loadedFromWebDav.single().owner)

        val fdroidRepo = FdroidRepoRepository(context, gitHubApiBaseUrl = baseUrl)
        val syncRes = fdroidRepo.syncRepositories(
            repos = emptyList(),
            gitHubProjects = listOf(project),
            onProgress = { _, _ -> }
        )
        serverThread.join(3000)
        server.close()

        assertTrue(syncRes.failedRepos.isEmpty())
        assertEquals(1, syncRes.apps.size)
        val ghApp = syncRes.apps.single()
        assertEquals("0.28.0", ghApp.latest.versionName)
        assertEquals("NewPipe_v0.28.0.apk", ghApp.latest.apkName)
        assertTrue(ghApp.isGitHubSource)
    }

    @Test
    fun `moreMenu places Agregar repo GitHub item directly above Favoritos and opens AddGitHubRepoDialog`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ui.MainViewModel(app)
        composeTestRule.setContent {
            WdAndroidStoreApp(viewModel = vm)
        }

        composeTestRule.onNodeWithTag("top_more_menu_button").performClick()
        val ghBounds = composeTestRule.onNodeWithTag("menu_add_github_repo_item").fetchSemanticsNode().boundsInRoot
        val favBounds = composeTestRule.onNodeWithTag("menu_favorites_item").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Agregar repo GitHub (${ghBounds.bottom}) must be above Favoritos (${favBounds.top})",
            ghBounds.bottom <= favBounds.top + 4f
        )

        composeTestRule.onNodeWithTag("menu_add_github_repo_item").performClick()
        composeTestRule.onNodeWithTag("github_repo_url_input").assertIsDisplayed()
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `source filter dropdown exposes GitHub entry and filters all GitHub apps across repos`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fdroidApp = RepoApp(
            key = "fdroid::org.fdroid.app",
            repoId = "fdroid_official",
            repoName = "F-Droid",
            repoBaseUrl = "https://f-droid.org/repo",
            packageName = "org.fdroid.app",
            name = "FDroid Only App",
            summary = "From F-Droid",
            description = "",
            versions = listOf(RepoAppVersion("1.0", 1L, "f.apk", "https://example.org/f.apk", 100L, 1000L)),
            latest = RepoAppVersion("1.0", 1L, "f.apk", "https://example.org/f.apk", 100L, 1000L)
        )
        val ghApp1 = RepoApp(
            key = "github:owner1/app1::com.gh.one",
            repoId = "github:owner1/app1",
            repoName = "GitHub · App One",
            repoBaseUrl = "https://github.com/owner1/app1",
            packageName = "com.gh.one",
            name = "GitHub One",
            summary = "First GH",
            description = "",
            versions = listOf(RepoAppVersion("1.0", 1L, "g1.apk", "https://example.org/g1.apk", 100L, 2000L, isSyntheticVersionCode = true)),
            latest = RepoAppVersion("1.0", 1L, "g1.apk", "https://example.org/g1.apk", 100L, 2000L, isSyntheticVersionCode = true),
            lastUpdatedMillis = 2000L
        )
        val ghApp2 = RepoApp(
            key = "github:owner2/app2::com.gh.two",
            repoId = "github:owner2/app2",
            repoName = "GitHub · App Two",
            repoBaseUrl = "https://github.com/owner2/app2",
            packageName = "com.gh.two",
            name = "GitHub Two",
            summary = "Second GH",
            description = "",
            versions = listOf(RepoAppVersion("2.0", 2L, "g2.apk", "https://example.org/g2.apk", 100L, 3000L, isSyntheticVersionCode = true)),
            latest = RepoAppVersion("2.0", 2L, "g2.apk", "https://example.org/g2.apk", 100L, 3000L, isSyntheticVersionCode = true),
            lastUpdatedMillis = 3000L
        )

        val allApps = listOf(fdroidApp, ghApp1, ghApp2)
        val onlyGitHubExplore = RepoFilterSortUtil.filterAndSortExplore(
            apps = allApps,
            query = "",
            sourceId = GitHubReposUtil.ALL_GITHUB_SOURCE_ID,
            sortMode = RepoSortMode.RECENTLY_UPDATED
        )
        assertEquals(listOf("com.gh.two", "com.gh.one"), onlyGitHubExplore.map { it.packageName })

        val vm = com.example.ui.MainViewModel(context.applicationContext as android.app.Application)
        composeTestRule.setContent {
            WdAndroidStoreApp(viewModel = vm)
        }
        composeTestRule.onNodeWithTag("repo_top_source_filter_button").performClick()
        composeTestRule.onNodeWithTag("repo_source_github_all").assertIsDisplayed().performClick()
        assertEquals(GitHubReposUtil.ALL_GITHUB_SOURCE_ID, vm.uiState.value.selectedRepoSourceId)
    }

    @Config(qualifiers = "w600dp-h1000dp")
    @Test
    fun `incompatible update and multi-apk github release allow choosing specific apk to download`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        val multiReleasesJson = """
            [
              {
                "tag_name": "v2.5.0",
                "name": "MultiApp 2.5.0",
                "draft": false,
                "published_at": "2026-11-15T10:00:00Z",
                "body": "Multi ABI release",
                "assets": [
                  {
                    "name": "MultiApp-arm64-v8a.apk",
                    "browser_download_url": "https://example.org/MultiApp-arm64-v8a.apk",
                    "size": 4500000
                  },
                  {
                    "name": "MultiApp-universal.apk",
                    "browser_download_url": "https://example.org/MultiApp-universal.apk",
                    "size": 8200000
                  }
                ]
              }
            ]
        """.trimIndent()

        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            runCatching {
                server.accept().use { sock ->
                    val input = BufferedInputStream(sock.getInputStream())
                    while (true) {
                        val line = readAsciiLine(input) ?: break
                        if (line.isEmpty()) break
                    }
                    val bytes = multiReleasesJson.toByteArray(Charsets.UTF_8)
                    val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    sock.getOutputStream().write(hdr.toByteArray())
                    sock.getOutputStream().write(bytes)
                    sock.getOutputStream().flush()
                }
            }
        }

        val ghProject = GitHubReposUtil.buildProject("MultiOrg", "MultiApp", "MultiApp GH")
            .copy(knownPackageName = "org.multi.app", knownSignerSha256 = "aaaa2222")
        val fdroidRepo = FdroidRepoRepository(context, gitHubApiBaseUrl = "http://127.0.0.1:${server.localPort}")
        val (parsedApps, _) = fdroidRepo.fetchSingleGitHubRepo(ghProject) { _, _ -> }
        serverThread.join(2000)
        server.close()

        val parsedApp = parsedApps.single()
        assertEquals(2, parsedApp.latest.apkAssets.size)
        assertTrue(parsedApp.hasMultipleApkOptions)

        val installed = InstalledAppInfo(
            packageName = "org.multi.app",
            appName = "MultiApp",
            versionName = "2.0.0",
            versionCode = 10L,
            apkPath = "/data/app/multi.apk",
            apkSizeBytes = 1000L,
            minSdk = 24,
            targetSdk = 35,
            isSystemApp = false,
            lastUpdateTime = 1000L,
            signerSha256 = "ffff9999",
            installedOriginRepoId = "fdroid_official",
            installedOriginRepoName = "F-Droid"
        )
        val cand = RepoUpdateCandidate(
            repoApp = parsedApp,
            installedApp = installed,
            installedSignerSha256 = "ffff9999",
            installedOriginRepoId = "fdroid_official",
            installedOriginRepoName = "F-Droid",
            isSignatureCompatible = false,
            incompatibilityReason = "Instalada desde F-Droid: firma distinta"
        )

        var chosenAsset: RepoApkAsset? = null
        var overrideFlag: Boolean? = null

        composeTestRule.setContent {
            RepositoriesScreen(
                uiState = MainUiState(
                    settings = ServerSettings(repositories = emptyList()),
                    gitHubRepos = listOf(ghProject),
                    selectedRepoSubTab = RepoSubTab.UPDATES,
                    repoApps = listOf(parsedApp),
                    installedApps = listOf(installed),
                    repoUpdates = listOf(cand)
                ),
                isTvMode = false,
                imageLoader = imageLoader,
                onSelectSubTab = {},
                onSearchChange = {},
                onCloseSearch = {},
                onClearSourceFilter = {},
                onSyncRepositories = {},
                onCancelSyncRepositories = {},
                onOpenRepoSettings = {},
                onOpenAppDetail = {},
                onInstallApp = { _, _ -> },
                onInstallApkChoice = { _, _, asset, allowOverride ->
                    chosenAsset = asset
                    overrideFlag = allowOverride
                },
                onUpdateAll = {},
                onCancelUpdateAll = {}
            )
        }

        composeTestRule.onNodeWithTag("repo_update_action_button_org.multi.app").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("repo_update_choose_apk_org.multi.app").assertIsEnabled().performClick()
        composeTestRule.onNodeWithTag("apk_choice_row_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("apk_choice_row_1").assertIsDisplayed().performClick()

        assertNotNull(chosenAsset)
        assertTrue(chosenAsset!!.fileName.endsWith(".apk"))
        assertEquals(true, overrideFlag)
    }

    @Test
    fun `github single update download completes without stalling and launches ACTION_VIEW installer`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ui.MainViewModel(app)

        val apkPayload = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00)
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            runCatching {
                server.accept().use { sock ->
                    val input = BufferedInputStream(sock.getInputStream())
                    while (true) {
                        val line = readAsciiLine(input) ?: break
                        if (line.isEmpty()) break
                    }
                    val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/vnd.android.package-archive\r\nContent-Length: ${apkPayload.size}\r\nConnection: close\r\n\r\n"
                    sock.getOutputStream().write(hdr.toByteArray())
                    sock.getOutputStream().write(apkPayload)
                    sock.getOutputStream().flush()
                }
            }
        }

        val apkUrl = "http://127.0.0.1:${server.localPort}/SampleApp-universal.apk"
        val version = RepoAppVersion(
            versionName = "1.2.3",
            versionCode = 1002003000L,
            apkName = "SampleApp-universal.apk",
            apkUrl = apkUrl,
            sizeBytes = apkPayload.size.toLong(),
            addedMillis = 1000L,
            isSyntheticVersionCode = true
        )
        val ghApp = RepoApp(
            key = "github:sample/app::github.sample.app",
            repoId = "github:sample/app",
            repoName = "GitHub · Sample",
            repoBaseUrl = "https://github.com/sample/app",
            packageName = "github.sample.app",
            name = "Sample",
            summary = "Sample GH app",
            description = "",
            versions = listOf(version),
            latest = version
        )

        vm.installRepoVersion(ghApp, version)
        val deadline = System.currentTimeMillis() + 5000L
        var finalState: RepoUpdateItemState? = null
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val st = vm.uiState.value.repoUpdateItemStates["github.sample.app"]
            if (st != null && st.status != RepoUpdateDownloadStatus.DOWNLOADING) {
                finalState = st
                break
            }
            kotlinx.coroutines.delay(50L)
        }
        serverThread.join(2000)
        server.close()

        assertNotNull("Expected RepoUpdateItemState after download", finalState)
        assertEquals(RepoUpdateDownloadStatus.DOWNLOADED, finalState!!.status)
        assertNotNull(finalState.pendingRecord)

        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val startedIntent = Shadows.shadowOf(app).nextStartedActivity
        if (startedIntent != null) {
            assertEquals(Intent.ACTION_VIEW, startedIntent.action)
        } else {
            // In Robolectric when canRequestPackageInstalls() defaults to false, ViewModel opens permission prompt cleanly without stalling in INSTALLING
            assertNotNull(vm.uiState.value.pendingInstallNeedsPermission)
        }
    }

    @Test
    fun `buildApkInstallerIntent converts non-FileProvider content uri into FileProvider uri`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val deviceAppManager = DeviceAppManager(context, settingsRepo)

        val contentUri = Uri.parse("content://media/external/downloads/9876")
        val fakeApkBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00)
        Shadows.shadowOf(context.contentResolver).registerInputStream(
            contentUri,
            ByteArrayInputStream(fakeApkBytes)
        )

        val record = PendingInstallRecord(
            packageName = "org.example.mediaapk",
            versionCode = 42L,
            appName = "Media App",
            fileUriString = contentUri.toString(),
            filePath = null
        )

        val intent = deviceAppManager.buildApkInstallerIntent(record)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("application/vnd.android.package-archive", intent.type)
        assertEquals("${context.packageName}.fileprovider", intent.data?.authority)
        assertTrue((intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        val tmpDir = File(context.cacheDir, "install_tmp")
        assertTrue(tmpDir.exists() && (tmpDir.listFiles()?.isNotEmpty() == true))
    }

    @Test
    fun `syncRepositories with targetSourceId syncs only filtered repo and preserves other cached repos`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fdroidRepo = FdroidRepoRepository(context)

        val repoAIndexV2 = """
            {
              "repo": {"name": {"en-US": "Repo Alpha"}},
              "packages": {
                "org.alpha.updated": {
                  "metadata": {"name": {"en-US": "Alpha Updated"}, "summary": {"en-US": "Fresh"}, "lastUpdated": 5000},
                  "versions": {
                    "v20": {
                      "added": 5000,
                      "file": {"name": "/alpha_20.apk", "size": 1024},
                      "manifest": {"versionName": "2.0", "versionCode": 20}
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val serverARequests = AtomicInteger(0)
        val serverBRequests = AtomicInteger(0)

        val serverA = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverB = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))

        val threadA = thread(isDaemon = true) {
            while (!serverA.isClosed) {
                val sock = runCatching { serverA.accept() }.getOrNull() ?: break
                serverARequests.incrementAndGet()
                runCatching {
                    sock.use { s ->
                        val input = BufferedInputStream(s.getInputStream())
                        var path = "/"
                        val firstLine = readAsciiLine(input)
                        if (firstLine != null) {
                            path = firstLine.split(" ").getOrNull(1) ?: "/"
                        }
                        while (true) {
                            val line = readAsciiLine(input) ?: break
                            if (line.isEmpty()) break
                        }
                        if (path.contains("index-v2.json")) {
                            val bytes = repoAIndexV2.toByteArray(Charsets.UTF_8)
                            val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                            s.getOutputStream().write(hdr.toByteArray())
                            s.getOutputStream().write(bytes)
                        } else {
                            val hdr = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                            s.getOutputStream().write(hdr.toByteArray())
                        }
                        s.getOutputStream().flush()
                    }
                }
            }
        }
        val threadB = thread(isDaemon = true) {
            while (!serverB.isClosed) {
                val sock = runCatching { serverB.accept() }.getOrNull() ?: break
                serverBRequests.incrementAndGet()
                runCatching { sock.close() }
            }
        }

        val repoA = RepoConfig(
            id = "repo_alpha",
            name = "Repo Alpha",
            url = "http://127.0.0.1:${serverA.localPort}/repo",
            enabled = true
        )
        val repoB = RepoConfig(
            id = "repo_beta",
            name = "Repo Beta",
            url = "http://127.0.0.1:${serverB.localPort}/repo",
            enabled = true
        )

        val cachedOldAlpha = RepoApp(
            key = "repo_alpha::org.alpha.old",
            repoId = "repo_alpha",
            repoName = "Repo Alpha",
            repoBaseUrl = repoA.url,
            packageName = "org.alpha.old",
            name = "Alpha Old",
            summary = "Old",
            description = "",
            versions = listOf(RepoAppVersion("1.0", 10L, "a10.apk", "${repoA.url}/a10.apk", 100L, 1000L)),
            latest = RepoAppVersion("1.0", 10L, "a10.apk", "${repoA.url}/a10.apk", 100L, 1000L)
        )
        val cachedBeta = RepoApp(
            key = "repo_beta::org.beta.cached",
            repoId = "repo_beta",
            repoName = "Repo Beta",
            repoBaseUrl = repoB.url,
            packageName = "org.beta.cached",
            name = "Beta Cached",
            summary = "Keep me",
            description = "",
            versions = listOf(RepoAppVersion("1.5", 15L, "b15.apk", "${repoB.url}/b15.apk", 200L, 2000L)),
            latest = RepoAppVersion("1.5", 15L, "b15.apk", "${repoB.url}/b15.apk", 200L, 2000L)
        )
        fdroidRepo.saveCachedApps(listOf(cachedOldAlpha, cachedBeta))

        val syncRes = fdroidRepo.syncRepositories(
            repos = listOf(repoA, repoB),
            gitHubProjects = emptyList(),
            targetSourceId = "repo_alpha"
        ) { _, _ -> }

        serverA.close()
        serverB.close()
        threadA.join(1500)
        threadB.join(1500)

        assertTrue("Expected server A to be queried", serverARequests.get() > 0)
        assertEquals("Expected untouched server B not to be queried", 0, serverBRequests.get())
        assertEquals("repo_alpha", syncRes.targetSourceId)
        assertEquals(mapOf("repo_alpha" to 1), syncRes.syncedRepoCounts)
        assertEquals(
            setOf("org.alpha.updated", "org.beta.cached"),
            syncRes.apps.map { it.packageName }.toSet()
        )
        assertEquals(
            setOf("org.alpha.updated", "org.beta.cached"),
            fdroidRepo.loadCachedApps(listOf(repoA, repoB)).map { it.packageName }.toSet()
        )
    }

    @Test
    fun `MainViewModel syncRepositories passes filtered targetSourceId to RepoSyncService and preserves ALL_GITHUB_SOURCE_ID`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val settingsRepo = SettingsRepository(app)
        val repoA = RepoConfig(id = "repo_a", name = "Repo A", url = "https://example.org/a", enabled = true)
        val repoB = RepoConfig(id = "repo_b", name = "Repo B", url = "https://example.org/b", enabled = true)
        settingsRepo.addPresetRepository(repoA)
        settingsRepo.addPresetRepository(repoB)
        val baseSettings = settingsRepo.getSettings()
        val ghProject = GitHubReposUtil.buildProject("Owner", "DemoRepo", "DemoRepo")
        settingsRepo.saveCachedGitHubRepos(baseSettings.normalizedBaseUrl, listOf(ghProject))

        val vm = com.example.ui.MainViewModel(app)
        val settleDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < settleDeadline &&
            vm.uiState.value.settings.repositories.none { it.id == "repo_a" }
        ) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(25L)
        }
        while (Shadows.shadowOf(app).nextStartedService != null) { /* drain queue */ }

        vm.setSelectedRepoSourceFilter("repo_a")
        vm.syncRepositories()
        val firstStartDeadline = System.currentTimeMillis() + 3000L
        var firstServiceIntent: Intent? = null
        while (System.currentTimeMillis() < firstStartDeadline && firstServiceIntent == null) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            firstServiceIntent = Shadows.shadowOf(app).nextStartedService
            if (firstServiceIntent == null) kotlinx.coroutines.delay(25L)
        }
        assertNotNull(firstServiceIntent)
        assertEquals(RepoSyncService.ACTION_START_SYNC, firstServiceIntent!!.action)
        assertEquals("repo_a", firstServiceIntent.getStringExtra(RepoSyncService.EXTRA_TARGET_SOURCE_ID))

        vm.setSelectedRepoSourceFilter(GitHubReposUtil.ALL_GITHUB_SOURCE_ID)
        settingsRepo.updateRepoSyncStats("repo_a", System.currentTimeMillis(), 5, null)
        kotlinx.coroutines.delay(100L)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(GitHubReposUtil.ALL_GITHUB_SOURCE_ID, vm.uiState.value.selectedRepoSourceId)

        vm.syncRepositories()
        val secondStartDeadline = System.currentTimeMillis() + 3000L
        var secondServiceIntent: Intent? = null
        while (System.currentTimeMillis() < secondStartDeadline && secondServiceIntent == null) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            secondServiceIntent = Shadows.shadowOf(app).nextStartedService
            if (secondServiceIntent == null) kotlinx.coroutines.delay(25L)
        }
        assertNotNull(secondServiceIntent)
        assertEquals(
            GitHubReposUtil.ALL_GITHUB_SOURCE_ID,
            secondServiceIntent!!.getStringExtra(RepoSyncService.EXTRA_TARGET_SOURCE_ID)
        )
    }

    @Test
    fun `downloadHttpApkToDownloads stores direct FileProvider file and installRepoVersion launches immediately despite slow WebDAV`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val settingsRepo = SettingsRepository(app)
        val deviceAppManager = DeviceAppManager(app, settingsRepo)

        // Slow/stalled WebDAV server that blocks for 4 seconds on any connection
        val slowWebDav = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val slowThread = thread(isDaemon = true) {
            while (!slowWebDav.isClosed) {
                val sock = runCatching { slowWebDav.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    runCatching {
                        Thread.sleep(4000L)
                        sock.close()
                    }
                }
            }
        }
        settingsRepo.saveServerCredentials(
            baseUrl = "http://127.0.0.1:${slowWebDav.localPort}/webdav/",
            username = "u",
            password = "p"
        )

        val apkPayload = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00)
        val apkServer = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val apkThread = thread(isDaemon = true) {
            repeat(2) {
                val sock = runCatching { apkServer.accept() }.getOrNull() ?: return@repeat
                runCatching {
                    sock.use { s ->
                        val input = BufferedInputStream(s.getInputStream())
                        while (true) {
                            val line = readAsciiLine(input) ?: break
                            if (line.isEmpty()) break
                        }
                        val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/vnd.android.package-archive\r\nContent-Length: ${apkPayload.size}\r\nConnection: close\r\n\r\n"
                        s.getOutputStream().write(hdr.toByteArray())
                        s.getOutputStream().write(apkPayload)
                        s.getOutputStream().flush()
                    }
                }
            }
        }

        val directRecord = deviceAppManager.downloadHttpApkToDownloads(
            httpClient = okhttp3.OkHttpClient(),
            appName = "FastApp",
            packageName = "org.fast.app",
            versionName = "1.0",
            versionCode = 1L,
            apkUrl = "http://127.0.0.1:${apkServer.localPort}/fast.apk",
            expectedSize = apkPayload.size.toLong(),
            onProgress = { _, _ -> }
        )
        assertNotNull(directRecord.filePath)
        assertTrue(File(directRecord.filePath!!).exists())
        assertTrue(directRecord.fileUriString.startsWith("content://${app.packageName}.fileprovider/"))

        val vm = com.example.ui.MainViewModel(app)
        val ghProj = GitHubReposUtil.buildProject("FastOrg", "FastRepo", "FastRepo")
        settingsRepo.saveCachedGitHubRepos(settingsRepo.getSettings().normalizedBaseUrl, listOf(ghProj))

        val version = RepoAppVersion(
            versionName = "2.0.0",
            versionCode = 2000000L,
            apkName = "FastRepo-universal.apk",
            apkUrl = "http://127.0.0.1:${apkServer.localPort}/FastRepo-universal.apk",
            sizeBytes = apkPayload.size.toLong(),
            addedMillis = 2000L,
            isSyntheticVersionCode = true
        )
        val ghApp = RepoApp(
            key = "${ghProj.repoId}::github.fastorg.fastrepo",
            repoId = ghProj.repoId,
            repoName = ghProj.displayRepoName,
            repoBaseUrl = ghProj.url,
            packageName = "github.fastorg.fastrepo",
            name = "FastRepo",
            summary = "Fast GH app",
            description = "",
            versions = listOf(version),
            latest = version
        )

        val startMs = System.currentTimeMillis()
        vm.installRepoVersion(ghApp, version)
        val deadline = startMs + 1500L
        var doneState: RepoUpdateItemState? = null
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val st = vm.uiState.value.repoUpdateItemStates["github.fastorg.fastrepo"]
            if (st != null && st.status == RepoUpdateDownloadStatus.DOWNLOADED) {
                doneState = st
                break
            }
            kotlinx.coroutines.delay(25L)
        }
        val elapsedMs = System.currentTimeMillis() - startMs

        apkServer.close()
        slowWebDav.close()
        apkThread.join(1500)
        slowThread.join(1500)

        assertNotNull("Expected DOWNLOADED state immediately after download", doneState)
        assertNotNull(doneState!!.pendingRecord?.filePath)
        assertTrue("Expected install launch under 1500ms without WebDAV wait, took ${elapsedMs}ms", elapsedMs < 1500L)
    }

    @Test
    fun `startSequentialInstallDownloaded launches ACTION_VIEW sequentially and skips failing apps cleanly`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val settingsRepo = SettingsRepository(app)
        settingsRepo.setUnattendedInstallEnabled(false)
        val fdroidRepo = com.example.data.FdroidRepoRepository(app)
        val repoCfg = RepoConfig(id = "fdroid", name = "F-Droid", url = "https://f-droid.org/repo", enabled = true)
        settingsRepo.addPresetRepository(repoCfg)

        val pkgs = listOf("org.seq.one", "org.seq.two", "org.seq.three")
        val tmpDir = File(app.cacheDir, "install_tmp").apply { mkdirs() }
        val repoApps = pkgs.mapIndexed { idx, pkg ->
            val apkFile = File(tmpDir, "seq_${idx + 1}.apk").apply {
                writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00))
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(
                app,
                "${app.packageName}.fileprovider",
                apkFile
            )
            settingsRepo.addPendingInstall(
                PendingInstallRecord(
                    packageName = pkg,
                    versionCode = 20L,
                    appName = "Seq App ${idx + 1}",
                    fileUriString = uri.toString(),
                    filePath = apkFile.absolutePath
                )
            )
            val v = RepoAppVersion(
                versionName = "2.0",
                versionCode = 20L,
                apkName = "seq_${idx + 1}.apk",
                apkUrl = "https://example.org/seq_${idx + 1}.apk",
                sizeBytes = apkFile.length(),
                addedMillis = 2000L + idx
            )
            RepoApp(
                key = "fdroid::$pkg",
                repoId = "fdroid",
                repoName = "F-Droid",
                repoBaseUrl = "https://f-droid.org/repo",
                packageName = pkg,
                name = "Seq App ${idx + 1}",
                summary = "Seq summary",
                description = "",
                versions = listOf(v),
                latest = v
            )
        }
        fdroidRepo.saveCachedApps(repoApps)

        val pkgManager = Shadows.shadowOf(app.packageManager)
        pkgManager.setCanRequestPackageInstalls(true)
        pkgs.forEachIndexed { idx, pkg ->
            val pkgInfo = android.content.pm.PackageInfo().apply {
                packageName = pkg
                versionName = "1.0"
                @Suppress("DEPRECATION")
                versionCode = 10
                longVersionCode = 10L
                applicationInfo = android.content.pm.ApplicationInfo().apply {
                    packageName = pkg
                    name = "Seq App ${idx + 1}"
                    sourceDir = "/data/app/$pkg.apk"
                    publicSourceDir = "/data/app/$pkg.apk"
                }
            }
            pkgManager.installPackage(pkgInfo)
        }

        val vm = com.example.ui.MainViewModel(app)
        val emittedInstallEvents = mutableListOf<com.example.ui.UiEvent.LaunchSequentialApkInstallerIntent>()
        val emittedMessages = mutableListOf<String>()
        val collectJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch {
            vm.events.collect { ev ->
                when (ev) {
                    is com.example.ui.UiEvent.LaunchSequentialApkInstallerIntent -> emittedInstallEvents.add(ev)
                    is com.example.ui.UiEvent.ShowMessage -> emittedMessages.add(ev.message)
                    else -> Unit
                }
            }
        }

        val readyDeadline = System.currentTimeMillis() + 4000L
        while (System.currentTimeMillis() < readyDeadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val allDownloaded = pkgs.all { pkg ->
                vm.uiState.value.repoUpdateItemStates[pkg]?.status == RepoUpdateDownloadStatus.DOWNLOADED
            }
            if (allDownloaded && vm.uiState.value.repoUpdates.size >= 3 && !vm.uiState.value.settings.unattendedInstallEnabled) break
            kotlinx.coroutines.delay(25L)
        }
        assertTrue(pkgs.all { vm.uiState.value.repoUpdateItemStates[it]?.status == RepoUpdateDownloadStatus.DOWNLOADED })
        assertFalse(vm.uiState.value.settings.unattendedInstallEnabled)

        vm.startSequentialInstallDownloaded()
        val firstDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < firstDeadline && emittedInstallEvents.size < 1) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(20L)
        }
        assertEquals(
            "msgs=$emittedMessages batch=${vm.uiState.value.repoBatchUpdateState} perm=${vm.uiState.value.pendingInstallNeedsPermission} canReq=${app.packageManager.canRequestPackageInstalls()} item=${vm.uiState.value.repoUpdateItemStates["org.seq.one"]}",
            1,
            emittedInstallEvents.size
        )
        val ev1 = emittedInstallEvents[0]
        assertEquals("org.seq.one", ev1.packageName)
        assertEquals(Intent.ACTION_VIEW, ev1.intent.action)

        // Simulate failure on app 1 -> must mark ERROR and immediately launch app 2
        vm.onSequentialViewInstallReturned(ev1.token, android.app.Activity.RESULT_FIRST_USER)
        val secondDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < secondDeadline && emittedInstallEvents.size < 2) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(20L)
        }
        assertEquals(2, emittedInstallEvents.size)
        assertEquals(RepoUpdateDownloadStatus.ERROR, vm.uiState.value.repoUpdateItemStates["org.seq.one"]?.status)
        val ev2 = emittedInstallEvents[1]
        assertEquals("org.seq.two", ev2.packageName)

        // Simulate successful install on app 2 -> advances to app 3
        vm.onSequentialViewInstallReturned(ev2.token, android.app.Activity.RESULT_OK)
        val thirdDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < thirdDeadline && emittedInstallEvents.size < 3) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(20L)
        }
        assertEquals(3, emittedInstallEvents.size)
        val ev3 = emittedInstallEvents[2]
        assertEquals("org.seq.three", ev3.packageName)

        // Simulate install failure on launch for app 3 -> finishes batch cleanly without hanging
        vm.onSequentialViewInstallLaunchFailed(ev3.token, ev3.packageName, "Sin instalador")
        val doneDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < doneDeadline && vm.uiState.value.repoBatchUpdateState.isRunning) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(20L)
        }
        collectJob.cancel()

        assertFalse("Batch must stop running after final item", vm.uiState.value.repoBatchUpdateState.isRunning)
        assertEquals(RepoUpdateDownloadStatus.ERROR, vm.uiState.value.repoUpdateItemStates["org.seq.three"]?.status)
        assertTrue(
            "Expected summary mentioning skipped errors, got $emittedMessages",
            emittedMessages.any { it.contains("error omitida", ignoreCase = true) }
        )
    }

    @Test
    fun `startUpdateAllRepos skips failed download and installs remaining downloaded APKs sequentially`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val settingsRepo = SettingsRepository(app)
        settingsRepo.setUnattendedInstallEnabled(false)
        val fdroidRepo = com.example.data.FdroidRepoRepository(app)
        val apkBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00)
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            while (!server.isClosed) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    runCatching {
                        sock.use { s ->
                            val input = BufferedInputStream(s.getInputStream())
                            val requestLine = readAsciiLine(input).orEmpty()
                            while (true) {
                                val line = readAsciiLine(input) ?: break
                                if (line.isEmpty()) break
                            }
                            if (requestLine.contains("bad.apk")) {
                                s.getOutputStream().write("HTTP/1.1 500 Internal Server Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                            } else {
                                val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/vnd.android.package-archive\r\nContent-Length: ${apkBytes.size}\r\nConnection: close\r\n\r\n"
                                s.getOutputStream().write(hdr.toByteArray())
                                s.getOutputStream().write(apkBytes)
                            }
                            s.getOutputStream().flush()
                        }
                    }
                }
            }
        }

        val repoCfg = RepoConfig(
            id = "fdroid",
            name = "F-Droid",
            url = "http://127.0.0.1:${server.localPort}/repo",
            enabled = true
        )
        settingsRepo.addPresetRepository(repoCfg)

        val entries = listOf(
            Triple("org.batch.ok1", "Batch OK 1", "ok1.apk"),
            Triple("org.batch.bad", "Batch Bad", "bad.apk"),
            Triple("org.batch.ok2", "Batch OK 2", "ok2.apk")
        )
        val repoApps = entries.mapIndexed { idx, (pkg, name, fileName) ->
            val v = RepoAppVersion(
                versionName = "2.0",
                versionCode = 20L,
                apkName = fileName,
                apkUrl = "http://127.0.0.1:${server.localPort}/repo/$fileName",
                sizeBytes = apkBytes.size.toLong(),
                addedMillis = 2000L + idx
            )
            RepoApp(
                key = "fdroid::$pkg",
                repoId = "fdroid",
                repoName = "F-Droid",
                repoBaseUrl = repoCfg.url,
                packageName = pkg,
                name = name,
                summary = "Summary $name",
                description = "",
                versions = listOf(v),
                latest = v
            )
        }
        fdroidRepo.saveCachedApps(repoApps)

        val pkgManager = Shadows.shadowOf(app.packageManager)
        pkgManager.setCanRequestPackageInstalls(true)
        entries.forEach { (pkg, name, _) ->
            val pkgInfo = android.content.pm.PackageInfo().apply {
                packageName = pkg
                versionName = "1.0"
                @Suppress("DEPRECATION")
                versionCode = 10
                longVersionCode = 10L
                applicationInfo = android.content.pm.ApplicationInfo().apply {
                    packageName = pkg
                    this.name = name
                    sourceDir = "/data/app/$pkg.apk"
                    publicSourceDir = "/data/app/$pkg.apk"
                }
            }
            pkgManager.installPackage(pkgInfo)
        }

        val vm = com.example.ui.MainViewModel(app)
        val emittedInstallEvents = mutableListOf<com.example.ui.UiEvent.LaunchSequentialApkInstallerIntent>()
        val collectJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch {
            vm.events.collect { ev ->
                if (ev is com.example.ui.UiEvent.LaunchSequentialApkInstallerIntent) {
                    emittedInstallEvents.add(ev)
                }
            }
        }

        val waitUpdatesDeadline = System.currentTimeMillis() + 4000L
        while (System.currentTimeMillis() < waitUpdatesDeadline &&
            (vm.uiState.value.repoUpdates.size < 3 || vm.uiState.value.settings.unattendedInstallEnabled)
        ) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(25L)
        }
        assertEquals(3, vm.uiState.value.repoUpdates.size)
        assertFalse(vm.uiState.value.settings.unattendedInstallEnabled)

        vm.startUpdateAllRepos()

        // Descargar todo only downloads (does NOT auto-install), omitting failing APK into ERROR
        val waitDownloadDone = System.currentTimeMillis() + 5000L
        while (System.currentTimeMillis() < waitDownloadDone) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val states = vm.uiState.value.repoUpdateItemStates
            val ok1Ready = states["org.batch.ok1"]?.status == RepoUpdateDownloadStatus.DOWNLOADED
            val ok2Ready = states["org.batch.ok2"]?.status == RepoUpdateDownloadStatus.DOWNLOADED
            val badFailed = states["org.batch.bad"]?.status == RepoUpdateDownloadStatus.ERROR
            if (ok1Ready && ok2Ready && badFailed && !vm.uiState.value.repoBatchUpdateState.isRunning) {
                break
            }
            kotlinx.coroutines.delay(25L)
        }
        assertFalse(vm.uiState.value.repoBatchUpdateState.isRunning)
        assertEquals(0, emittedInstallEvents.size)
        assertEquals(RepoUpdateDownloadStatus.ERROR, vm.uiState.value.repoUpdateItemStates["org.batch.bad"]?.status)
        assertEquals(RepoUpdateDownloadStatus.DOWNLOADED, vm.uiState.value.repoUpdateItemStates["org.batch.ok1"]?.status)
        assertEquals(RepoUpdateDownloadStatus.DOWNLOADED, vm.uiState.value.repoUpdateItemStates["org.batch.ok2"]?.status)

        // Now user taps "Instalar todo" -> installs downloaded APKs sequentially one after another
        vm.startSequentialInstallDownloaded()

        val waitFirstInstall = System.currentTimeMillis() + 5000L
        while (System.currentTimeMillis() < waitFirstInstall && emittedInstallEvents.isEmpty()) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(25L)
        }
        assertEquals(1, emittedInstallEvents.size)

        val firstEvent = emittedInstallEvents[0]
        assertTrue(firstEvent.packageName == "org.batch.ok1" || firstEvent.packageName == "org.batch.ok2")
        vm.onSequentialViewInstallReturned(firstEvent.token, android.app.Activity.RESULT_OK)

        val waitSecondInstall = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < waitSecondInstall && emittedInstallEvents.size < 2) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(25L)
        }
        assertEquals(2, emittedInstallEvents.size)
        val secondEvent = emittedInstallEvents[1]
        assertTrue(secondEvent.packageName != firstEvent.packageName)
        vm.onSequentialViewInstallReturned(secondEvent.token, android.app.Activity.RESULT_OK)

        val waitFinished = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < waitFinished && vm.uiState.value.repoBatchUpdateState.isRunning) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(25L)
        }

        collectJob.cancel()
        server.close()
        serverThread.join(1500)

        assertFalse(vm.uiState.value.repoBatchUpdateState.isRunning)
        assertEquals(listOf("org.batch.ok1", "org.batch.ok2").toSet(), emittedInstallEvents.map { it.packageName }.toSet())
        assertEquals(RepoUpdateDownloadStatus.ERROR, vm.uiState.value.repoUpdateItemStates["org.batch.bad"]?.status)
    }

    @Test
    fun `repositoriesScreen switches FAB from Descargar todo to Instalar todo even with omitted download error`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imageLoader = ImageLoader(context)

        fun makeCand(pkg: String, name: String): RepoUpdateCandidate {
            val installed = InstalledAppInfo(
                packageName = pkg,
                appName = name,
                versionName = "1.0",
                versionCode = 10L,
                apkPath = "/data/app/$pkg.apk",
                apkSizeBytes = 1024L,
                cacheSizeBytes = 0L,
                minSdk = 21,
                targetSdk = 34,
                isSystemApp = false,
                lastUpdateTime = 1_000L,
                storeStatus = InstalledStoreStatus.NOT_IN_STORE
            )
            val v = RepoAppVersion(
                versionName = "2.0",
                versionCode = 20L,
                apkName = "$pkg.apk",
                apkUrl = "https://example.org/$pkg.apk",
                sizeBytes = 1024L,
                addedMillis = 2_000L
            )
            val app = RepoApp(
                key = "fdroid::$pkg",
                repoId = "fdroid",
                repoName = "F-Droid",
                repoBaseUrl = "https://f-droid.org/repo",
                packageName = pkg,
                name = name,
                summary = "Resumen",
                description = "",
                versions = listOf(v),
                latest = v
            )
            return RepoUpdateCandidate(repoApp = app, installedApp = installed)
        }

        val candidates = listOf(
            makeCand("com.fab.ok1", "Fab Ok 1"),
            makeCand("com.fab.ok2", "Fab Ok 2"),
            makeCand("com.fab.bad", "Fab Bad")
        )
        val itemStates = mapOf(
            "com.fab.ok1" to RepoUpdateItemState("com.fab.ok1", "Fab Ok 1", "2.0", 20L, RepoUpdateDownloadStatus.DOWNLOADED),
            "com.fab.ok2" to RepoUpdateItemState("com.fab.ok2", "Fab Ok 2", "2.0", 20L, RepoUpdateDownloadStatus.DOWNLOADED),
            "com.fab.bad" to RepoUpdateItemState("com.fab.bad", "Fab Bad", "2.0", 20L, RepoUpdateDownloadStatus.ERROR, errorMessage = "HTTP 500")
        )
        var installAllClicked = false
        val uiState = MainUiState(
            settings = ServerSettings(
                repositories = listOf(
                    RepoConfig(id = "fdroid", name = "F-Droid", url = "https://f-droid.org/repo", enabled = true)
                )
            ),
            selectedRepoSubTab = RepoSubTab.UPDATES,
            repoApps = candidates.map { it.repoApp },
            installedApps = candidates.map { it.installedApp },
            repoUpdates = candidates,
            repoUpdateItemStates = itemStates
        )

        composeTestRule.setContent {
            RepositoriesScreen(
                uiState = uiState,
                isTvMode = false,
                imageLoader = imageLoader,
                onSelectSubTab = {},
                onSearchChange = {},
                onCloseSearch = {},
                onClearSourceFilter = {},
                onSyncRepositories = {},
                onCancelSyncRepositories = {},
                onOpenRepoSettings = {},
                onOpenAppDetail = {},
                onInstallApp = { _, _ -> },
                onUpdateAll = {},
                onInstallDownloadedSequential = { installAllClicked = true },
                onCancelUpdateAll = {}
            )
        }

        composeTestRule.onNodeWithText("Instalar todo (2)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repo_update_all_fab").performClick()
        assertTrue(installAllClicked)
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val bytes = java.io.ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (bytes.size() == 0) null else bytes.toString(Charsets.ISO_8859_1.name())
            }
            if (b == '\n'.code) break
            if (b != '\r'.code) bytes.write(b)
        }
        return bytes.toString(Charsets.ISO_8859_1.name())
    }
}
