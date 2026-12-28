package com.neki.android.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.entryProvider
import com.neki.android.app.main.MainRoute
import com.neki.android.app.main.MainIntent
import com.neki.android.app.main.MainViewModel
import com.neki.android.core.dataapi.auth.AuthEvent
import com.neki.android.core.dataapi.auth.AuthEventManager
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.model.AlbumPreview
import com.neki.android.core.navigation.auth.AuthNavigator
import com.neki.android.core.navigation.auth.toEntries
import com.neki.android.core.navigation.main.EntryProviderInstaller
import com.neki.android.core.navigation.main.MainNavigator
import com.neki.android.core.navigation.main.toEntries
import com.neki.android.core.navigation.result.LocalResultEventBus
import com.neki.android.core.navigation.result.ResultEffect
import com.neki.android.core.navigation.result.ResultEventBus
import com.neki.android.core.navigation.root.RootNavKey
import com.neki.android.core.navigation.root.RootNavigationState
import com.neki.android.core.navigation.root.RootNavigator
import com.neki.android.core.ui.compose.collectWithLifecycle
import com.neki.android.feature.archive.api.PhotoUploadedResult
import com.neki.android.feature.archive.api.navigateToAlbumDetail
import com.neki.android.feature.archive.impl.shared_photo.SharedPhotoRoute
import com.neki.android.feature.archive.impl.shared_photo.SharedPhotoViewModel
import com.neki.android.feature.auth.api.AuthNavKey
import com.neki.android.feature.auth.impl.navigation.authEntryProvider
import com.neki.android.feature.photo_upload.api.navigateToQRScan
import com.neki.android.feature.select_album.api.SelectAlbumAction
import com.neki.android.feature.select_album.api.SelectAlbumNavKey
import com.neki.android.feature.select_album.api.SharedPhotoAlbumSelectedResult
import com.neki.android.feature.select_album.api.navigateToSelectAlbum
import androidx.core.content.IntentCompat
import com.neki.android.core.analytics.event.GlobalAnalyticsEvent
import com.neki.android.core.analytics.logger.AnalyticsLogger
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

private fun Intent.extractShareUriStrings(): ImmutableList<String> {
    val uris: List<Uri> = when (action) {
        Intent.ACTION_SEND -> {
            IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
                ?.let { listOf(it) } ?: emptyList()
        }
        Intent.ACTION_SEND_MULTIPLE -> {
            IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
                ?: emptyList()
        }
        else -> emptyList()
    }
    return uris.map { it.toString() }.toImmutableList()
}

private const val SHARED_PHOTO_HOST = "neki.suitestudy.com"
private const val SHARED_PHOTO_STATE = "shared_photo"
private const val SHARED_PHOTO_REQUEST_ID = "shared_photo_request_id"
private const val SHARED_PHOTO_LOGIN_STATE = "shared_photo_login"
private val sharedPhotoToken = Regex("[A-Za-z0-9_-]{43}")
private class SharedPhotoRequest(val token: String?, val id: String = UUID.randomUUID().toString())

internal class MainResultViewModel : ViewModel() {
    val resultBus = ResultEventBus()
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var rootNavigationState: RootNavigationState

    @Inject
    lateinit var rootNavigator: RootNavigator

    @Inject
    lateinit var authNavigator: AuthNavigator

    @Inject
    lateinit var mainNavigator: MainNavigator

    @Inject
    lateinit var entryProviderScopes: Set<@JvmSuppressWildcards EntryProviderInstaller>

    @Inject
    lateinit var authEventManager: AuthEventManager

    @Inject
    lateinit var analyticsLogger: AnalyticsLogger

    private var pendingShareUriStrings by mutableStateOf<ImmutableList<String>>(persistentListOf())
    private var sharedPhotoRequest by mutableStateOf<SharedPhotoRequest?>(null)
    private var isSigningInForSharedPhoto by mutableStateOf(false)
    private val mainViewModel: MainViewModel by viewModels()
    private val mainResultViewModel: MainResultViewModel by viewModels()
    private val sharedPhotoViewModel: SharedPhotoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            openSharedPhotoLink(intent)
            pendingShareUriStrings = intent.extractShareUriStrings()
            if (intent.getBooleanExtra(NekiFirebaseMessagingService.EXTRA_FROM_NOTIFICATION, false)) {
                analyticsLogger.log(GlobalAnalyticsEvent.NotificationClick)
            }
        } else if (savedInstanceState.containsKey(SHARED_PHOTO_STATE)) {
            val token = savedInstanceState.getString(SHARED_PHOTO_STATE)
            val requestId = savedInstanceState.getString(SHARED_PHOTO_REQUEST_ID)
            showSharedPhoto(if (requestId == null) SharedPhotoRequest(token) else SharedPhotoRequest(token, requestId))
            isSigningInForSharedPhoto = savedInstanceState.getBoolean(SHARED_PHOTO_LOGIN_STATE)
        }

        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
            ),
        )

        setContent {
            NekiTheme {
                val resultBus = mainResultViewModel.resultBus
                CompositionLocalProvider(LocalResultEventBus provides resultBus) {
                    val isLoggedIn = rootNavigationState.currentRootKey == RootNavKey.Main
                    val isCheckingAuth = !isLoggedIn && authNavigator.state.currentKey == AuthNavKey.Splash
                    val sharedPhoto = sharedPhotoRequest
                    val isSelectingSharedPhotoAlbum = isLoggedIn && sharedPhotoAlbumPicker() != null

                    LaunchedEffect(isLoggedIn, isSigningInForSharedPhoto) {
                        if (isLoggedIn) isSigningInForSharedPhoto = false
                    }
                    sharedPhotoViewModel.archiveUpdates.collectWithLifecycle {
                        resultBus.sendResult(result = PhotoUploadedResult, allowDuplicate = false)
                    }

                    ResultEffect<SharedPhotoAlbumSelectedResult>(resultBus) { result ->
                        if (rootNavigationState.currentRootKey == RootNavKey.Main) {
                            sharedPhotoViewModel.saveInAlbum(result.requestId, result.album)
                        }
                    }

                    if (sharedPhoto != null && !isCheckingAuth && !isSelectingSharedPhotoAlbum &&
                        (isLoggedIn || !isSigningInForSharedPhoto)
                    ) {
                        SharedPhotoRoute(
                            viewModel = sharedPhotoViewModel,
                            isLoggedIn = isLoggedIn,
                            navigateBack = ::closeSharedPhoto,
                            navigateToSavedAlbum = ::openSavedAlbum,
                            navigateToLogin = { isSigningInForSharedPhoto = true },
                            navigateToSelectAlbum = { requestId ->
                                prepareHome()
                                mainNavigator.navigateToSelectAlbum(SelectAlbumAction.PickForSharedPhoto(requestId))
                            },
                            prepareHome = ::prepareHome,
                            background = { DefaultContent() },
                        )
                    } else {
                        DefaultContent()
                    }
                }
            }
        }
        observeAuthEvents()
    }

    @Composable
    private fun DefaultContent() {
        if (rootNavigationState.currentRootKey is RootNavKey.Auth) {
            val currentKey = authNavigator.state.currentKey
            AuthScreen(
                currentKey = currentKey,
                entries = authNavigator.state.toEntries(
                    entryProvider = entryProvider {
                        authEntryProvider(rootNavigator, authNavigator).invoke(this)
                    },
                ),
                onBack = { authNavigator.goBack() },
            )
            BackHandler(
                enabled = isSigningInForSharedPhoto &&
                    (currentKey == AuthNavKey.Login || currentKey == AuthNavKey.Onboarding),
            ) {
                isSigningInForSharedPhoto = false
            }
        } else {
            MainRoute(
                currentKey = mainNavigator.state.currentKey,
                currentTopLevelKey = mainNavigator.state.currentTopLevelKey,
                topLevelKeys = mainNavigator.state.topLevelKeys,
                entries = mainNavigator.state.toEntries(
                    entryProvider = entryProvider {
                        entryProviderScopes.forEach { builder -> this.builder() }
                    },
                ),
                onTabSelected = { mainNavigator.navigate(it) },
                onBack = { mainNavigator.goBack() },
                navigateToQRScan = mainNavigator::navigateToQRScan,
                navigateToSelectAlbum = { action -> mainNavigator.navigateToSelectAlbum(action) },
                pendingShareUriStrings = pendingShareUriStrings,
                onShareUrisConsumed = { pendingShareUriStrings = persistentListOf() },
                viewModel = mainViewModel,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (openSharedPhotoLink(intent)) return
        if (intent.getBooleanExtra(NekiFirebaseMessagingService.EXTRA_FROM_NOTIFICATION, false)) {
            analyticsLogger.log(GlobalAnalyticsEvent.NotificationClick)
        }
        val uriStrings = intent.extractShareUriStrings()
        if (uriStrings.isNotEmpty()) {
            if (sharedPhotoRequest != null) closeSharedPhoto()
            pendingShareUriStrings = uriStrings
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        sharedPhotoRequest?.let {
            outState.putString(SHARED_PHOTO_STATE, it.token)
            outState.putString(SHARED_PHOTO_REQUEST_ID, it.id)
            outState.putBoolean(SHARED_PHOTO_LOGIN_STATE, isSigningInForSharedPhoto)
        }
    }

    private fun openSharedPhotoLink(intent: Intent): Boolean {
        val link = intent.data ?: return false
        if (intent.action != Intent.ACTION_VIEW || link.scheme != "https" || link.encodedAuthority != SHARED_PHOTO_HOST) {
            return false
        }
        val prefix = if (BuildConfig.DEBUG) "/app/dev/share/photo/" else "/app/share/photo/"
        val path = link.encodedPath?.takeIf { it.startsWith(prefix) } ?: return false
        val token = path.removePrefix(prefix).takeIf(sharedPhotoToken::matches)
        sharedPhotoAlbumPicker()?.let(mainNavigator::remove)
        showSharedPhoto(SharedPhotoRequest(token))
        return true
    }

    private fun sharedPhotoAlbumPicker(): SelectAlbumNavKey.SelectAlbum? {
        val current = mainNavigator.state.currentKey as? SelectAlbumNavKey.SelectAlbum
        return current?.takeIf { it.action is SelectAlbumAction.PickForSharedPhoto }
    }

    private fun showSharedPhoto(request: SharedPhotoRequest) {
        sharedPhotoViewModel.openLink(request.token, request.id)
        isSigningInForSharedPhoto = false
        sharedPhotoRequest = request
    }

    private fun closeSharedPhoto() {
        sharedPhotoViewModel.closeLink()
        isSigningInForSharedPhoto = false
        sharedPhotoRequest = null
        prepareHome()
    }

    private fun openSavedAlbum(requestId: String, album: AlbumPreview): Boolean {
        if (sharedPhotoRequest?.id != requestId || rootNavigationState.currentRootKey != RootNavKey.Main) return false

        closeSharedPhoto()
        mainNavigator.navigateToAlbumDetail(id = album.id, title = album.title)
        return true
    }

    private fun prepareHome() {
        pendingShareUriStrings = persistentListOf()
        mainNavigator.clear()
        if (rootNavigationState.currentRootKey != RootNavKey.Main) return

        val store = mainViewModel.store
        val state = store.uiState.value
        if (state.isShowAddPhotoBottomSheet) {
            store.onIntent(MainIntent.DismissAddPhotoBottomSheet)
        }
        if (state.isShowSelectWithAlbumDialog) {
            store.onIntent(MainIntent.DismissSelectWithAlbumDialog)
        }
    }

    private fun observeAuthEvents() {
        lifecycleScope.launch {
            authEventManager.authEvent.collect { event ->
                when (event) {
                    AuthEvent.RefreshTokenExpired -> {
                        analyticsLogger.clearUserId()
                        Toast.makeText(
                            this@MainActivity,
                            "RefreshToken이 만료되었습니다.",
                            Toast.LENGTH_SHORT,
                        ).show()

                        rootNavigator.navigateToAuth(AuthNavKey.Login)
                    }
                }
            }
        }
    }
}
