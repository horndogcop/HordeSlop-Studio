package net.hordeslop.studio.ui.components

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import net.hordeslop.studio.data.local.MediaFileHelper
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.ui.theme.HordeColors
import org.json.JSONObject
import java.io.File

const val AI_HORDE_HOME_URL = "https://aihorde.net"

object AiHordeDomainValidator {
    private val ALLOWED_DOMAINS = listOf("aihorde.net", "haidra.net")
    private val ALLOWED_CHALLENGE_DOMAINS = listOf(
        "challenges.cloudflare.com",
        "cloudflareinsights.com",
    )

    fun isAllowedHordeDomain(url: String): Boolean {
        if (url.isBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return ALLOWED_DOMAINS.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
    }

    fun isAllowedChallengeDomain(url: String): Boolean {
        if (url.isBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return ALLOWED_CHALLENGE_DOMAINS.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
    }

    fun isAllowedInAppNavigationUrl(url: String): Boolean {
        return isAllowedHordeDomain(url) || isAllowedChallengeDomain(url)
    }

    fun shouldAttachJsBridge(restrictToHordeDomains: Boolean): Boolean = restrictToHordeDomains

    fun isTrustedJsBridgeUrl(url: String?, restrictToHordeDomains: Boolean): Boolean {
        if (!restrictToHordeDomains || url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        return isAllowedHordeDomain(url)
    }
}

object AiHordeScriptInjector {
    fun shouldInjectApiKey(apiKey: String?, embeddedSharedKey: String = ""): Boolean {
        val clean = apiKey?.trim().orEmpty()
        if (clean.isEmpty() || clean == HordeConstants.ANONYMOUS_KEY) return false
        val embedded = embeddedSharedKey.trim()
        return embedded.isEmpty() || clean != embedded
    }

    fun buildLocalStorageApiKeyScript(apiKey: String): String {
        val safeKey = JSONObject.quote(apiKey)
        return """
            (function() {
                try {
                    if (typeof window !== 'undefined' && window.localStorage) {
                        var apiKeyValue = $safeKey;
                        window.localStorage.setItem('remember_api_key', 'true');
                        window.localStorage.setItem('api_key', JSON.stringify(apiKeyValue));
                        window.localStorage.setItem('apiKey', apiKeyValue);
                    }
                } catch(e) {
                    console.error('Failed to set api_key in localStorage', e);
                }
            })();
        """.trimIndent()
    }

    fun buildBlobDownloadScript(blobUrl: String, filename: String?, mimeType: String?): String {
        val safeUrl = JSONObject.quote(blobUrl)
        val safeName = JSONObject.quote(filename.orEmpty())
        val safeMime = JSONObject.quote(mimeType.orEmpty())
        return """
            (function() {
                try {
                    fetch($safeUrl)
                        .then(function(r) { return r.blob(); })
                        .then(function(blob) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (window.AndroidBridge && reader.result) {
                                    window.AndroidBridge.downloadImage(reader.result, $safeName || null);
                                }
                            };
                            reader.readAsDataURL(blob);
                        })
                        .catch(function(e) {
                            console.error('Blob download failed', e);
                        });
                } catch(e) {
                    console.error('Blob download error', e);
                }
            })();
        """.trimIndent()
    }

    const val BRIDGE_POLYFILL_SCRIPT = """
        (function() {
            if (window.__hordeBridgeInitialized) return;
            window.__hordeBridgeInitialized = true;
            if (window.AndroidBridge) {
                if (!navigator.clipboard) {
                    navigator.clipboard = {};
                }
                var origWriteText = navigator.clipboard.writeText;
                navigator.clipboard.writeText = function(text) {
                    try {
                        window.AndroidBridge.copyToClipboard(text);
                        return Promise.resolve();
                    } catch(e) {
                        if (origWriteText) return origWriteText.call(navigator.clipboard, text);
                        return Promise.reject(e);
                    }
                };

                var origWrite = navigator.clipboard.write;
                navigator.clipboard.write = function(items) {
                    try {
                        if (!items || !items.length) return Promise.resolve();
                        var item = items[0];
                        var types = item.types || [];
                        var imageType = types.find(function(t) { return t.indexOf('image/') === 0; });
                        if (imageType) {
                            return item.getType(imageType).then(function(blob) {
                                return new Promise(function(resolve) {
                                    var reader = new FileReader();
                                    reader.onloadend = function() {
                                        if (reader.result) {
                                            window.AndroidBridge.copyImage(reader.result);
                                        }
                                        resolve();
                                    };
                                    reader.readAsDataURL(blob);
                                });
                            });
                        }
                        if (types.indexOf('text/plain') !== -1) {
                            return item.getType('text/plain').then(function(blob) {
                                return blob.text();
                            }).then(function(txt) {
                                window.AndroidBridge.copyToClipboard(txt);
                            });
                        }
                        if (origWrite) return origWrite.call(navigator.clipboard, items);
                        return Promise.resolve();
                    } catch(e) {
                        if (origWrite) return origWrite.call(navigator.clipboard, items);
                        return Promise.reject(e);
                    }
                };

                navigator.share = function(data) {
                    try {
                        data = data || {};
                        if (data.files && data.files.length > 0) {
                            var file = data.files[0];
                            return new Promise(function(resolve, reject) {
                                var reader = new FileReader();
                                reader.onloadend = function() {
                                    try {
                                        window.AndroidBridge.shareDataWithFile(
                                            data.title || '',
                                            data.text || '',
                                            data.url || '',
                                            reader.result || '',
                                            file.name || 'aihorde_share.png',
                                            file.type || 'image/png'
                                        );
                                        resolve();
                                    } catch(err) {
                                        reject(err);
                                    }
                                };
                                reader.onerror = function(err) { reject(err); };
                                reader.readAsDataURL(file);
                            });
                        }
                        window.AndroidBridge.shareData(data.title || '', data.text || '', data.url || '');
                        return Promise.resolve();
                    } catch(e) {
                        return Promise.reject(e);
                    }
                };
                navigator.canShare = function() { return true; };
            }
        })();
    """
}

class AndroidWebBridge(
    private val context: Context,
    private val onShowMessage: (String) -> Unit,
    private val isInvocationAllowed: () -> Boolean,
) {
    constructor(
        context: Context,
        onShowMessage: (String) -> Unit,
    ) : this(context, onShowMessage, { true })
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun copyToClipboard(text: String?) {
        if (text.isNullOrEmpty()) return
        mainHandler.post {
            if (!isInvocationAllowed()) return@post
            copyTextInternal(text)
        }
    }

    internal fun copyTextInternal(text: String) {
        if (text.isEmpty()) return
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("AI Horde", text))
            onShowMessage("Copied to clipboard")
        }
    }

    @JavascriptInterface
    fun copyImage(dataUrl: String?) {
        if (dataUrl.isNullOrBlank()) return
        mainHandler.post {
            if (!isInvocationAllowed()) return@post
            copyImageInternal(dataUrl)
        }
    }

    internal fun copyImageInternal(dataUrl: String) {
        if (dataUrl.isBlank()) return
        runCatching {
            val decoded = AiHordeDownloadHelper.decodeDataUri(dataUrl) ?: return@runCatching
            val contentUri = MediaFileHelper.writeTempShareUri(
                context = context,
                bytes = decoded.bytes,
                rawFilename = "clipboard_${System.currentTimeMillis()}.${decoded.extension}",
                fallbackPrefix = "hordeslop_share",
                defaultExtension = decoded.extension,
            )
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(
                ClipData(
                    ClipDescription("AI Horde Image", arrayOf(decoded.mimeType)),
                    ClipData.Item(contentUri),
                ),
            )
            onShowMessage("Copied image to clipboard")
        }.onFailure { err ->
            onShowMessage("Failed to copy image: ${err.message ?: "unknown error"}")
        }
    }

    @JavascriptInterface
    fun shareData(title: String?, text: String?, url: String?) {
        mainHandler.post {
            if (!isInvocationAllowed()) return@post
            shareDataInternal(title, text, url)
        }
    }

    internal fun shareDataInternal(title: String?, text: String?, url: String?) {
        runCatching {
            val shareText = buildString {
                if (!text.isNullOrBlank()) append(text)
                if (!url.isNullOrBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(url)
                }
            }.ifBlank { title.orEmpty() }

            if (shareText.isBlank()) return@runCatching

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, title?.takeIf { it.isNotBlank() } ?: "Share")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    @JavascriptInterface
    fun shareDataWithFile(
        title: String?,
        text: String?,
        url: String?,
        dataUrl: String?,
        filename: String?,
        mimeType: String?,
    ) {
        if (dataUrl.isNullOrBlank()) {
            shareData(title, text, url)
            return
        }
        mainHandler.post {
            if (!isInvocationAllowed()) return@post
            shareDataWithFileInternal(title, text, url, dataUrl, filename, mimeType)
        }
    }

    internal fun shareDataWithFileInternal(
        title: String?,
        text: String?,
        url: String?,
        dataUrl: String,
        filename: String?,
        mimeType: String?,
    ) {
        runCatching {
            val decoded = AiHordeDownloadHelper.decodeDataUri(dataUrl, mimeType) ?: return@runCatching
            val cleanName = filename?.takeIf { it.isNotBlank() } ?: "aihorde_share.${decoded.extension}"
            val contentUri = MediaFileHelper.writeTempShareUri(
                context = context,
                bytes = decoded.bytes,
                rawFilename = cleanName,
                fallbackPrefix = "hordeslop_share",
                defaultExtension = decoded.extension,
            )

            val shareText = buildString {
                if (!text.isNullOrBlank()) append(text)
                if (!url.isNullOrBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(url)
                }
            }

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = decoded.mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
                if (shareText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, title?.takeIf { it.isNotBlank() } ?: "Share")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }.onFailure {
            shareDataInternal(title, text, url)
        }
    }

    @JavascriptInterface
    fun downloadImage(urlOrBase64: String?, filename: String?) {
        if (urlOrBase64.isNullOrBlank()) return
        mainHandler.post {
            if (!isInvocationAllowed()) return@post
            AiHordeDownloadHelper.downloadUrl(
                context = context,
                url = urlOrBase64,
                contentDisposition = filename?.takeIf { it.isNotBlank() }?.let { "attachment; filename=\"$it\"" },
                mimeType = "image/png",
                onShowMessage = onShowMessage,
            )
        }
    }
}

object AiHordeDownloadHelper {
    data class DecodedDataUri(
        val bytes: ByteArray,
        val mimeType: String,
        val extension: String,
    )

    internal fun extractContentDispositionFilename(contentDisposition: String?): String? =
        MediaFileHelper.extractContentDispositionFilename(contentDisposition)

    internal fun sanitizeFilename(
        rawFilename: String?,
        fallbackPrefix: String = "aihorde",
        defaultExtension: String = "png",
    ): String = MediaFileHelper.sanitizeFilename(
        rawFilename = rawFilename,
        fallbackPrefix = fallbackPrefix,
        defaultExtension = defaultExtension,
    )

    internal fun resolveContainedFile(
        parentDir: File,
        rawFilename: String?,
        fallbackPrefix: String = "aihorde",
        defaultExtension: String = "png",
    ): File = MediaFileHelper.resolveContainedFile(
        parentDir = parentDir,
        rawFilename = rawFilename,
        fallbackPrefix = fallbackPrefix,
        defaultExtension = defaultExtension,
    )

    internal fun saveBytesToLegacyDirectory(
        downloadsDir: File,
        rawFilename: String?,
        bytes: ByteArray,
        defaultExtension: String,
    ): File = MediaFileHelper.saveBytesToDirectory(
        directory = downloadsDir,
        rawFilename = rawFilename,
        bytes = bytes,
        fallbackPrefix = "aihorde",
        defaultExtension = defaultExtension,
    )

    fun decodeDataUri(dataUri: String, fallbackMime: String? = null): DecodedDataUri? {
        val commaIdx = dataUri.indexOf(',')
        if (commaIdx == -1) return null
        val meta = dataUri.substring(0, commaIdx)
        val payload = dataUri.substring(commaIdx + 1)
        val isBase64 = meta.contains(";base64", ignoreCase = true)
        val bytes = if (isBase64) Base64.decode(payload, Base64.DEFAULT) else Uri.decode(payload).toByteArray()
        val rawMime = meta.removePrefix("data:").substringBefore(';').trim().takeIf { it.isNotBlank() }
            ?: fallbackMime?.takeIf { it.isNotBlank() }
            ?: "image/png"
        val ext = MediaFileHelper.extensionForMimeType(rawMime, defaultExtension = "png")
        return DecodedDataUri(bytes = bytes, mimeType = rawMime, extension = ext)
    }

    fun writeTempSharedFile(context: Context, bytes: ByteArray, filename: String): File =
        MediaFileHelper.writeTempShareFile(
            context = context,
            bytes = bytes,
            rawFilename = filename,
            fallbackPrefix = "hordeslop_share",
            defaultExtension = "png",
        )

    fun downloadUrl(
        context: Context,
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        onShowMessage: (String) -> Unit,
    ) {
        if (url.startsWith("data:", ignoreCase = true)) {
            downloadDataUri(context, url, contentDisposition, mimeType, onShowMessage)
            return
        }

        runCatching {
            val uri = Uri.parse(url)
            val guessName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val rawName = if (guessName.isNullOrBlank() || guessName == "downloadfile") {
                null
            } else {
                guessName
            }
            val finalName = sanitizeFilename(rawName, fallbackPrefix = "aihorde", defaultExtension = "png")
            val request = DownloadManager.Request(uri).apply {
                setTitle(finalName)
                setDescription("Downloading image from AI Horde")
                setMimeType(mimeType?.takeIf { it.isNotBlank() } ?: "image/png")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, finalName)
                userAgent?.takeIf { it.isNotBlank() }?.let { addRequestHeader("User-Agent", it) }
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            if (dm != null) {
                dm.enqueue(request)
                onShowMessage("Downloading $finalName...")
            } else {
                GenerationUrlParser.forwardToBrowser(context, url)
            }
        }.onFailure { err ->
            onShowMessage("Failed to start download: ${err.message ?: "unknown error"}")
        }
    }

    private fun downloadDataUri(
        context: Context,
        dataUri: String,
        contentDisposition: String?,
        mimeType: String?,
        onShowMessage: (String) -> Unit,
    ) {
        runCatching {
            val decoded = decodeDataUri(dataUri, mimeType) ?: throw IllegalArgumentException("Invalid data URI")
            val requestedName = MediaFileHelper.extractContentDispositionFilename(contentDisposition)
            val saved = MediaFileHelper.saveBytesToDownloads(
                context = context,
                bytes = decoded.bytes,
                rawFilename = requestedName,
                mimeType = decoded.mimeType,
                relativeSubdir = null,
                fallbackPrefix = "aihorde",
                defaultExtension = decoded.extension,
                notifyMediaScannerOnLegacy = true,
            )
            onShowMessage("Saved image to Downloads: ${saved.fileName}")
        }.onFailure { err ->
            onShowMessage("Failed to save image: ${err.message ?: "unknown error"}")
        }
    }
}

internal fun configureHordeJsBridge(
    webView: WebView,
    context: Context,
    restrictToHordeDomains: Boolean,
    onShowMessage: (String) -> Unit,
): Boolean {
    if (!AiHordeDomainValidator.shouldAttachJsBridge(restrictToHordeDomains)) {
        return false
    }
    val jsBridge = AndroidWebBridge(
        context = context,
        onShowMessage = onShowMessage,
        isInvocationAllowed = {
            AiHordeDomainValidator.isTrustedJsBridgeUrl(
                url = webView.url,
                restrictToHordeDomains = restrictToHordeDomains,
            )
        },
    )
    webView.addJavascriptInterface(jsBridge, "AndroidBridge")
    return true
}

@SuppressLint("SetJavaScriptEnabled")
private fun dispatchWebViewDownload(
    webView: WebView,
    context: Context,
    url: String,
    restrictToHordeDomains: Boolean,
    onShowMessage: (String) -> Unit,
    userAgent: String? = null,
    contentDisposition: String? = null,
    mimeType: String? = null,
    defaultBlobMimeType: String? = null,
    guessBlobFileName: Boolean = false,
) {
    if (url.startsWith("blob:", ignoreCase = true)) {
        if (AiHordeDomainValidator.isTrustedJsBridgeUrl(webView.url, restrictToHordeDomains)) {
            val guessed = if (guessBlobFileName) {
                URLUtil.guessFileName(url, contentDisposition, mimeType)
                    .takeUnless { it.isBlank() || it == "downloadfile" }
            } else {
                null
            }
            webView.evaluateJavascript(
                AiHordeScriptInjector.buildBlobDownloadScript(url, guessed, defaultBlobMimeType ?: mimeType),
                null,
            )
        } else {
            onShowMessage("Blob download requires opening in external browser")
        }
    } else {
        AiHordeDownloadHelper.downloadUrl(
            context = context,
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            onShowMessage = onShowMessage,
        )
    }
}

@Composable
private fun OpenInExternalBrowserButton(
    context: Context,
    currentUrl: String,
    testTag: String,
    onShowMessage: ((String) -> Unit)?,
) {
    HordeIconButton(
        tooltip = "Open current page in default browser",
        onClick = {
            if (!GenerationUrlParser.forwardToBrowser(context, currentUrl)) {
                onShowMessage?.invoke("No external browser available")
            }
        },
        modifier = Modifier
            .size(32.dp)
            .testTag(testTag),
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = "Open in browser",
            tint = HordeColors.TextSecondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

internal fun configureWebViewSettings(settings: WebSettings) {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        @Suppress("DEPRECATION")
        databaseEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        allowFileAccess = false
        allowContentAccess = false
        @Suppress("DEPRECATION")
        allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        allowUniversalAccessFromFileURLs = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        setSupportMultipleWindows(false)
    }
}

internal fun configureWebViewCookies(
    webView: WebView,
    onSetAcceptCookie: (Boolean) -> Unit = { CookieManager.getInstance().setAcceptCookie(it) },
    onSetAcceptThirdPartyCookies: (WebView, Boolean) -> Unit = { view, accept ->
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, accept)
    },
) {
    runCatching {
        onSetAcceptCookie(true)
        onSetAcceptThirdPartyCookies(webView, true)
    }
}

@Composable
fun AiHordeWebViewPane(
    onApplyParsedMetadata: (ParsedImageMetadata, String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    initialUrl: String = AI_HORDE_HOME_URL,
    homeContentDescription: String = "aihorde.net Home",
    apiKey: String? = null,
    restrictToHordeDomains: Boolean = true,
    onUrlChange: ((String) -> Unit)? = null,
    isActive: Boolean = true,
    onBackAtRoot: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var lastHordeUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var loadProgress by remember { mutableIntStateOf(0) }

    val parsedUrl = remember(currentUrl) { GenerationUrlParser.parseString(currentUrl) }
    val hasStudioParams = parsedUrl?.hasMetadata == true

    BackHandler(enabled = isActive && (canGoBack || onBackAtRoot != null)) {
        if (canGoBack) {
            webViewRef?.goBack()
        } else {
            onBackAtRoot?.invoke()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    fun injectApiKeyIfNeeded(view: WebView?, targetUrl: String? = null) {
        if (!restrictToHordeDomains) return
        val key = apiKey?.trim().orEmpty()
        if (key.isBlank() || key == HordeConstants.ANONYMOUS_KEY) return
        val url = targetUrl ?: view?.url ?: currentUrl
        if (!AiHordeDomainValidator.isTrustedJsBridgeUrl(url, restrictToHordeDomains)) return
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val host = uri.host?.lowercase() ?: return
        if (host == "aihorde.net" || host.endsWith(".aihorde.net")) {
            if (!AiHordeScriptInjector.shouldInjectApiKey(key, net.hordeslop.studio.BuildConfig.EMBEDDED_SHARED_API_KEY)) {
                return
            }
            val script = AiHordeScriptInjector.buildLocalStorageApiKeyScript(key)
            view?.evaluateJavascript(script, null)
        }
    }

    LaunchedEffect(isActive, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        if (isActive) {
            view.onResume()
        } else {
            runCatching { CookieManager.getInstance().flush() }
            view.onPause()
        }
    }

    LaunchedEffect(apiKey, currentUrl, isActive) {
        if (isActive) {
            webViewRef?.let { view ->
                injectApiKeyIfNeeded(view)
            }
        }
    }

    fun syncWebViewState(view: WebView?, url: String?, nextIsLoading: Boolean? = null) {
        if (!url.isNullOrBlank()) {
            currentUrl = url
            if (AiHordeDomainValidator.isAllowedHordeDomain(url)) {
                lastHordeUrl = url
            }
            onUrlChange?.invoke(url)
        }
        canGoBack = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
        if (nextIsLoading != null) {
            isLoading = nextIsLoading
        }
    }

    fun handleNavigation(view: WebView?, rawUrl: String): Boolean {
        if (rawUrl.isBlank()) return true
        if (rawUrl == "about:blank" || rawUrl.startsWith("blob:", ignoreCase = true)) return false
        if (rawUrl.startsWith("data:", ignoreCase = true)) {
            return restrictToHordeDomains && !rawUrl.startsWith("data:image/", ignoreCase = true)
        }
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return true

        if (restrictToHordeDomains) {
            val isAllowed = AiHordeDomainValidator.isAllowedInAppNavigationUrl(rawUrl)
            if (!isAllowed) {
                GenerationUrlParser.forwardToBrowser(context, rawUrl)
                onShowMessage("Opening external link in default browser")
                return true
            }
        }

        return when (uri.scheme?.lowercase()) {
            "https" -> false
            "http" -> {
                val upgraded = rawUrl.replaceFirst("http://", "https://", ignoreCase = true)
                view?.loadUrl(upgraded)
                true
            }
            else -> {
                GenerationUrlParser.forwardToBrowser(context, rawUrl)
                true
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(HordeColors.BarSurface)
                .border(1.dp, HordeColors.BorderSubtle)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HordeIconButton(
                tooltip = "Go back",
                onClick = { webViewRef?.goBack() },
                enabled = canGoBack,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("webview_back_button"),
            ) {
                Icon(
                    Icons.Outlined.ChevronLeft,
                    contentDescription = "Back",
                    tint = if (canGoBack) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
            HordeIconButton(
                tooltip = "Go forward",
                onClick = { webViewRef?.goForward() },
                enabled = canGoForward,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("webview_forward_button"),
            ) {
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = "Forward",
                    tint = if (canGoForward) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
            HordeIconButton(
                tooltip = if (isLoading) "Stop loading" else "Reload page",
                onClick = {
                    if (isLoading) webViewRef?.stopLoading() else webViewRef?.reload()
                },
                modifier = Modifier
                    .size(32.dp)
                    .testTag("webview_reload_button"),
            ) {
                Icon(
                    if (isLoading) Icons.Outlined.Close else Icons.Outlined.Refresh,
                    contentDescription = if (isLoading) "Stop" else "Reload",
                    tint = HordeColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
            HordeIconButton(
                tooltip = homeContentDescription,
                onClick = { webViewRef?.loadUrl(initialUrl) },
                modifier = Modifier
                    .size(32.dp)
                    .testTag("webview_home_button"),
            ) {
                Icon(
                    Icons.Outlined.Home,
                    contentDescription = homeContentDescription,
                    tint = HordeColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(HordeColors.InputSurface, RoundedCornerShape(8.dp))
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("webview_url_display"),
            ) {
                Text(
                    text = currentUrl.removePrefix("https://"),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (hasStudioParams && parsedUrl != null) {
                HordeButton(
                    tooltip = "Apply generation parameters from link to Studio",
                    onClick = {
                        onApplyParsedMetadata(
                            parsedUrl.metadata,
                            "Applied settings from ${parsedUrl.metadata.generatorSource} page",
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.padding(start = 4.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = null,
                        tint = HordeColors.OnPrimaryInk,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = " Apply",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.OnPrimaryInk,
                    )
                }
            }

            OpenInExternalBrowserButton(
                context = context,
                currentUrl = currentUrl,
                testTag = "open_in_browser_button",
                onShowMessage = onShowMessage,
            )
        }

        if (isLoading && loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = HordeColors.TealPrimary,
                trackColor = HordeColors.BarSurface,
            )
        }

        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("horde_webview"),
            factory = { ctx ->
                val nativeBridge = AndroidWebBridge(ctx, onShowMessage)
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    visibility = if (isActive) View.VISIBLE else View.GONE
                    setBackgroundColor(android.graphics.Color.parseColor("#0F131A"))
                    configureWebViewSettings(settings)

                    configureWebViewCookies(this)

                    configureHordeJsBridge(
                        webView = this,
                        context = ctx,
                        restrictToHordeDomains = restrictToHordeDomains,
                        onShowMessage = onShowMessage,
                    )

                    setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                        dispatchWebViewDownload(
                            webView = this,
                            context = ctx,
                            url = url,
                            restrictToHordeDomains = restrictToHordeDomains,
                            onShowMessage = onShowMessage,
                            userAgent = userAgent,
                            contentDisposition = contentDisposition,
                            mimeType = mimetype,
                            guessBlobFileName = true,
                        )
                    }

                    setOnCreateContextMenuListener { menu, _, _ ->
                        val hit = hitTestResult
                        if (hit.type == WebView.HitTestResult.IMAGE_TYPE || hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                            val imageUrl = hit.extra
                            if (!imageUrl.isNullOrBlank()) {
                                menu.setHeaderTitle("Image Options")
                                menu.add(0, 1, 0, "Download Image").setOnMenuItemClickListener {
                                    dispatchWebViewDownload(
                                        webView = this,
                                        context = ctx,
                                        url = imageUrl,
                                        restrictToHordeDomains = restrictToHordeDomains,
                                        onShowMessage = onShowMessage,
                                        defaultBlobMimeType = "image/png",
                                    )
                                    true
                                }
                                menu.add(0, 2, 0, "Share Image").setOnMenuItemClickListener {
                                    if (imageUrl.startsWith("data:image/", ignoreCase = true)) {
                                        nativeBridge.shareDataWithFileInternal("AI Horde Image", "", "", imageUrl, null, null)
                                    } else {
                                        nativeBridge.shareDataInternal("AI Horde Image", "", imageUrl)
                                    }
                                    true
                                }
                                menu.add(0, 3, 0, "Copy Image").setOnMenuItemClickListener {
                                    if (imageUrl.startsWith("data:image/", ignoreCase = true)) {
                                        nativeBridge.copyImageInternal(imageUrl)
                                    } else {
                                        nativeBridge.copyTextInternal(imageUrl)
                                    }
                                    true
                                }
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadProgress = newProgress
                            isLoading = newProgress < 100
                            if (newProgress >= 25) {
                                val activeUrl = view?.url ?: currentUrl
                                if (AiHordeDomainValidator.isTrustedJsBridgeUrl(activeUrl, restrictToHordeDomains)) {
                                    view?.evaluateJavascript(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT, null)
                                    injectApiKeyIfNeeded(view, activeUrl)
                                }
                            }
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        @Suppress("OVERRIDE_DEPRECATION")
                        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                            return handleNavigation(view, url.orEmpty())
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            if (request?.isForMainFrame == false) return false
                            val url = request?.url?.toString().orEmpty()
                            return handleNavigation(view, url)
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (restrictToHordeDomains && !url.isNullOrBlank() &&
                                url != "about:blank" && !url.startsWith("data:") && !url.startsWith("blob:") &&
                                !AiHordeDomainValidator.isAllowedInAppNavigationUrl(url)
                            ) {
                                view?.stopLoading()
                                GenerationUrlParser.forwardToBrowser(ctx, url)
                                onShowMessage("Opening external link in default browser")
                                if (view?.canGoBack() == true) {
                                    view.goBack()
                                } else {
                                    val fallbackUrl = lastHordeUrl.takeIf {
                                        it.isNotBlank() && AiHordeDomainValidator.isAllowedHordeDomain(it)
                                    } ?: initialUrl
                                    view?.loadUrl(fallbackUrl)
                                }
                                return
                            }
                            syncWebViewState(view, url, nextIsLoading = true)

                            if (AiHordeDomainValidator.isTrustedJsBridgeUrl(url, restrictToHordeDomains)) {
                                view?.evaluateJavascript(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT, null)
                                injectApiKeyIfNeeded(view, url)
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            runCatching { CookieManager.getInstance().flush() }
                            syncWebViewState(view, url, nextIsLoading = false)

                            val activeUrl = url ?: view?.url
                            if (AiHordeDomainValidator.isTrustedJsBridgeUrl(activeUrl, restrictToHordeDomains)) {
                                view?.evaluateJavascript(AiHordeScriptInjector.BRIDGE_POLYFILL_SCRIPT, null)
                                injectApiKeyIfNeeded(view, activeUrl)
                            }
                        }

                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            syncWebViewState(view, url)
                            if (isActive && AiHordeDomainValidator.isTrustedJsBridgeUrl(url, restrictToHordeDomains)) {
                                injectApiKeyIfNeeded(view, url)
                            }
                        }
                    }

                    loadUrl(initialUrl)
                    webViewRef = this
                }
            },
            update = { view ->
                webViewRef = view
                val targetVisibility = if (isActive) View.VISIBLE else View.GONE
                if (view.visibility != targetVisibility) {
                    view.visibility = targetVisibility
                    if (targetVisibility == View.VISIBLE) {
                        view.requestLayout()
                    }
                }
                if (isActive) {
                    injectApiKeyIfNeeded(view)
                }
            },
        )
    }
}

@Composable
fun AiHordeWebViewDialog(
    onDismiss: () -> Unit,
    apiKey: String? = null,
    initialUrl: String = AI_HORDE_HOME_URL,
    onApplyParsedMetadata: ((ParsedImageMetadata, String) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    var currentUrl by remember { mutableStateOf(initialUrl) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = HordeColors.CardSurface,
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("aihorde_webview_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HordeColors.BarSurface)
                        .border(1.dp, HordeColors.BorderSubtle)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "AI Horde",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                        )
                        Text(
                            text = "aihorde.net",
                            fontSize = 11.sp,
                            color = HordeColors.TealSoft,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OpenInExternalBrowserButton(
                            context = context,
                            currentUrl = currentUrl,
                            testTag = "dialog_open_in_browser_button",
                            onShowMessage = onShowMessage,
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("dialog_close_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Close",
                                tint = HordeColors.TextPrimary,
                            )
                        }
                    }
                }

                AiHordeWebViewPane(
                    onApplyParsedMetadata = onApplyParsedMetadata ?: { _, _ -> },
                    onShowMessage = onShowMessage ?: {},
                    initialUrl = initialUrl,
                    apiKey = apiKey,
                    restrictToHordeDomains = true,
                    onUrlChange = { currentUrl = it },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
