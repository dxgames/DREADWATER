package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.browser.GameUrlPolicy
import com.example.haptics.DreadwaterHapticsBridge
import com.example.haptics.HapticController
import com.example.notifications.NotificationHelper
import com.example.notifications.UpdateCheckScheduler
import com.example.ui.theme.AbyssBlack
import java.util.concurrent.atomic.AtomicBoolean

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DreadwaterScreen(
    notificationUpdateTrigger: Int = 0,
    onReapplyFullscreen: () -> Unit,
    onExitApp: () -> Unit,
    viewModel: DreadwaterViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val hapticController = remember(context) { HapticController(context) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            UpdateCheckScheduler.subscribeToFcmUpdatesIfConfigured(context)
        }
        onReapplyFullscreen()
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(notificationUpdateTrigger) {
        if (notificationUpdateTrigger > 0) {
            viewModel.forceUpdateCheckFromNotification()
        }
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customViewContainer by remember { mutableStateOf<FrameLayout?>(null) }
    var activeCustomView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var lastHandledReloadSignal by remember { mutableIntStateOf(0) }

    val exitHtmlFullscreen: () -> Unit = {
        val viewToRemove = activeCustomView
        if (viewToRemove != null) {
            customViewContainer?.removeView(viewToRemove)
            customViewContainer?.visibility = View.GONE
            customViewCallback?.onCustomViewHidden()
            activeCustomView = null
            customViewCallback = null
            viewModel.setHtmlFullscreen(false)
            onReapplyFullscreen()
        }
    }

    LaunchedEffect(uiState.reloadSignal) {
        if (uiState.reloadSignal != lastHandledReloadSignal) {
            lastHandledReloadSignal = uiState.reloadSignal
            val webView = webViewRef
            if (webView != null) {
                webView.clearCache(true)
                webView.loadUrl(GameUrlPolicy.TARGET_URL, GameUrlPolicy.NO_CACHE_HEADERS)
            }
        }
    }

    val pauseGame: () -> Unit = {
        hapticController.cancel()
        webViewRef?.apply {
            onPause()
            pauseTimers()
        }
        viewModel.setMenuOpen(true)
    }

    val resumeGame: () -> Unit = {
        webViewRef?.apply {
            resumeTimers()
            onResume()
        }
        viewModel.setMenuOpen(false)
        onReapplyFullscreen()
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.onAppStarted()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!viewModel.uiState.value.isMenuOpen) {
                        webViewRef?.resumeTimers()
                        webViewRef?.onResume()
                    }
                    onReapplyFullscreen()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    webViewRef?.onPause()
                    webViewRef?.pauseTimers()
                    CookieManager.getInstance().flush()
                    hapticController.cancel()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppStopped()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(uiState.webViewGeneration) {
        onDispose {
            hapticController.cancel()
            webViewRef?.apply {
                resumeTimers()
                stopLoading()
                removeJavascriptInterface("DreadwaterHaptics")
                (parent as? ViewGroup)?.removeView(this)
                destroy()
            }
            webViewRef = null
        }
    }

    BackHandler {
        if (uiState.isMenuOpen) {
            resumeGame()
        } else {
            pauseGame()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack)
    ) {
        key(uiState.webViewGeneration) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("dreadwater_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(AndroidColor.parseColor("#050B10"))
                        keepScreenOn = true
                        isFocusable = true
                        isFocusableInTouchMode = true

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                        }

                        CookieManager.getInstance().setAcceptCookie(true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = false
                            displayZoomControls = false
                            setSupportZoom(false)
                            allowFileAccess = false
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            cacheMode = WebSettings.LOAD_NO_CACHE
                        }

                        val isCurrentPageAllowed = AtomicBoolean(false)

                        val bridge = DreadwaterHapticsBridge(
                            hapticController = hapticController,
                            isAllowedOrigin = { isCurrentPageAllowed.get() },
                        )
                        addJavascriptInterface(bridge, "DreadwaterHaptics")

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                if (request?.isForMainFrame != true) return false
                                val allowed = GameUrlPolicy.isAllowedNavigation(request.url)
                                if (!allowed) {
                                    viewModel.onNavigationBlocked()
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (url != null && !GameUrlPolicy.isAllowedUrlString(url)) {
                                    isCurrentPageAllowed.set(false)
                                    view?.stopLoading()
                                    view?.loadUrl(GameUrlPolicy.TARGET_URL, GameUrlPolicy.NO_CACHE_HEADERS)
                                    viewModel.onNavigationBlocked()
                                    return
                                }
                                isCurrentPageAllowed.set(true)
                                viewModel.onPageStarted()
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                val allowed = GameUrlPolicy.isAllowedUrlString(url)
                                isCurrentPageAllowed.set(allowed)
                                if (allowed) {
                                    view?.evaluateJavascript(GameUrlPolicy.VIBRATION_POLYFILL_JS, null)
                                }
                                viewModel.onPageFinished(canGoBack = view?.canGoBack() == true)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    viewModel.onMainFrameError(error?.description?.toString())
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    detail?.didCrash() == true
                                } else {
                                    true
                                }
                                exitHtmlFullscreen()
                                view?.let { deadView ->
                                    if (webViewRef === deadView) {
                                        webViewRef = null
                                    }
                                    deadView.stopLoading()
                                    deadView.removeJavascriptInterface("DreadwaterHaptics")
                                    (deadView.parent as? ViewGroup)?.removeView(deadView)
                                    deadView.destroy()
                                }
                                viewModel.onRendererProcessGone(didCrash = didCrash)
                                return true
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                super.onProgressChanged(view, newProgress)
                                viewModel.onProgressChanged(
                                    progress = newProgress,
                                    canGoBack = view?.canGoBack() == true,
                                )
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view == null) return
                                if (activeCustomView != null) {
                                    callback?.onCustomViewHidden()
                                    return
                                }
                                activeCustomView = view
                                customViewCallback = callback
                                customViewContainer?.apply {
                                    removeAllViews()
                                    addView(
                                        view,
                                        FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                        ),
                                    )
                                    visibility = View.VISIBLE
                                    bringToFront()
                                }
                                viewModel.setHtmlFullscreen(true)
                                onReapplyFullscreen()
                            }

                            override fun onHideCustomView() {
                                exitHtmlFullscreen()
                            }

                            override fun onPermissionRequest(request: PermissionRequest?) {
                                request ?: return
                                val safeResources = request.resources.filter {
                                    it == PermissionRequest.RESOURCE_AUDIO_CAPTURE ||
                                        it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                                }.toTypedArray()
                                if (safeResources.isNotEmpty() && GameUrlPolicy.isAllowedNavigation(request.origin)) {
                                    request.grant(safeResources)
                                } else {
                                    request.deny()
                                }
                            }
                        }

                        loadUrl(GameUrlPolicy.TARGET_URL, GameUrlPolicy.NO_CACHE_HEADERS)
                        webViewRef = this
                    }
                },
            )
        }

        // Single Persistent Native HTML5 Fullscreen Container
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(AndroidColor.parseColor("#050B10"))
                    visibility = View.GONE
                }.also { customViewContainer = it }
            },
            update = { container ->
                container.visibility = if (uiState.isHtmlFullscreen) View.VISIBLE else View.GONE
            },
        )

        // Loading Splash Overlay
        AnimatedVisibility(
            visible = uiState.isLoading && !uiState.hasError,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            LoadingOverlay(progress = uiState.progress)
        }

        // Network Error Overlay
        AnimatedVisibility(
            visible = uiState.hasError,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ErrorOverlay(
                onRetry = { viewModel.retryLoad() },
            )
        }

        // Quick Pause Menu Overlay (Resume & Exit only)
        AnimatedVisibility(
            visible = uiState.isMenuOpen,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            QuickMenuOverlay(
                onResume = resumeGame,
                onExit = {
                    webViewRef?.resumeTimers()
                    onExitApp()
                },
            )
        }

        // Update Check / Applying Update Top Pill
        AnimatedVisibility(
            visible = uiState.isCheckingUpdates || uiState.updateNoticeVisible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 14.dp, start = 24.dp, end = 24.dp),
        ) {
            UpdateStatusPill(isChecking = uiState.isCheckingUpdates)
        }

        // Blocked External Navigation Toast Pill
        AnimatedVisibility(
            visible = uiState.blockedNoticeVisible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp, start = 24.dp, end = 24.dp),
        ) {
            BlockedNavigationPill()
        }
    }
}
