package com.mykaraoke.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dotmelo.music.R
import com.mykaraoke.app.data.AccountTasteManager
import com.mykaraoke.app.data.LinkedAccountState
import com.mykaraoke.app.data.LinkedSource
import org.json.JSONObject

@Composable
fun LinkedAccountsDialog(
    accounts: Map<LinkedSource, LinkedAccountState>,
    tasteArtists: List<String>,
    syncToFavorites: Boolean,
    syncingSources: Set<LinkedSource>,
    onToggleSyncToFavorites: (Boolean) -> Unit,
    onSaveInput: (LinkedSource, String) -> Unit,
    onWebLoginCompleted: (LinkedSource, Boolean, List<String>, List<String>) -> Unit,
    onSyncSource: (LinkedSource) -> Unit,
    onSyncAll: () -> Unit,
    onDisconnectSource: (LinkedSource) -> Unit,
    onDismiss: () -> Unit
) {
    var webLoginSource by remember { mutableStateOf<LinkedSource?>(null) }
    val connectedCount = accounts.values.count { it.isConnected }
    val isAnySyncing = syncingSources.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Linked Music Accounts",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "$connectedCount / ${LinkedSource.entries.size} linked • Taste & Playlists Sync",
                        color = MyKaraokeColors.NeonCyan,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = onSyncAll,
                    enabled = !isAnySyncing && connectedCount > 0,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MyKaraokeColors.NeonGreen,
                        contentColor = MyKaraokeColors.BgDark
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    if (isAnySyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = MyKaraokeColors.BgDark
                        )
                    } else {
                        Text("Sync All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Sign in to any platform, open your Library/Playlists or Liked Songs, and tap \"Sync Page\". Synced playlists appear in Library and guide Home recommendations.",
                    color = MyKaraokeColors.ChipTextUnselected,
                    fontSize = 11.sp
                )

                if (tasteArtists.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Learned Music Taste",
                            color = MyKaraokeColors.NeonGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tasteArtists.take(10).forEach { artist ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MyKaraokeColors.NeonGreen.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, MyKaraokeColors.NeonGreen.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = artist,
                                        color = MyKaraokeColors.NeonGreen,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MyKaraokeColors.BgDarkSecondary,
                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Add Synced Likes to Favorites", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Auto-heart top imported songs in Library", color = MyKaraokeColors.ChipTextUnselected, fontSize = 10.sp)
                        }
                        Switch(
                            checked = syncToFavorites,
                            onCheckedChange = onToggleSyncToFavorites,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MyKaraokeColors.BgDark,
                                checkedTrackColor = MyKaraokeColors.NeonGreen
                            )
                        )
                    }
                }

                LinkedSource.entries.forEach { source ->
                    val state = accounts[source] ?: LinkedAccountState(source)
                    val isSyncing = syncingSources.contains(source)
                    SourceAccountCard(
                        state = state,
                        isSyncing = isSyncing,
                        onSaveInput = { input -> onSaveInput(source, input) },
                        onOpenWebLogin = { webLoginSource = source },
                        onSync = { onSyncSource(source) },
                        onDisconnect = { onDisconnectSource(source) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = MyKaraokeColors.NeonGreen, fontWeight = FontWeight.Bold)
            }
        }
    )

    webLoginSource?.let { src ->
        AccountWebLoginDialog(
            source = src,
            initialUrl = src.loginUrl,
            actionLabel = "Sync Page",
            onDismiss = { webLoginSource = null },
            onCheckAndFinish = { signedInHint, links, titles ->
                webLoginSource = null
                onWebLoginCompleted(src, signedInHint, links, titles)
            }
        )
    }
}

@Composable
private fun SourceAccountCard(
    state: LinkedAccountState,
    isSyncing: Boolean,
    onSaveInput: (String) -> Unit,
    onOpenWebLogin: () -> Unit,
    onSync: () -> Unit,
    onDisconnect: () -> Unit
) {
    val src = state.source
    var expanded by remember { mutableStateOf(false) }
    var draftInput by remember(state.accountIdOrUrl) { mutableStateOf(state.accountIdOrUrl) }

    val statusText = when {
        state.syncedTrackCount > 0 -> {
            val ago = AccountTasteManager.formatLastSync(state.lastSyncedAtMs)
            val plPart = if (state.syncedPlaylistCount > 0) " • ${state.syncedPlaylistCount} playlist" else ""
            val suffix = if (ago.isNotBlank()) " • $ago" else ""
            "Synced ${state.syncedTrackCount} songs$plPart$suffix"
        }
        state.isWebSignedIn -> "Signed in • Tap Web Login > Playlists > Sync Page"
        state.accountIdOrUrl.isNotBlank() -> "ID / Link saved"
        else -> "Not linked"
    }

    val statusColor = if (state.isConnected) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MyKaraokeColors.BgDarkSecondary,
        border = BorderStroke(
            1.dp,
            if (state.isConnected) MyKaraokeColors.NeonGreen.copy(alpha = 0.45f)
            else MyKaraokeColors.CardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = src.label,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusText,
                            color = statusColor,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = if (expanded) "Hide" else if (state.isConnected) "Manage" else "Link",
                    color = MyKaraokeColors.NeonCyan,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            if (expanded) {
                Text(
                    text = src.hint,
                    color = MyKaraokeColors.ChipTextUnselected,
                    fontSize = 10.sp
                )
                OutlinedTextField(
                    value = draftInput,
                    onValueChange = { draftInput = it },
                    placeholder = { Text(src.placeholder, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onOpenWebLogin,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                    ) {
                        Text(
                            text = if (state.isWebSignedIn) "Open Library" else "Web Login",
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = {
                            onSaveInput(draftInput)
                            onSync()
                        },
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MyKaraokeColors.NeonGreen,
                            contentColor = MyKaraokeColors.BgDark
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = MyKaraokeColors.BgDark
                            )
                        } else {
                            Text("Sync Data", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                if (state.isConnected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Disconnect ${src.label}",
                            color = Color(0xFFFF6B6B),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable {
                                    draftInput = ""
                                    onDisconnect()
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AccountWebLoginDialog(
    source: LinkedSource,
    initialUrl: String = source.loginUrl,
    actionLabel: String = "Sync Page",
    onDismiss: () -> Unit,
    onCheckAndFinish: (Boolean, List<String>, List<String>) -> Unit
) {
    var pageLoading by remember { mutableStateOf(true) }
    var loginDetected by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun extractAndFinish() {
        val wv = webViewRef
        if (wv == null) {
            onCheckAndFinish(loginDetected, emptyList(), emptyList())
            return
        }
        val js = """
            (function() {
              try {
                var links = [];
                var titles = [];
                var seen = {};
                var anchors = document.querySelectorAll('a[href]');
                for (var i = 0; i < anchors.length && links.length < 80; i++) {
                  var href = anchors[i].href || '';
                  if (!href || seen[href]) continue;
                  if (href.indexOf('playlist') !== -1 || href.indexOf('list=') !== -1 || href.indexOf('/watch?v=') !== -1 || href.indexOf('/track/') !== -1) {
                    seen[href] = 1;
                    links.push(href);
                    var t = (anchors[i].innerText || anchors[i].getAttribute('title') || '').trim().split('\n')[0].substring(0, 80);
                    titles.push(t);
                  }
                }
                return JSON.stringify({ links: links, titles: titles });
              } catch(e) {
                return JSON.stringify({ links: [], titles: [] });
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { raw ->
            val links = ArrayList<String>()
            val titles = ArrayList<String>()
            runCatching {
                val cleaned = if (raw != null && raw.startsWith("\"") && raw.endsWith("\"")) {
                    JSONObject("{\"s\":$raw}").getString("s")
                } else raw.orEmpty()
                val obj = JSONObject(cleaned)
                val lArr = obj.optJSONArray("links")
                val tArr = obj.optJSONArray("titles")
                if (lArr != null) {
                    for (i in 0 until lArr.length()) {
                        links.add(lArr.optString(i))
                        titles.add(tArr?.optString(i).orEmpty())
                    }
                }
            }
            onCheckAndFinish(loginDetected, links, titles)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 18.dp),
            shape = RoundedCornerShape(18.dp),
            color = MyKaraokeColors.BgDark
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MyKaraokeColors.CardDark)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source.label,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (loginDetected) "Signed in! Open Playlists/Likes & tap $actionLabel"
                                else if (pageLoading) "Loading..."
                                else "Sign in, then tap $actionLabel",
                                color = if (loginDetected) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = { extractAndFinish() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MyKaraokeColors.NeonGreen,
                            contentColor = MyKaraokeColors.BgDark
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(actionLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Quick navigation chips: Home | My Playlists | Liked Songs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MyKaraokeColors.BgDarkSecondary)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Home" to source.loginUrl,
                        "My Playlists" to source.libraryUrl,
                        "Liked Songs" to source.likedUrl
                    ).forEach { (label, url) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MyKaraokeColors.CardDark,
                            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder),
                            modifier = Modifier.clickable { webViewRef?.loadUrl(url) }
                        ) {
                            Text(
                                text = label,
                                color = MyKaraokeColors.NeonCyan,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            WebView(ctx).apply {
                                webViewRef = this
                                cm.setAcceptThirdPartyCookies(this, true)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    userAgentString =
                                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                                }
                                webChromeClient = WebChromeClient()
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        pageLoading = true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        pageLoading = false
                                        val cookies = runCatching {
                                            cm.getCookie(source.cookieDomain).orEmpty() + "; " +
                                                cm.getCookie("https://music.youtube.com").orEmpty() + "; " +
                                                cm.getCookie(url ?: "").orEmpty()
                                        }.getOrDefault("")
                                        if (source.hasAuthCookie(cookies)) {
                                            loginDetected = true
                                            cm.flush()
                                        }
                                    }
                                }
                                loadUrl(initialUrl)
                            }
                        }
                    )

                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching { CookieManager.getInstance().flush() }
                        }
                    }

                    if (pageLoading) {
                        CircularProgressIndicator(
                            color = MyKaraokeColors.NeonGreen,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                                .size(24.dp),
                            strokeWidth = 2.5.dp
                        )
                    }
                }
            }
        }
    }
}
