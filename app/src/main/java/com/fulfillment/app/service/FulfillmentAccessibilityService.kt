package com.fulfillment.app.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.fulfillment.app.FulfillmentApp
import com.fulfillment.app.data.local.AppRuleEntity
import com.fulfillment.app.data.preferences.FocusSettings
import com.fulfillment.app.domain.ActiveFocusState
import com.fulfillment.app.domain.FocusPolicyEngine
import com.fulfillment.app.domain.ShortFormContentDetector
import com.fulfillment.app.domain.SwipeCounterTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@SuppressLint("AccessibilityPolicy")
class FulfillmentAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val swipeTracker = SwipeCounterTracker(debounceWindowMs = 650L)

    @Volatile
    private var cachedFocusState: ActiveFocusState = ActiveFocusState(
        isFocusActive = false,
        source = com.fulfillment.app.data.preferences.FocusSource.NONE,
        label = "",
        endsAtMs = 0L
    )

    @Volatile
    private var cachedSettings: FocusSettings = FocusSettings()

    @Volatile
    private var cachedRules: Map<String, AppRuleEntity> = emptyMap()

    private var stateObserverJob: Job? = null
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var breathTimer: CountDownTimer? = null

    private var lastBlockedAtMs: Long = 0L
    private var lastDetectedPackage: String = ""
    private var lastContentType: ShortFormContentDetector.ContentType = ShortFormContentDetector.ContentType.NONE

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val repo = (application as FulfillmentApp).repository

        stateObserverJob?.cancel()
        stateObserverJob = serviceScope.launch {
            combine(
                repo.activeFocusStateFlow,
                repo.settingsFlow,
                repo.appRulesFlow
            ) { focusState, settings, rules ->
                Triple(focusState, settings, rules.associateBy { it.packageName })
            }.collect { (focusState, settings, ruleMap) ->
                cachedFocusState = focusState
                cachedSettings = settings
                cachedRules = ruleMap
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val focusState = cachedFocusState
        val settings = cachedSettings
        val rule = cachedRules[pkg]

        // 1. Check entire-app block first
        if (FocusPolicyEngine.shouldBlockEntireApp(pkg, focusState, settings, rule)) {
            val now = System.currentTimeMillis()
            if (now - lastBlockedAtMs > 1200L) {
                lastBlockedAtMs = now
                serviceScope.launch {
                    (application as FulfillmentApp).repository.recordBlockedAttempt()
                }
                showBlockerOverlay(
                    title = "${rule?.appName ?: "App"} Paused",
                    subtitle = "Focus Mode (${focusState.label}) is active.",
                    allowHint = "Stay present and return to what matters.",
                    exitToHome = true,
                    breathingSeconds = settings.breathingDelaySeconds,
                    allowBypass = FocusPolicyEngine.canBypassOrStopFocus(focusState, settings)
                )
            }
            return
        }

        // 2. Inspect active window for Reels / Shorts / Spotlight / Watch
        val root = rootInActiveWindow ?: return
        val snapshot = captureNodeSnapshot(pkg, root)
        val contentType = ShortFormContentDetector.detect(snapshot)

        if (pkg != lastDetectedPackage) {
            lastDetectedPackage = pkg
            lastContentType = contentType
        } else {
            lastContentType = contentType
        }

        // 3. Count short-form swipe-ups on scroll events
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            contentType != ShortFormContentDetector.ContentType.NONE
        ) {
            val swiped = swipeTracker.onScrollEvent(
                packageName = pkg,
                contentType = contentType,
                scrollY = event.scrollY,
                fromIndex = event.fromIndex,
                toIndex = event.toIndex
            )
            if (swiped) {
                val blocked = FocusPolicyEngine.shouldBlockShortForm(contentType, focusState, settings, rule)
                serviceScope.launch {
                    (application as FulfillmentApp).repository.recordShortFormSwipe(
                        packageName = pkg,
                        contentType = contentType,
                        wasBlocked = blocked
                    )
                }
            }
        }

        // 4. Block short-form brainrot if Focus Mode (or Always-Restrict) is active
        if (FocusPolicyEngine.shouldBlockShortForm(contentType, focusState, settings, rule)) {
            val now = System.currentTimeMillis()
            if (now - lastBlockedAtMs > 1200L) {
                lastBlockedAtMs = now
                serviceScope.launch {
                    (application as FulfillmentApp).repository.recordBlockedAttempt()
                }
                val label = ShortFormContentDetector.labelFor(contentType)
                val allowedHint = when (contentType) {
                    ShortFormContentDetector.ContentType.IG_REELS ->
                        if (settings.allowIgPostsInFocus) "Instagram Posts & DMs remain allowed." else "Instagram is restricted during Focus Mode."
                    ShortFormContentDetector.ContentType.YT_SHORTS ->
                        if (settings.allowLongYtInFocus) "Long-form YouTube videos remain allowed." else "YouTube is restricted during Focus Mode."
                    else -> "Short-form feeds are paused during Focus Mode."
                }
                showBlockerOverlay(
                    title = "$label Blocked",
                    subtitle = if (focusState.isFocusActive) "Focus Active: ${focusState.label}" else "Short-Form Restriction Active",
                    allowHint = allowedHint,
                    exitToHome = contentType == ShortFormContentDetector.ContentType.TIKTOK ||
                        pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("firefox"),
                    breathingSeconds = settings.breathingDelaySeconds,
                    allowBypass = FocusPolicyEngine.canBypassOrStopFocus(focusState, settings)
                )
            }
        }
    }

    override fun onInterrupt() {
        removeOverlay()
    }

    override fun onDestroy() {
        removeOverlay()
        stateObserverJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun captureNodeSnapshot(
        packageName: String,
        root: AccessibilityNodeInfo
    ): ShortFormContentDetector.NodeSnapshot {
        val viewIds = HashSet<String>(32)
        val descs = HashSet<String>(24)
        val texts = HashSet<String>(24)
        val selected = HashSet<String>(8)
        val urlTexts = HashSet<String>(4)

        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var visited = 0

        while (queue.isNotEmpty() && visited < 260) {
            val (node, depth) = queue.removeFirst()
            visited++

            val resId = node.viewIdResourceName
            resId?.let { viewIds.add(it) }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let {
                descs.add(it)
                if (node.isSelected) selected.add(it)
            }
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { textVal ->
                texts.add(textVal)
                if (node.isSelected) selected.add(textVal)
                if (resId != null && isUrlBarId(resId)) {
                    urlTexts.add(textVal)
                }
            }

            if (depth < 16) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { child ->
                        queue.add(child to (depth + 1))
                    }
                }
            }
        }

        return ShortFormContentDetector.NodeSnapshot(
            packageName = packageName,
            viewIds = viewIds,
            contentDescriptions = descs,
            texts = texts,
            selectedLabels = selected,
            urlTexts = urlTexts
        )
    }

    private fun isUrlBarId(viewId: String): Boolean {
        val lower = viewId.lowercase()
        return lower.contains("url_bar") ||
            lower.contains("location_bar") ||
            lower.contains("toolbar_url") ||
            lower.contains("url_field") ||
            lower.contains("address_bar") ||
            lower.contains("omnibox")
    }

    private fun showBlockerOverlay(
        title: String,
        subtitle: String,
        allowHint: String,
        exitToHome: Boolean,
        breathingSeconds: Int,
        allowBypass: Boolean
    ) {
        mainHandler.post {
            if (overlayView != null) return@post

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#F00B1210"))
                setPadding(64, 64, 64, 64)
            }

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(56, 64, 56, 56)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#16221E"))
                    cornerRadius = 48f
                    setStroke(2, Color.parseColor("#2EE59D"))
                }
            }

            val badgeView = TextView(this).apply {
                text = "FULFILLMENT FOCUS"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#2EE59D"))
                letterSpacing = 0.12f
                gravity = Gravity.CENTER
            }

            val titleView = TextView(this).apply {
                text = title
                textSize = 24f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 24, 0, 12)
            }

            val subtitleView = TextView(this).apply {
                text = subtitle
                textSize = 15f
                setTextColor(Color.parseColor("#B5C9C1"))
                gravity = Gravity.CENTER
            }

            val allowHintView = TextView(this).apply {
                text = allowHint
                textSize = 14f
                setTextColor(Color.parseColor("#7FE5B8"))
                gravity = Gravity.CENTER
                setPadding(0, 20, 0, 40)
            }

            val primaryBtn = Button(this).apply {
                text = if (exitToHome) "Exit App" else "Back to Productive Content"
                isAllCaps = false
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0B1210"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#2EE59D"))
                    cornerRadius = 32f
                }
                setPadding(40, 24, 40, 24)
                setOnClickListener {
                    removeOverlay()
                    performGlobalAction(if (exitToHome) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK)
                }
            }

            val bypassBtn = Button(this).apply {
                isAllCaps = false
                textSize = 13f
                setTextColor(Color.parseColor("#9FB0AA"))
                setBackgroundColor(Color.TRANSPARENT)
                setPadding(24, 28, 24, 12)
                if (!allowBypass) {
                    isEnabled = false
                    text = "Strict Mode enabled — bypass locked"
                    setTextColor(Color.parseColor("#FF6B6B"))
                } else if (breathingSeconds > 0) {
                    isEnabled = false
                    text = "Need 5m break? Breathe (${breathingSeconds}s)..."
                    breathTimer?.cancel()
                    breathTimer = object : CountDownTimer(breathingSeconds * 1000L, 1000L) {
                        override fun onTick(millisUntilFinished: Long) {
                            val sec = (millisUntilFinished / 1000L) + 1
                            text = "Need 5m break? Breathe (${sec}s)..."
                        }

                        override fun onFinish() {
                            isEnabled = true
                            text = "Take a 5-minute mindful pass"
                            setTextColor(Color.parseColor("#F5B841"))
                        }
                    }.start()
                } else {
                    text = "Take a 5-minute mindful pass"
                }

                setOnClickListener {
                    if (cachedSettings.requireJournalOnBreak) {
                        removeOverlay()
                        val journalIntent = Intent(
                            this@FulfillmentAccessibilityService,
                            com.fulfillment.app.ui.prompt.BreakJournalPromptActivity::class.java
                        ).apply {
                            putExtra(
                                com.fulfillment.app.ui.prompt.BreakJournalPromptActivity.EXTRA_FOCUS_LABEL,
                                cachedFocusState.label
                            )
                            putExtra(
                                com.fulfillment.app.ui.prompt.BreakJournalPromptActivity.EXTRA_END_SESSION,
                                false
                            )
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        startActivity(journalIntent)
                    } else {
                        serviceScope.launch {
                            (application as FulfillmentApp).repository.preferences.grantTempBypass(5 * 60_000L)
                        }
                        removeOverlay()
                    }
                }
            }

            card.addView(badgeView)
            card.addView(titleView)
            card.addView(subtitleView)
            card.addView(allowHintView)
            card.addView(
                primaryBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            card.addView(bypassBtn)

            container.addView(
                card,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                PixelFormat.TRANSLUCENT
            )

            runCatching {
                windowManager?.addView(container, params)
                overlayView = container
            }
        }
    }

    private fun removeOverlay() {
        mainHandler.post {
            breathTimer?.cancel()
            breathTimer = null
            overlayView?.let { view ->
                runCatching { windowManager?.removeViewImmediate(view) }
            }
            overlayView = null
        }
    }
}
