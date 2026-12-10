package ai.openclaw.app.ui

import ai.openclaw.app.MainViewModel
import ai.openclaw.app.R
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
import androidx.compose.material.icons.outlined.ErrorOutline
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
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
private val PanelShape = RoundedCornerShape(12.dp)
private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val FieldShape = RoundedCornerShape(22.dp)
private val SheetEmphasize = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val SheetExit = CubicBezierEasing(0.4f, 0f, 1f, 1f)

// Red accent family: the bright shade is for waveforms, the deep one for borders.
private val AccentBright = Color(0xFFFF5C5C)

// Solid surfaces (no glass): a cool near-black in dark mode, plain white in light.
private val DarkSurface = Color(0xFF161920)
private val DarkRaised = Color(0xFF191C24)
private val DarkWell = Color(0xFF1F2330)
private val DarkText = Color(0xFFF4F4F5)
private val DarkGuess = Color(0xFF8B8B94)
private val DarkMuted = Color(0xFFBCBCC0)
private val DarkBorder = Color(0xFF1E2028)
private val DarkBorderStrong = Color(0xFF2E3040)
private val DarkAccent = Color(0xFFFF5C5C)
private val DarkAccentBorder = Color(0xFFD13C3C)
private val DarkAccentSoft = Color(0xFF29202B)
private val DarkDanger = Color(0xFFF87171)
private val DarkDangerSoft = Color(0xFF38282C)
private val LightSurface = Color(0xFFFFFFFF)
private val LightRaised = Color(0xFFFFFFFF)
private val LightWell = Color(0xFFEFEFF3)
private val LightText = Color(0xFF101014)
private val LightGuess = Color(0xFF787885)
private val LightMuted = Color(0xFF52525B)
private val LightBorder = Color(0xFFE4E4EA)
private val LightBorderStrong = Color(0xFFCFCFD8)
private val LightAccent = Color(0xFFC23434)
private val LightAccentBorder = Color(0xFFA32C2C)
private val LightAccentSoft = Color(0xFFF6E0E0)
private val LightDanger = Color(0xFFB91C1C)
private val LightDangerSoft = Color(0xFFF6E4E4)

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
  // The prompt of a send that never landed; non-null renders the retryable error panel.
  var failedPrompt by remember { mutableStateOf<String?>(null) }
  // The raw prompt of the current/latest submit, before screen context is composed in.
  var lastRawPrompt by remember { mutableStateOf<String?>(null) }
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
    failedPrompt = null
    lastRawPrompt = prompt
    if (prompt.isEmpty() && pendingAttachmentBase64 == null) return
    stopListening()
    input = ""
    queuedFromVoice = fromVoice
    queuedPrompt = prompt
  }

  // Retry re-submits the user's raw words; submit() composes fresh screen context, so the
  // recovered prompt must be the raw one (lastRawPrompt), never the already-wrapped sentPrompt.
  fun retry(prompt: String) {
    failedPrompt = null
    submit(prompt, fromVoice = false)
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

  // Voice-first only when the sheet just opened onto a settling connection. A mic that starts
  // several seconds late, while the user is already reading or typing, feels broken: bound the
  // wait to 1.5s and never auto-grab the mic when voice is disabled. Manual mic stays available.
  LaunchedEffect(Unit) {
    if (initialPrompt.isNullOrBlank()) {
      val healthy =
        kotlinx.coroutines.withTimeoutOrNull(1_500) {
          viewModel.chatHealthOk.first { it }
        } != null
      if (healthy && viewModel.micEnabled.value) listen()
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

  // A send that never lands (dead socket, gateway rejection) must not leave the sheet on dots
  // forever: after 25 quiet seconds with no run, no stream and no reply message, surface the
  // failure as a retryable prompt instead.
  LaunchedEffect(thinking) {
    if (thinking) {
      kotlinx.coroutines.delay(25_000)
      val msgs = viewModel.chatMessages.value
      val answered =
        baseline >= 0 &&
          msgs.drop(baseline).any { m ->
            m.role == "assistant" && (m.timestampMs ?: Long.MAX_VALUE) >= sentAtMs - 1500
          }
      if (awaitingAnswer && !answered && viewModel.pendingRunCount.value == 0 && viewModel.chatStreamingAssistant.value == null) {
        awaitingAnswer = false
        failedPrompt = lastRawPrompt
      }
    }
  }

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
  val largeFont = density.fontScale >= 1.5f
  // The context chip and photo chip are wide: with them shown, the controls get their own row.
  val headerControlsOwnRow = largeFont || includeScreenContext || pendingAttachmentBase64 != null
  val panel = if (dark) DarkSurface else LightSurface
  val raised = if (dark) DarkRaised else LightRaised
  val well = if (dark) DarkWell else LightWell
  val textPrimary = if (dark) DarkText else LightText
  val textGuess = if (dark) DarkGuess else LightGuess
  val textMuted = if (dark) DarkMuted else LightMuted
  val accent = if (dark) DarkAccent else LightAccent
  val onAccent = Color.White
  val border = if (dark) DarkBorder else LightBorder
  val borderStrong = if (dark) DarkBorderStrong else LightBorderStrong
  val accentBorder = if (dark) DarkAccentBorder else LightAccentBorder
  val accentSoft = if (dark) DarkAccentSoft else LightAccentSoft
  val danger = if (dark) DarkDanger else LightDanger
  val dangerSoft = if (dark) DarkDangerSoft else LightDangerSoft

  val WavePalette =
    TalkWaveformPalette(
      active = listOf(AccentBright, accent, accentBorder),
      inactive =
        listOf(
          textGuess.copy(alpha = 0.35f),
          textGuess.copy(alpha = 0.25f),
          textGuess.copy(alpha = 0.18f),
        ),
    )

  // Type scale: Manrope from the theme, with size, weight and line height pinned.
  fun style(
    base: TextStyle,
    size: Int,
    weight: FontWeight,
    lineHeight: Int,
  ): TextStyle =
    base.copy(
      fontSize = size.sp,
      fontWeight = weight,
      lineHeight = lineHeight.sp,
      letterSpacing = 0.sp,
    )

  val titleStyle = style(MaterialTheme.typography.titleMedium, 16, FontWeight.SemiBold, 22)
  val bodyStyle = style(MaterialTheme.typography.bodyMedium, 15, FontWeight.Normal, 22)
  val chipStyle = style(MaterialTheme.typography.labelLarge, 14, FontWeight.SemiBold, 20)
  val labelStyle = style(MaterialTheme.typography.labelLarge, 13, FontWeight.SemiBold, 18)
  val captionStyle = style(MaterialTheme.typography.labelSmall, 12, FontWeight.Medium, 16)
  val fieldTextStyle = bodyStyle.copy(color = textPrimary)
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

  // Header controls after the title: screen context, photo, status, stop. The settings button
  // sits at the end of the first row in both layouts.
  val headerControls: @Composable () -> Unit = {
    if (includeScreenContext) {
      Row(
        modifier =
          Modifier
            .clip(PillShape)
            .background(accentSoft)
            .clickable(interactionSource = noRipple, indication = null) { includeScreenContext = false }
            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
            .semantics { contentDescription = "Stop reading screen" },
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // App mark: a plain rounded square, no icon.
        Box(Modifier.size(12.dp).background(accent, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(6.dp))
        Text(
          text = "Reading this screen",
          style = captionStyle,
          color = accent,
        )
        Spacer(Modifier.width(6.dp))
        Icon(
          Icons.Default.Close,
          contentDescription = null,
          tint = accent,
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
          tint = textGuess,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    if (pendingAttachmentBase64 != null) {
      Row(
        modifier =
          Modifier
            .clip(PillShape)
            .background(raised)
            .border(BorderStroke(1.dp, border), PillShape)
            .clickable(interactionSource = noRipple, indication = null) { pendingAttachmentBase64 = null }
            .padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp)
            .semantics { contentDescription = "Remove photo" },
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          Icons.Outlined.Image,
          contentDescription = null,
          tint = textMuted,
          modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text = "Photo",
          style = labelStyle,
          color = textPrimary,
        )
        Spacer(Modifier.width(6.dp))
        Icon(
          Icons.Default.Close,
          contentDescription = null,
          tint = textMuted,
          modifier = Modifier.size(15.dp),
        )
      }
    }
    if (listening) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        PulsingDot(color = accent, animate = animationsEnabled)
        Spacer(Modifier.width(6.dp))
        Text(
          text = "Listening",
          style = captionStyle,
          color = accent,
        )
      }
    } else if (status != "Ask anything") {
      Text(
        text = status,
        style = captionStyle,
        color = textMuted,
      )
    }
    if (thinking) {
      IconButton(
        modifier = Modifier.size(48.dp),
        onClick = {
          viewModel.abortChat()
          awaitingAnswer = false
        },
      ) {
        Icon(
          Icons.Default.Stop,
          contentDescription = "Stop answer",
          tint = textMuted,
          modifier = Modifier.size(18.dp),
        )
      }
    }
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
          .imePadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Bottom sheet: handle + header / suggestions / answer / input + controls. It grows in place.
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .animateContentSize(
              animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            )
            .shadow(12.dp, SheetShape)
            .drawWithContent {
              // The border runs along the top and the sides only; trim its bottom hairline.
              clipRect(bottom = size.height - 1.dp.toPx()) { this@drawWithContent.drawContent() }
            }
            .clip(SheetShape)
            .background(panel)
            .border(BorderStroke(1.dp, borderStrong), SheetShape),
      ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
          Box(
            modifier =
              Modifier
                .padding(top = 8.dp)
                .size(32.dp, 4.dp)
                .background(textGuess, PillShape),
          )
        }
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
          // Header row: claw glyph, title over subtitle, then the trailing controls.
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              painterResource(R.drawable.ic_claw_mark),
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "OpenClaw",
                style = titleStyle,
                color = textPrimary,
                maxLines = 1,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "Quick ask",
                style = captionStyle,
                color = textGuess,
              )
            }
            if (!headerControlsOwnRow) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                headerControls()
              }
            }
            IconButton(
              modifier = Modifier.size(48.dp).semantics { contentDescription = "Assistant settings" },
              onClick = { AssistantSettingsActivity.start(context as android.app.Activity) },
            ) {
              Icon(
                Icons.Outlined.Settings,
                contentDescription = null,
                tint = textMuted,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          if (headerControlsOwnRow) {
            // Large text: the controls drop to their own row so nothing collides.
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              headerControls()
            }
          }

          // Suggestion chips live inside the sheet, 16dp under the header.
          AnimatedVisibility(
            visible = showChips,
            enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 3 },
            exit = fadeOut(tween(150)),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Spacer(Modifier.height(16.dp))
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                listOf("Summarize this", "Explain this").forEach { suggestion ->
                  Text(
                    text = suggestion,
                    style = chipStyle,
                    color = textPrimary,
                    modifier =
                      Modifier
                        .clip(PillShape)
                        .background(raised)
                        .border(BorderStroke(1.dp, border), PillShape)
                        .clickable(
                          interactionSource = noRipple,
                          indication = null,
                        ) { submit(suggestion, fromVoice = false) }
                        .heightIn(min = 36.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                  )
                }
              }
            }
          }

          // Answer area: the answer itself lives in this sheet; input row below always accepts a
          // follow-up, spoken or typed.
          if (answer.isNotEmpty() || thinking || failedPrompt != null) {
            Spacer(Modifier.height(16.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.Top,
            ) {
              val isError = finalMessage?.isError == true || failedPrompt != null
              val answerText =
                if (failedPrompt != null) "Couldn't send. Check that OpenClaw is running, then retry."
                else if (isError && answer.isNotEmpty()) "Error: $answer"
                else if (answer.isNotEmpty()) answer
                else "…"
              if (isError) {
                // Error panel: same text, framed so it reads as a failure, not an answer.
                Row(
                  modifier =
                    Modifier
                      .weight(1f)
                      .clip(PanelShape)
                      .background(dangerSoft)
                      .border(BorderStroke(1.dp, danger.copy(alpha = 0.4f)), PanelShape)
                      .clickable(
                        interactionSource = noRipple,
                        indication = null,
                      ) {
                        failedPrompt?.let { retry(it) }
                      }
                      .semantics { contentDescription = "Retry" }
                      .padding(12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = danger,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(12.dp))
                  Text(
                    text = answerText,
                    style = bodyStyle,
                    color = textPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 9,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              } else {
                // 20dp leading inset; the small claw sits level with the first line (22sp).
                Box(
                  modifier = Modifier.width(20.dp),
                  contentAlignment = Alignment.TopStart,
                ) {
                  Icon(
                    painterResource(R.drawable.ic_claw_mark),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(top = 4.dp).size(14.dp),
                  )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                  text = answerText,
                  style = bodyStyle,
                  color = textPrimary,
                  modifier = Modifier.weight(1f),
                  maxLines = 9,
                  overflow = TextOverflow.Ellipsis,
                )
                if (thinking) {
                  Spacer(Modifier.width(8.dp))
                  TalkWaveform(
                    phase = TalkWaveformPhase.Thinking,
                    modifier = Modifier.width(52.dp).height(22.dp),
                    palette = WavePalette,
                  )
                }
              }
            }
            Spacer(Modifier.height(12.dp))
          } else {
            Spacer(Modifier.height(16.dp))
          }

          // Input field: typed input, else two-tone transcript, else the quiet "Ask anything".
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(FieldShape)
                .background(raised)
                .border(BorderStroke(1.dp, border), FieldShape)
                .heightIn(min = 44.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
          ) {
            Box(modifier = Modifier.fillMaxWidth()) {
              BasicTextField(
                value = input,
                onValueChange = { value ->
                  input = value
                  // Typing means the user took over from the mic: stop listening so results cannot
                  // clobber what they are writing.
                  if (value.isNotBlank() && listening) stopListening()
                },
                singleLine = true,
                textStyle = fieldTextStyle,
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
                  style = bodyStyle,
                  modifier = Modifier.fillMaxWidth(),
                  maxLines = 3,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          Spacer(Modifier.height(12.dp))

          // Controls: attach | waveform well | mic | action.
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box {
              IconButton(
                modifier =
                  Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(raised)
                    .border(BorderStroke(1.dp, border), CircleShape)
                    .semantics { contentDescription = "Attach photo" },
                onClick = { attachMenuExpanded = true },
              ) {
                Icon(
                  Icons.Default.Add,
                  contentDescription = null,
                  tint = textPrimary,
                  modifier = Modifier.size(22.dp),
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
            }
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clip(PillShape)
                  .background(if (listening) accentSoft else well)
                  .border(BorderStroke(1.dp, if (listening) accentBorder else border), PillShape),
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
            IconButton(
              modifier =
                Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(raised)
                  .border(BorderStroke(1.dp, border), CircleShape)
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
            val canSend = (input.isNotBlank() || pendingAttachmentBase64 != null) && queuedPrompt == null
            val actionActive = canSend || listening
            Box(
              modifier =
                Modifier
                  .size(48.dp)
                  .scale(pulse)
                  .clip(CircleShape)
                  .background(if (actionActive) accent else raised)
                  .border(BorderStroke(1.dp, if (actionActive) accent else border), CircleShape)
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
                  when {
                    canSend -> Icons.Default.ArrowUpward
                    listening -> Icons.Default.Stop
                    else -> Icons.Outlined.MicNone
                  },
                  contentDescription = null,
                  tint = if (actionActive) onAccent else textPrimary,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(6.dp))
      // Expand hint: the whole sheet drags up, the label is a tap shortcut.
      Text(
        text = "Swipe up for full chat",
        style = labelStyle,
        color = textMuted,
        modifier =
          Modifier
            .clip(PillShape)
            .clickable(interactionSource = noRipple, indication = null) {
              if (!expanding) {
                expanding = true
                onExpand()
              }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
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
