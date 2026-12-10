package ai.openclaw.app

import ai.openclaw.app.ui.AssistantOverlay
import ai.openclaw.app.ui.OpenClawTheme
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat

/**
 * Gemini-style hold-to-ask surface: a translucent sheet over whatever is on screen with a text
 * box, a mic, and the agent's spoken/shown answer. Shares the process-wide [MainViewModel] so it
 * reuses the existing gateway connection and chat session instead of opening a second runtime.
 */
class AssistantActivity : AppCompatActivity() {
  private val app: NodeApp get() = application as NodeApp
  private val viewModel: MainViewModel by lazy { app.sharedMainViewModel(this) }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Compose owns the entry motion; suppress the default window transition.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
    } else {
      @Suppress("DEPRECATION")
      overridePendingTransition(0, 0)
    }
    app.permissionRequester.attach(this)
    WindowCompat.setDecorFitsSystemWindows(window, false)
    // The assistant needs the accessibility component published so the system can bind it;
    // the app is allowed to enable its own components (same as the in-app settings toggle).
    runCatching {
      ai.openclaw.app.accessibility.AccessibilityComponentController(this).setEnabled(true)
    }
    // Capture pixels and text BEFORE this window becomes the active one, so the context is the
    // app the user was looking at, not our own sheet.
    val screenshotRef = java.util.concurrent.atomic.AtomicReference<String?>(null)
    android.os.HandlerThread("assistant-screenshot").let { thread ->
      thread.start()
      android.os.Handler(thread.looper).post {
        screenshotRef.set(runCatching { ai.openclaw.app.accessibility.AssistantScreenContext.captureScreenshotBase64() }.getOrNull())
      }
    }
    fun takeScreenshotIfAny(): String? = screenshotRef.get()


    // Captured before this window becomes active; used as a fallback when a fresh capture fails.
    val screenContext = runCatching { ai.openclaw.app.accessibility.AssistantScreenContext.captureNow() }.getOrNull()
    android.util.Log.d("AssistantScreen", "onCreate capture: ${screenContext?.take(60) ?: "null"}")

    /** Screen text the user was last looking at (falls back to the open-time capture). */
    suspend fun freshScreenContext(): String? =
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val value =
          screenContext
            ?: ai.openclaw.app.accessibility.LastScreenCapture.text
            ?: runCatching { ai.openclaw.app.accessibility.AssistantScreenContext.captureNow() }.getOrNull()
        android.util.Log.d("AssistantScreen", "fresh text: ${value?.take(60) ?: "null"}")
        value
      }

    /**
     * Pixels the user was looking at when the sheet opened. The close-time stash is only a
     * fallback: it goes stale whenever the user has changed apps since the last sheet close.
     */
    suspend fun freshScreenshot(): String? =
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        screenshotRef.get() ?: ai.openclaw.app.accessibility.LastScreenCapture.screenshotBase64
      }
    // Test/automation hook: the E2E path cannot toggle the Screen chip, so an extra can preset it.
    val includeScreenContext = intent?.getBooleanExtra("includeScreen", false) == true
    val request = parseAssistantLaunchIntent(intent)
    setContent {
      val themeMode by viewModel.appearanceThemeMode.collectAsState()
      val textScale by viewModel.appearanceTextScale.collectAsState()
      OpenClawTheme(themeMode = themeMode, textScale = textScale) {
        AssistantOverlay(
          viewModel = viewModel,
          screenContext = screenContext,
          screenshotProvider = ::freshScreenshot,
          screenContextProvider = ::freshScreenContext,
          initialIncludeScreenContext = includeScreenContext,
          initialPrompt = request?.prompt,
          onDismiss = ::finish,
          onExpand = ::openFullApp,
        )
      }
    }
  }

  private var previousSessionKey: Pair<String, String?>? = null

  override fun onStart() {
    super.onStart()
    app.assistantInForeground = true
    viewModel.setForeground(true)
    if (previousSessionKey == null && !restorePreviousSession) {
      // Remember where the app was so closing the sheet puts it back.
      previousSessionKey = viewModel.chatSessionKey.value to viewModel.chatSessionOwnerAgentId.value
    }
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    android.util.Log.d("AssistantScreen", "onNewIntent: ${intent.action}")
    // A second ask while the sheet is open restarts it with the new prompt and a fresh capture;
    // recreate() tears the window down first so capture timing matches the first open.
    setIntent(intent)
    recreate()
  }

  override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
    super.onTopResumedActivityChanged(isTopResumedActivity)
    updateTopResumedPermissionHost(
      isTopResumedActivity = isTopResumedActivity,
      activate = { app.permissionRequester.activate(this) },
      deactivate = { app.permissionRequester.deactivate(this) },
      refreshPermissionSurface = { },
    )
  }

  override fun onStop() {
    // The user just left the sheet: capture what they switched to (shortly, once our window is
    // fully gone) so the next ask carries the CURRENT screen, never a stale one.
    android.util.Log.d("AssistantScreen", "onStop: posting stash capture")
    stashHandler.removeCallbacksAndMessages(null)
    stashHandler.postDelayed(
      {
        runCatching { ai.openclaw.app.accessibility.LastScreenCapture.captureNow() }
      },
      400,
    )
    app.permissionRequester.deactivate(this)
    viewModel.stopChatMessageSpeech()
    app.assistantInForeground = false
    previousSessionKey?.let { (key, agent) ->
      restorePreviousSession = true
      viewModel.switchChatSession(key, agent)
      previousSessionKey = null
      restorePreviousSession = false
    }
    // MainActivity resumes before this onStop when returning to it, so only release foreground
    // when nothing else in the app is showing.
    if (!app.mainActivityInForeground) viewModel.setForeground(false)
    super.onStop()
  }

  override fun onDestroy() {
    app.permissionRequester.detach(this)
    super.onDestroy()
  }

  /** Drag-up handoff: opens the full app directly on the assistant's own conversation. */
  private fun openFullApp() {
    // Keep the assistant session in front; closing the sheet must not restore the old selection.
    previousSessionKey = null
    viewModel.activeGatewayStableId.value?.let { gatewayId ->
      val agentId = viewModel.assistantAgentId.value.ifBlank { ASSISTANT_AGENT_ID }
      viewModel.openConversationNotification(
        ConversationNotificationTarget(
          gatewayStableId = gatewayId,
          agentId = agentId,
          sessionKey = viewModel.lastAssistantSessionKey ?: "agent:$agentId:main",
          runId = "",
        ),
      )
    }
    startActivity(
      Intent(this, MainActivity::class.java).addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
      ),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in, android.R.anim.fade_out)
    } else {
      @Suppress("DEPRECATION")
      overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }
    finish()
  }

  private var restorePreviousSession = false
  private val stashHandler =
    android.os.Handler(android.os.HandlerThread("assistant-stash").apply { start() }.looper)

  private companion object {
    const val ASSISTANT_AGENT_ID = "assistant"
    const val ASSISTANT_SESSION_KEY = "agent:assistant:main"
  }
}
