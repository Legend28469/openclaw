package ai.openclaw.app.accessibility

/**
 * Compact screen summary for the hold-to-ask assistant: what app is in front and what text it is
 * showing, redacted by the snapshotter's password/editable policy. Returns null when the
 * accessibility service is off, the tree is empty, or capture races the assistant sheet itself.
 */
internal const val MAX_SCREENSHOT_WIDTH = 1_080
internal const val SCREENSHOT_JPEG_QUALITY = 82

/**
 * The screen the user was last looking at, captured shortly after the assistant sheet left the
 * foreground (the service outlives the activity, so the sheet itself is never in frame). Every
 * ask uses this; it is what "currently on my screen" means while the sheet is up.
 */
internal object LastScreenCapture {
  @Volatile var text: String? = null
  @Volatile var screenshotBase64: String? = null

  fun captureNow() {
    val service = OpenClawAccessibilityService.instance ?: return
    // If the assistant sheet itself is the foreground app, this is a recreate race, not the user
    // switching away: keep the previous stash instead of capturing our own panel.
    // Compare against the runtime package: a hardcoded name is wrong for every build with a
    // different applicationId suffix (.debug, .overlaytest, release), which silently disabled
    // this guard outside the debug build.
    val selfPackage = service.packageName
    val foregroundIsSelf =
      service.rootInActiveWindow?.packageName?.toString() == selfPackage ||
        service.windows.none {
          it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION &&
            it.root?.packageName?.toString() != selfPackage
        }
    if (foregroundIsSelf) return
    text = runCatching { AssistantScreenContext.captureNow() }.getOrNull()
    screenshotBase64 = runCatching { AssistantScreenContext.captureScreenshotBase64() }.getOrNull()
    android.util.Log.d(
      "AssistantScreen",
      "stash capture: text=${text?.length ?: -1} shot=${screenshotBase64?.length ?: -1}",
    )
  }

  fun clear() {
    text = null
    screenshotBase64 = null
  }
}

object AssistantScreenContext {

  /** Pixels of the current screen as base64 JPEG, or null when unavailable. */
  fun captureScreenshotBase64(): String? {
    val service = OpenClawAccessibilityService.instance ?: return null
    // The open-time capture races the assistant sheet becoming the active window; when we are
    // already in front, ship nothing so the caller falls back to the stash instead of a picture
    // of our own panel.
    if (service.rootInActiveWindow?.packageName?.toString() == service.packageName) return null
    val pending = java.util.concurrent.CompletableFuture<android.accessibilityservice.AccessibilityService.ScreenshotResult?>()
    val delivered =
      try {
        service.takeScreenshot(
          android.view.Display.DEFAULT_DISPLAY,
          java.util.concurrent.Executors.newSingleThreadExecutor(),
          object : android.accessibilityservice.AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(screenshot: android.accessibilityservice.AccessibilityService.ScreenshotResult) {
              pending.complete(screenshot)
            }

            override fun onFailure(error: Int) {
              pending.complete(null)
            }
          },
        )
        true
      } catch (_: Throwable) {
        false
      }
    if (!delivered) return null
    val result = runCatching { pending.get(1_500, java.util.concurrent.TimeUnit.MILLISECONDS) }.getOrNull() ?: return null
    val hardwareBuffer = result.hardwareBuffer
    val softwareBitmap =
      try {
        android.graphics.Bitmap.wrapHardwareBuffer(hardwareBuffer, null)?.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
      } finally {
        hardwareBuffer.close()
      } ?: return null
    val scaled =
      if (softwareBitmap.width <= MAX_SCREENSHOT_WIDTH) {
        softwareBitmap
      } else {
        val height = (softwareBitmap.height * (MAX_SCREENSHOT_WIDTH.toFloat() / softwareBitmap.width)).toInt()
        android.graphics.Bitmap.createScaledBitmap(softwareBitmap, MAX_SCREENSHOT_WIDTH, height, true).also {
          if (it !== softwareBitmap) softwareBitmap.recycle()
        }
      }
    val bytes = java.io.ByteArrayOutputStream()
    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, SCREENSHOT_JPEG_QUALITY, bytes)
    if (scaled !== softwareBitmap) scaled.recycle() else softwareBitmap.recycle()
    return android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)
  }

  private const val MAX_SUMMARY_CHARS = 1_100

  fun captureNow(): String? {
    val service = OpenClawAccessibilityService.instance ?: return null
    val capture =
      try {
        AccessibilitySnapshotter().capture(service)
      } catch (_: Throwable) {
        return null
      }
    try {
      return summarize(capture.snapshot)
    } finally {
      // API 31-32 still pool nodes; release the tree the snapshotter retained for us.
      capture.nodesByRef.values.forEach { node ->
        @Suppress("DEPRECATION")
        runCatching { node.recycle() }
      }
    }
  }

  private fun summarize(snapshot: MobileUiSnapshot): String? {
    val windowTitle = snapshot.windowTitle
    if (snapshot.packageName == "ai.openclaw.app.debug") return null
    val parts = StringBuilder()
    windowTitle?.takeIf { it.isNotBlank() }?.let { title ->
      parts.append("window title \"").append(title.trim()).append("\", ")
    }
    val seen = HashSet<String>()
    for (node in snapshot.nodes) {
      val text = node.text?.trim()?.takeIf { it.isNotEmpty() && it != windowTitle?.trim() } ?: continue
      if (!seen.add(text)) continue
      if (parts.isNotEmpty()) parts.append(" · ")
      parts.append(text.replace('\n', ' ').take(120))
      if (parts.length >= MAX_SUMMARY_CHARS) break
    }
    if (parts.isEmpty()) return null
    return "app ${snapshot.packageName.orEmpty()}: $parts".take(MAX_SUMMARY_CHARS + 80)
  }
}

/** Decodes a picked image Uri to a capped base64 JPEG for chat attachments. */
fun imageUriToJpegBase64(context: android.content.Context, uri: android.net.Uri): String? =
  runCatching {
    val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
      decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val capped =
      if (bitmap.width <= MAX_SCREENSHOT_WIDTH) {
        bitmap
      } else {
        val height = (bitmap.height * (MAX_SCREENSHOT_WIDTH.toFloat() / bitmap.width)).toInt()
        android.graphics.Bitmap.createScaledBitmap(bitmap, MAX_SCREENSHOT_WIDTH, height, true)
      }
    val bytes = java.io.ByteArrayOutputStream()
    capped.compress(android.graphics.Bitmap.CompressFormat.JPEG, SCREENSHOT_JPEG_QUALITY, bytes)
    android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)
  }.getOrNull()
