package ai.openclaw.app.ui

import ai.openclaw.app.MainViewModel
import ai.openclaw.app.accessibility.imageUriToJpegBase64
import ai.openclaw.app.chat.ChatMessage
import ai.openclaw.app.chat.OutgoingAttachment
import ai.openclaw.app.composeAssistantPrompt
import ai.openclaw.app.ui.chat.rememberChatDictationController
import ai.openclaw.app.ui.design.TalkWaveform
import ai.openclaw.app.ui.design.TalkWaveformPalette
import ai.openclaw.app.ui.design.TalkWaveformPhase
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

private val PillShape = RoundedCornerShape(28.dp)
private val PanelShape = RoundedCornerShape(36.dp)
private val SheetEmphasize = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val SheetExit = CubicBezierEasing(0.4f, 0f, 1f, 1f)

// Mint accent family (mock-driven). The bright set is for the charcoal panel; the deep mint keeps
// text-level accents legible on the light panel.
private val MintBright = Color(0xFF6EE7B7)
private val Mint = Color(0xFF34D399)
private val MintDeep = Color(0xFF10B981)
private val MintInk = Color(0xFF052E22)
private val MintOnLight = Color(0xFF047857)

// Solid surfaces (no glass): a warm near-black charcoal in dark mode, a warm near-white in light.
private val DarkPanel = Color(0xFF191918)
private val DarkRaised = Color(0xFF282827)
private val DarkWell = Color(0xFF212121)
private val DarkText = Color(0xFFF4F3F0)
private val DarkGuess = Color(0xFF8C8C89)
private val DarkMuted = Color(0xFFA6A6A2)
private val LightPanel = Color(0xFFF5F3EE)
private val LightRaised = Color(0xFFFFFFFF)
private val LightWell = Color(0xFFEAE7E1)
private val LightText = Color(0xFF1C1B19)
private val LightGuess = Color(0xFF8F8C86)
private val LightMuted = Color(0xFF6B6862)

private val WavePalette =
  TalkWaveformPalette(
    active = listOf(MintBright, Mint, MintDeep),
    inactive =
      listOf(
        DarkGuess.copy(alpha = 0.35f),
        DarkGuess.copy(alpha = 0.25f),
        DarkGuess.copy(alpha = 0.18f),
      ),
  )

/** Solid surface with a hairline border — the single styling primitive for every block here. */
private fun Modifier.solidSurface(
  shape: Shape,
  color: Color,
  borderAlpha: Float = 0.08f,
): Modifier =
  this
    .clip(shape)
    .background(color, shape)
    .border(BorderStroke(1.dp, Color.White.copy(alpha = borderAlpha)), shape)

internal fun assistantMessageText(message: ChatMessage): String =
  message.content.filter { it.type == "text" }.mapNotNull { it.text }.joinToString("\n").trim()

/** Plain spoken text: strips the markdown a small card and TTS should never read aloud. */
internal fun assistantSpokenText(text: String): String =
  text
    .replace(Regex("(?m)^#{1,6}\\s+"), "")
    .replace(Regex("```[a-zA-Z]*\\n?"), "")
    .replace("**", "")
    .replace("__", "")
    .replace("`", "")
    .replace(Regex("(?m)^\\s*[-*•]\\s+"), "")
    .replace(Regex("\\n{2,}"), "\n")
    .trim()

/** Length of the word-aligned prefix shared by two partial transcripts. */
private fun stablePrefixLength(previous: String, current: String): Int {
  var index = 0
  while (index < previous.length && index < current.length && previous[index] == current[index]) index += 1
  val lastSpace = if (index > 0) current.lastIndexOf(' ', index - 1) else -1
  return if (lastSpace > 0) lastSpace + 1 else 0
}
/**
 * Hold-to-ask sheet: solid charcoal panel over the current app, live two-tone dictation,
 * opt-in screen context, image attachments, and a drag-up handoff into the full conversation.
 */
@Composable
internal fun AssistantOverlay(
  viewModel: MainViewModel,
  screenContext: String?,
  screenContextProvider: suspend () -> String?,
  screenshotProvider: suspend () -> String?,
  initialPrompt: String?,
  initialIncludeScreenContext: Boolean = false,
  onDismiss: () -> Unit,
  onExpand: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val density = LocalDensity.current
  val dictation = rememberChatDictationController(viewModel)
  val partial by dictation.partialTranscript.collectAsState()

  val healthOk by viewModel.chatHealthOk.collectAsState()
  val pendingRuns by viewModel.pendingRunCount.collectAsState()
  val messages by viewModel.chatMessages.collectAsState()
  val streaming by viewModel.chatStreamingAssistant.collectAsState()

  var input by remember { mutableStateOf(initialPrompt?.trim().orEmpty()) }
  var queuedPrompt by remember { mutableStateOf<String?>(null) }
  var queuedFromVoice by remember { mutableStateOf(false) }
  var baseline by remember { mutableIntStateOf(-1) }
  var sentPrompt by remember { mutableStateOf<String?>(null) }
  var sentAtMs by remember { mutableStateOf(0L) }
  var awaitingAnswer by remember { mutableStateOf(false) }
  var spokenAnswerId by remember { mutableStateOf<String?>(null) }
  var listening by remember { mutableStateOf(false) }
  var listenJob by remember { mutableStateOf<Job?>(null) }
  var expanding by remember { mutableStateOf(false) }
  var dismissing by remember { mutableStateOf(false) }
  var includeScreenContext by remember { mutableStateOf(initialIncludeScreenContext) }
  var pendingAttachmentBase64 by remember { mutableStateOf<String?>(null) }

  // Two-tone dictation: the shared word-aligned prefix is settled (white), the tail is a guess (gray).
  var previousPartial by remember { mutableStateOf("") }
  var stableLen by remember { mutableIntStateOf(0) }
  LaunchedEffect(partial) {
    if (partial.isEmpty()) {
      previousPartial = ""
      stableLen = 0
    } else {
      stableLen = stablePrefixLength(previousPartial, partial)
      previousPartial = partial
    }
  }
  val whiteLen = min(stableLen, partial.length)

  val expandPx = with(density) { 180.dp.toPx() }
  val sheetHeightPx = with(density) { 620.dp.toPx() }
  val entryOffset = remember { Animatable(sheetHeightPx) }
  val animationsEnabled = rememberSystemAnimationsEnabled()
  LaunchedEffect(Unit) {
    if (animationsEnabled) {
      entryOffset.animateTo(0f, tween(340, easing = SheetEmphasize))
    } else {
      entryOffset.snapTo(0f)
    }
  }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  val dragState =
    rememberDraggableState { delta ->
      if (!expanding) dragOffsetPx = (dragOffsetPx + delta).coerceIn(-expandPx * 1.2f, 0f)
    }

  fun settleDrag(velocity: Float) {
    if (-dragOffsetPx > expandPx * 0.45f || -velocity > with(density) { 600.dp.toPx() }) {
      expanding = true
      onExpand()
      return
    }
    scope.launch {
      animate(
        initialValue = dragOffsetPx,
        targetValue = 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
      ) { value, _ ->
        dragOffsetPx = value
      }
    }
  }

  fun stopListening() {
    listenJob?.cancel()
    listenJob = null
    listening = false
    dictation.cancel()
  }

  fun submit(raw: String, fromVoice: Boolean) {
    val prompt = raw.trim()
    if (prompt.isEmpty() && pendingAttachmentBase64 == null) return
    stopListening()
    input = ""
    queuedFromVoice = fromVoice
    queuedPrompt = prompt
  }

  fun listen(retries: Int = 1) {
    if (listening) {
      dictation.finish()
      return
    }
    listening = true
    listenJob =
      scope.launch {
        // A cold process can briefly refuse the mic ("Busy") while the runtime starts; one quiet
        // retry, no churn — a flapping recognizer sounds like the mic button toggling itself.
        var transcript = dictation.start()
        var attempts = 0
        while (transcript == null && attempts < retries) {
          if (dictation.state.value !is ai.openclaw.app.ui.chat.ChatDictationState.Failure) break
          attempts += 1
          kotlinx.coroutines.delay(800)
          transcript = dictation.start()
        }
        listening = false
        if (!transcript.isNullOrBlank()) submit(transcript, fromVoice = true)
      }
  }

  fun dismiss() {
    if (dismissing) return
    dismissing = true
    stopListening()
    viewModel.stopChatMessageSpeech()
    scope.launch {
      if (animationsEnabled) {
        entryOffset.animateTo(sheetHeightPx, tween(260, easing = SheetExit))
      }
      onDismiss()
    }
  }

  BackHandler { dismiss() }

  // Hold-to-ask: once the gateway connection is live (bounded wait), start the mic once. Starting
  // before the runtime is ready just cycles the recognizer on and off audibly.
  LaunchedEffect(Unit) {
    if (initialPrompt.isNullOrBlank()) {
      kotlinx.coroutines.withTimeoutOrNull(8_000) {
        viewModel.chatHealthOk.first { it }
      }
      listen()
    } else {
      submit(initialPrompt, fromVoice = false)
    }
  }

  // Send once the gateway is healthy; the sheet can open before the connection finishes.
  LaunchedEffect(queuedPrompt, healthOk) {
    val prompt = queuedPrompt ?: return@LaunchedEffect
    if (!healthOk) return@LaunchedEffect
    // Fresh at every submit: context must be the screen the user is looking at NOW.
    val contextText = if (includeScreenContext) screenContextProvider() ?: screenContext else null
    val screenshot = if (includeScreenContext) screenshotProvider() else null
    val attachment =
      if (prompt.isEmpty() || pendingAttachmentBase64 != null) {
        pendingAttachmentBase64?.let {
          OutgoingAttachment(
            type = "image",
            mimeType = "image/jpeg",
            fileName = "photo.jpg",
            base64 = it,
          )
        }
      } else {
        null
      }
    if (viewModel.sendAssistantPrompt(prompt, contextText, screenshot, listOfNotNull(attachment))) {
      // The send swaps the controller to the assistant session, so transcript indices from the
      // previously loaded session are meaningless: wait for our own user message to appear.
      baseline = -1
      sentAtMs = System.currentTimeMillis()
      sentPrompt = composeAssistantPrompt(prompt, contextText)
      awaitingAnswer = true
      queuedPrompt = null
      pendingAttachmentBase64 = null
    }
  }

  // Locate the turn we just sent once its user message lands in the loaded transcript.
  if (awaitingAnswer && baseline < 0 && sentPrompt != null) {
    val idx =
      messages.indexOfLast { message ->
        message.role == "user" &&
          message.content.any { it.type == "text" && it.text?.trim() == sentPrompt }
      }
    if (idx >= 0) baseline = idx + 1
  }

  val liveText = streaming?.text.orEmpty().trim()
  val settled = pendingRuns == 0 && streaming == null
  val finalMessage =
    if (awaitingAnswer && settled && baseline >= 0) {
      // Identical prompt text can match an earlier turn; only replies newer than the send count.
      messages
        .drop(baseline)
        .filter { it.role == "assistant" && (it.timestampMs ?: Long.MAX_VALUE) >= sentAtMs - 1500 }
        .lastOrNull()
    } else {
      null
    }
  val answer = finalMessage?.let { assistantSpokenText(assistantMessageText(it)) }?.ifEmpty { null } ?: liveText
  val thinking = awaitingAnswer && finalMessage == null

  // Speak the reply only when the question was spoken — typed conversations stay silent.
  LaunchedEffect(finalMessage?.id) {
    val message = finalMessage ?: return@LaunchedEffect
    if (spokenAnswerId == message.id) return@LaunchedEffect
    spokenAnswerId = message.id
    if (!queuedFromVoice || message.isError) return@LaunchedEffect
    val text = assistantSpokenText(assistantMessageText(message))
    if (text.isEmpty()) return@LaunchedEffect
    viewModel.toggleChatMessageSpeech(messageId = message.id, text = text)
  }

  val pickImage =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        pendingAttachmentBase64 = context.runCatching { imageUriToJpegBase64(context, uri) }.getOrNull()
      }
    }
  var cameraCaptureDir by remember { mutableStateOf<java.io.File?>(null) }
  val takePhoto =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val dir = cameraCaptureDir
      cameraCaptureDir = null
      val uri = result.data?.data
      if (result.resultCode == android.app.Activity.RESULT_OK && uri != null && dir != null) {
        pendingAttachmentBase64 = context.runCatching { imageUriToJpegBase64(context, uri) }.getOrNull()
      }
      dir?.deleteRecursively()
    }
  var attachMenuExpanded by remember { mutableStateOf(false) }

  fun launchCamera() {
    val id = java.util.UUID.randomUUID().toString()
    val dir = java.io.File(java.io.File(context.cacheDir, "chat-camera"), id)
    if (!dir.isDirectory && !dir.mkdirs()) return
    cameraCaptureDir = dir
    takePhoto.launch(
      android.content.Intent(context, ai.openclaw.app.ui.chat.ChatCameraActivity::class.java)
        .putExtra(ai.openclaw.app.ui.chat.ChatCameraActivity.EXTRA_CAPTURE_ID, id),
    )
  }

  val status =
    when {
      !healthOk -> "Connecting…"
      listening -> "Listening…"
      queuedPrompt != null -> "Sending…"
      thinking -> "Thinking…"
      finalMessage != null -> "Answered"
      answer.isNotEmpty() -> "Answered"
      else -> "Ask anything"
    }

  val noRipple = remember { MutableInteractionSource() }
  val dark = isSystemInDarkTheme()
  val scheme = MaterialTheme.colorScheme
  val panel = if (dark) DarkPanel else LightPanel
  val raised = if (dark) DarkRaised else LightRaised
  val well = if (dark) DarkWell else LightWell
  val textPrimary = if (dark) DarkText else LightText
  val textGuess = if (dark) DarkGuess else LightGuess
  val textMuted = if (dark) DarkMuted else LightMuted
  val accent = if (dark) Mint else MintOnLight
  val onAccent = if (dark) MintInk else Color.White
  val edgeAlpha = if (dark) 0.08f else 0.07f

  val actionBrush = Brush.linearGradient(listOf(MintBright, MintDeep))
  val largeText = MaterialTheme.typography.headlineSmall.copy(lineHeight = 32.sp)
  val showChips = includeScreenContext && !listening && !thinking && queuedPrompt == null
  val waveHeight by animateDpAsState(
    targetValue = if (listening) 28.dp else 12.dp,
    animationSpec = tween(260, easing = FastOutSlowInEasing),
    label = "wave-height",
  )
  val pulse: Float
  if (listening && animationsEnabled) {
    val transition = rememberInfiniteTransition(label = "mic-pulse")
    pulse =
      transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "mic-pulse-scale",
      ).value
  } else {
    pulse = 1f
  }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.10f))
        .clickable(interactionSource = noRipple, indication = null) { dismiss() },
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.5f to Color.Transparent,
              1f to Color.Black.copy(alpha = 0.55f),
            ),
          ),
    )

    Column(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .offset { IntOffset(0, (entryOffset.value + dragOffsetPx).roundToInt()) }
          .draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            onDragStopped = { velocity -> settleDrag(velocity) },
          )
          .clickable(interactionSource = noRipple, indication = null) {}
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Suggestion chips float above the panel, detached from it.
      AnimatedVisibility(
        visible = showChips,
        enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 3 },
        exit = fadeOut(tween(150)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          listOf("Summarize this", "Explain this").forEach { suggestion ->
            Text(
              text = suggestion,
              style = MaterialTheme.typography.labelLarge,
              color = textPrimary,
              fontWeight = FontWeight.SemiBold,
              modifier =
                Modifier
                  .solidSurface(PillShape, panel)
                  .clickable(
                    interactionSource = noRipple,
                    indication = null,
                  ) { submit(suggestion, fromVoice = false) }
                  .padding(horizontal = 16.dp, vertical = 11.dp),
            )
          }
        }
      }

      // The one panel: context + status / answer-or-input / controls. It grows in place.
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .animateContentSize(
              animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            )
            .solidSurface(PanelShape, panel)
            .padding(horizontal = 10.dp, vertical = 12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (includeScreenContext) {
              Row(
                modifier =
                  Modifier
                    .solidSurface(PillShape, raised, edgeAlpha)
                    .clickable(interactionSource = noRipple, indication = null) { includeScreenContext = false }
                    .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp)
                    .semantics { contentDescription = "Stop reading screen" },
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  Icons.Outlined.Smartphone,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Reading this screen",
                  style = MaterialTheme.typography.labelLarge,
                  color = textPrimary,
                  fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(10.dp))
                Icon(
                  Icons.Default.Close,
                  contentDescription = null,
                  tint = textMuted,
                  modifier = Modifier.size(15.dp),
                )
              }
            } else {
              IconButton(
                modifier =
                  Modifier
                    .size(36.dp)
                    .solidSurface(CircleShape, Color.Transparent)
                    .semantics { contentDescription = "Include screen context" },
                onClick = { includeScreenContext = true },
              ) {
                Icon(
                  Icons.Outlined.Smartphone,
                  contentDescription = null,
                  tint = textMuted,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            if (pendingAttachmentBase64 != null) {
              Row(
                modifier =
                  Modifier
                    .solidSurface(PillShape, raised, edgeAlpha)
                    .clickable(interactionSource = noRipple, indication = null) { pendingAttachmentBase64 = null }
                    .padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp)
                    .semantics { contentDescription = "Remove photo" },
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  Icons.Outlined.Image,
                  contentDescription = null,
                  tint = textMuted,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Photo",
                  style = MaterialTheme.typography.labelLarge,
                  color = textPrimary,
                  fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                  Icons.Default.Close,
                  contentDescription = null,
                  tint = textMuted,
                  modifier = Modifier.size(15.dp),
                )
              }
            }
          }
          Spacer(Modifier.width(8.dp))
          IconButton(
            modifier = Modifier.size(34.dp).semantics { contentDescription = "Assistant settings" },
            onClick = { AssistantSettingsActivity.start(context as android.app.Activity) },
          ) {
            Icon(
              Icons.Outlined.Settings,
              contentDescription = null,
              tint = textMuted,
              modifier = Modifier.size(17.dp),
            )
          }
          Spacer(Modifier.width(6.dp))
          if (listening) {
            PulsingDot(color = accent, animate = animationsEnabled)
            Spacer(Modifier.width(8.dp))
            Text(
              text = "LISTENING",
              style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
              color = accent,
              fontWeight = FontWeight.SemiBold,
            )
          } else if (status != "Ask anything") {
            Text(
              text = status,
              style = MaterialTheme.typography.labelLarge,
              color = textMuted,
              fontWeight = FontWeight.SemiBold,
            )
          }
          if (thinking) {
            IconButton(
              modifier = Modifier.size(36.dp),
              onClick = {
                viewModel.abortChat()
                awaitingAnswer = false
              },
            ) {
              Icon(
                Icons.Default.Stop,
                contentDescription = "Stop answer",
                tint = textMuted,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        Spacer(Modifier.height(14.dp))

        // Answer area: the answer itself lives in this panel; input row below always accepts a
        // follow-up, spoken or typed.
        if (answer.isNotEmpty() || thinking) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                if (finalMessage?.isError == true && answer.isNotEmpty()) "Error: $answer"
                else if (answer.isNotEmpty()) answer
                else "…",
              style = largeText.copy(color = textPrimary),
              color = if (finalMessage?.isError == true) scheme.error else textPrimary,
              modifier = Modifier.weight(1f).padding(top = 8.dp, bottom = 2.dp),
              maxLines = 9,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            if (thinking) {
              TalkWaveform(
                phase = TalkWaveformPhase.Thinking,
                modifier = Modifier.width(52.dp).height(22.dp),
                palette = WavePalette,
              )
            }
          }
          Spacer(Modifier.height(10.dp))
        }

        // Input line: typed input, else two-tone transcript, else the gray "Ask anything".
        Row(
          modifier = Modifier.fillMaxWidth().heightIn(min = if (answer.isEmpty() && !thinking) 72.dp else 40.dp).padding(start = 6.dp, end = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
          ) {
            BasicTextField(
              value = input,
              onValueChange = { value ->
                input = value
                // Typing means the user took over from the mic: stop listening so results cannot
                // clobber what they are writing.
                if (value.isNotBlank() && listening) stopListening()
              },
              singleLine = true,
              textStyle = largeText.copy(color = textPrimary, fontWeight = FontWeight.Medium),
              cursorBrush = SolidColor(accent),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .semantics { contentDescription = "Ask anything" },
            )
            if (input.isEmpty()) {
              val spoken = partial.isNotEmpty()
              Text(
                text =
                  buildAnnotatedString {
                    if (spoken) {
                      withStyle(SpanStyle(color = textPrimary, fontWeight = FontWeight.Medium)) {
                        append(partial.take(whiteLen))
                      }
                      withStyle(SpanStyle(color = textGuess, fontWeight = FontWeight.Medium)) {
                        append(partial.drop(whiteLen))
                      }
                    } else {
                      withStyle(SpanStyle(color = textGuess, fontWeight = FontWeight.Medium)) {
                        append("Ask anything")
                      }
                    }
                  },
                style = largeText,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Spacer(Modifier.height(18.dp))

        // Controls: '+' | waveform well | voice | send.
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            modifier =
              Modifier
                .size(48.dp)
                .solidSurface(CircleShape, raised)
                .semantics { contentDescription = "Attach photo" },
            onClick = { attachMenuExpanded = true },
          ) {
            Icon(
              Icons.Default.Add,
              contentDescription = null,
              tint = textPrimary,
              modifier = Modifier.size(24.dp),
            )
          }
          DropdownMenu(
            expanded = attachMenuExpanded,
            onDismissRequest = { attachMenuExpanded = false },
          ) {
            DropdownMenuItem(
              text = { Text("Take photo") },
              onClick = {
                attachMenuExpanded = false
                launchCamera()
              },
            )
            DropdownMenuItem(
              text = { Text("Choose photo") },
              onClick = {
                attachMenuExpanded = false
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
            )
          }
          Spacer(Modifier.width(8.dp))
          Box(
            modifier =
              Modifier
                .weight(1f)
                .height(48.dp)
                .solidSurface(PillShape, well),
            contentAlignment = Alignment.Center,
          ) {
            TalkWaveform(
              phase =
                if (listening) {
                  TalkWaveformPhase.Listening(level = 0.55f, speechActive = true)
                } else {
                  TalkWaveformPhase.Idle
                },
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(waveHeight),
              palette = WavePalette,
            )
          }
          Spacer(Modifier.width(8.dp))
          IconButton(
            modifier =
              Modifier
                .size(48.dp)
                .solidSurface(CircleShape, raised)
                .semantics { contentDescription = if (listening) "Stop listening" else "Start listening" },
            onClick = { if (listening) dictation.finish() else listen() },
          ) {
            Icon(
              if (listening) Icons.Filled.GraphicEq else Icons.Outlined.MicNone,
              contentDescription = null,
              tint = textPrimary,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(Modifier.width(8.dp))
          val canSend = (input.isNotBlank() || pendingAttachmentBase64 != null) && queuedPrompt == null
          Box(
            modifier =
              Modifier
                .size(48.dp)
                .scale(pulse)
                .background(if (canSend || listening) actionBrush else SolidColor(raised), CircleShape)
                .semantics {
                  contentDescription = when {
                    listening -> "Stop listening"
                    canSend -> "Send"
                    else -> "Speak"
                  }
                },
          ) {
            IconButton(
              modifier = Modifier.size(48.dp),
              onClick = {
                when {
                  listening -> dictation.finish()
                  canSend -> submit(input, fromVoice = false)
                  else -> listen()
                }
              },
            ) {
              Icon(
                Icons.Default.ArrowUpward,
                contentDescription = null,
                tint = if (canSend || listening) onAccent else textPrimary,
                modifier = Modifier.size(24.dp),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
      // Drag handle + hint for the expand gesture.
      Box(
        modifier =
          Modifier
            .width(36.dp)
            .height(4.dp)
            .solidSurface(PillShape, Color.White.copy(alpha = 0.6f), borderAlpha = 0f),
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Swipe up for full chat",
        style = MaterialTheme.typography.labelMedium,
        color = Color.White.copy(alpha = 0.85f),
        fontWeight = FontWeight.Medium,
        modifier =
          Modifier
            .clip(PillShape)
            .clickable(interactionSource = noRipple, indication = null) {
              if (!expanding) {
                expanding = true
                onExpand()
              }
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun PulsingDot(
  color: Color,
  animate: Boolean,
) {
  val scale: Float
  val alpha: Float
  if (animate) {
    val transition = rememberInfiniteTransition(label = "listening-dot")
    scale =
      transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "listening-dot-scale",
      ).value
    alpha =
      transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "listening-dot-alpha",
      ).value
  } else {
    scale = 1f
    alpha = 1f
  }
  Box(
    modifier =
      Modifier
        .size(8.dp)
        .scale(scale)
        .alpha(alpha)
        .background(color, CircleShape),
  )
}
