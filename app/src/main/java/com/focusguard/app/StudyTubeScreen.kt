package com.focusguard.app

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private val StBg = Color(0xFF05060B)
private val StCard = Color(0xFF0E121D)
private val StElevated = Color(0xFF161D2E)
private val StBorder = Color(0xFF202A3E)
private val StText = Color(0xFFF8FAFC)
private val StSub = Color(0xFF94A3B8)
private val StEmerald = Color(0xFF10B981)
private val StIndigo = Color(0xFF6366F1)
private val StCyan = Color(0xFF06B6D4)
private val StRose = Color(0xFFF43F5E)

private fun buildCleanYoutubeJs(hideFeed: Boolean, hideComments: Boolean): String {
    val cssParts = mutableListOf(
        "ytm-reel-shelf-renderer, reel-shelf-renderer, ytm-shorts-lockup-view-model, a[href*='/shorts'], ytm-pivot-bar-item-renderer:nth-child(2) { display: none !important; }"
    )
    if (hideFeed) {
        cssParts.add("ytm-browse[page-subtype='home'] ytm-rich-grid-renderer, ytm-browse[page-subtype='home'] ytm-section-list-renderer { display: none !important; }")
        cssParts.add("ytm-item-section-renderer[section-identifier='related-items'] { display: none !important; }")
    }
    if (hideComments) {
        cssParts.add("ytm-comment-section-renderer, ytm-comments-entry-point-header-renderer { display: none !important; }")
    }
    val css = cssParts.joinToString(" ")
    return "(function(){" +
        "try{" +
        "if(window.location.pathname && window.location.pathname.indexOf('/shorts')===0){window.location.replace('https://m.youtube.com/results?search_query=study+lecture');return;}" +
        "var id='fg-studytube-css';" +
        "var st=document.getElementById(id);" +
        "if(!st){st=document.createElement('style');st.id=id;document.head.appendChild(st);}" +
        "st.textContent=\"" + css + "\";" +
        "}catch(e){}" +
        "})();"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyTubeScreen(
    youtubeStudyMode: Boolean,
    hideFeed: Boolean,
    hideComments: Boolean,
    customKeywords: Set<String>,
    onToggleYoutubeStudyMode: (Boolean) -> Unit,
    onToggleHideFeed: (Boolean) -> Unit,
    onToggleHideComments: (Boolean) -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit
) {
    var inBrowserMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeUrl by remember { mutableStateOf("https://m.youtube.com/results?search_query=physics+lecture+one+shot") }
    var newKeywordText by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun openStudySearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val encoded = Uri.encode(clean)
        activeUrl = "https://m.youtube.com/results?search_query=$encoded"
        inBrowserMode = true
        webViewRef?.loadUrl(activeUrl)
    }

    if (inBrowserMode) {
        Column(modifier = Modifier.fillMaxSize().background(StBg)) {
            // Distraction-Free StudyTube Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0D16))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val wv = webViewRef
                    if (wv != null && wv.canGoBack()) {
                        wv.goBack()
                    } else {
                        inBrowserMode = false
                    }
                }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = StText)
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search study topic only...", color = StSub, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StCard,
                        unfocusedContainerColor = StCard,
                        focusedBorderColor = StEmerald,
                        unfocusedBorderColor = StBorder,
                        focusedTextColor = StText,
                        unfocusedTextColor = StText
                    ),
                    modifier = Modifier.weight(1f).height(50.dp)
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(onClick = {
                    if (searchQuery.isNotBlank()) openStudySearch(searchQuery)
                }) {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = StEmerald)
                }

                IconButton(onClick = { inBrowserMode = false }) {
                    Icon(Icons.Default.Close, contentDescription = "Exit StudyTube", tint = StSub)
                }
            }

            // Clean StudyTube WebView (Shorts, Home Feed & Comments auto-stripped!)
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString() ?: return false
                                // Block Shorts inside StudyTube completely
                                if (url.contains("/shorts")) {
                                    return true
                                }
                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                val js = buildCleanYoutubeJs(hideFeed, hideComments)
                                view?.evaluateJavascript(js, null)
                            }
                        }
                        loadUrl(activeUrl)
                        webViewRef = this
                    }
                },
                update = { wv ->
                    val js = buildCleanYoutubeJs(hideFeed, hideComments)
                    wv.evaluateJavascript(js, null)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    // StudyTube Hub & Native YouTube Study Mode Controls
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "YOUTUBE FOR STUDY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = StCyan,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "StudyTube",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StText
                )
                Text(
                    text = "Zero Shorts. Zero distracting feed. Only lectures.",
                    fontSize = 13.sp,
                    color = StSub
                )
            }
        }

        // Distraction-Free In-App StudyTube Search Hero Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StCard),
                border = BorderStroke(1.2.dp, StIndigo.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF141831), Color(0xFF0C101B))))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(StIndigo.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.School, contentDescription = null, tint = StCyan, modifier = Modifier.size(23.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Distraction-Free StudyTube", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StText)
                            Text("Built-in YouTube with Shorts, Feed & Comments removed", fontSize = 11.5.sp, color = StSub)
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("e.g. Rotational Motion One Shot, Organic Chem...", color = StSub, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = StCyan) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF080B13),
                            unfocusedContainerColor = Color(0xFF080B13),
                            focusedBorderColor = StCyan,
                            unfocusedBorderColor = StBorder,
                            focusedTextColor = StText,
                            unfocusedTextColor = StText
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val q = if (searchQuery.isBlank()) "NCERT Class 12 Physics One Shot" else searchQuery
                            openStudySearch(q)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StEmerald),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Clean StudyTube", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                    }

                    // Quick 1-Tap Subject Study Searches
                    val quickTopics = listOf(
                        "NEET Physics One Shot",
                        "Organic Chemistry Revision",
                        "NCERT Biology Lecture",
                        "JEE Maths Calculus",
                        "Python Coding Tutorial",
                        "Hindustani Vocal Raga"
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickTopics.forEach { topic ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(StElevated)
                                    .border(1.dp, StBorder, RoundedCornerShape(50))
                                    .clickable {
                                        searchQuery = topic
                                        openStudySearch(topic)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(topic, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = StText)
                            }
                        }
                    }
                }
            }
        }

        // Native YouTube App Study Filter Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StCard),
                border = BorderStroke(1.dp, if (youtubeStudyMode) StEmerald.copy(alpha = 0.55f) else StBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Native YouTube Study Filter", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = StText)
                            Text("Blocks Shorts & entertainment videos inside the real YouTube app", fontSize = 11.5.sp, color = StSub)
                        }
                        Switch(
                            checked = youtubeStudyMode,
                            onCheckedChange = onToggleYoutubeStudyMode,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = StEmerald)
                        )
                    }

                    HorizontalDivider(color = StBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hide Home & Related Feed", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = StText)
                            Text("Removes distracting suggestions inside StudyTube", fontSize = 11.5.sp, color = StSub)
                        }
                        Switch(checked = hideFeed, onCheckedChange = onToggleHideFeed)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hide YouTube Comments", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = StText)
                            Text("Keeps focus 100% on the lecture video", fontSize = 11.5.sp, color = StSub)
                        }
                        Switch(checked = hideComments, onCheckedChange = onToggleHideComments)
                    }
                }
            }
        }

        // Custom Allowed Study Keywords / Channels Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StCard),
                border = BorderStroke(1.dp, StBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Custom Allowed Study Topics", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = StText)
                    Text(
                        text = "Built-in filter already allows Physics, Chemistry, Biology, Maths, NCERT, NEET, JEE, Coding & Lectures. Add your own teachers or subjects:",
                        fontSize = 11.5.sp,
                        color = StSub
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newKeywordText,
                            onValueChange = { newKeywordText = it },
                            placeholder = { Text("Add teacher or topic...", color = StSub, fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF080B13),
                                unfocusedContainerColor = Color(0xFF080B13),
                                focusedBorderColor = StEmerald,
                                unfocusedBorderColor = StBorder,
                                focusedTextColor = StText,
                                unfocusedTextColor = StText
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = {
                                if (newKeywordText.isNotBlank()) {
                                    onAddKeyword(newKeywordText)
                                    newKeywordText = ""
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = StEmerald)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.Black)
                        }
                    }

                    if (customKeywords.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            customKeywords.sorted().forEach { kw ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(StEmerald.copy(alpha = 0.16f))
                                        .border(1.dp, StEmerald.copy(alpha = 0.5f), RoundedCornerShape(50))
                                        .clickable { onRemoveKeyword(kw) }
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(kw, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StEmerald)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = StRose, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
