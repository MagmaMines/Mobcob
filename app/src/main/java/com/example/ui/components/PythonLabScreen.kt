package com.example.ui.components

import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.engine.GeckoEngineInfo
import com.example.engine.PythonRuntimeHtml
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Space
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension
import java.net.URLEncoder

@Composable
fun PythonLabScreen(
    code: String,
    onCodeChange: (String) -> Unit,
    onDismiss: () -> Unit,
    embeddedInTab: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!embeddedInTab) {
        BackHandler(onBack = onDismiss)
    }

    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var selectedTemplateId by remember { mutableStateOf(PythonRuntimeHtml.templates.first().id) }
    var runtimeStatus by remember { mutableStateOf("CPython WebAssembly ready") }
    var isRunning by remember { mutableStateOf(false) }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var bridgePort by remember { mutableStateOf<WebExtension.Port?>(null) }

    val pySession = remember(isDark) {
        val rt = GeckoEngineInfo.ensureRuntime(context)
        val html = PythonRuntimeHtml.buildHostHtml(isDark)
        val s = GeckoSession(
            GeckoSessionSettings.Builder()
                .allowJavascript(true)
                .useTrackingProtection(false)
                .build()
        )
        GeckoEngineInfo.onBridgeExtensionReady { ext ->
            mainHandler.post {
                runCatching {
                    s.webExtensionController.setMessageDelegate(
                        ext,
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, p: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        when (obj.optString("type")) {
                                            "ready" -> {
                                                if (obj.optBoolean("isTopFrame", true)) {
                                                    bridgePort = p
                                                }
                                            }
                                            "pyEvent" -> {
                                                val evType = obj.optString("eventType")
                                                val payload = obj.optString("payload")
                                                mainHandler.post {
                                                    when (evType) {
                                                        "status" -> runtimeStatus = payload
                                                        "done", "error" -> isRunning = false
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    override fun onDisconnect(p: WebExtension.Port) {
                                        if (bridgePort === p) bridgePort = null
                                    }
                                })
                            }
                        },
                        GeckoEngineInfo.MESSAGE_APP_NAME
                    )
                }
            }
        }
        s.open(rt)
        s.load(GeckoSession.Loader().data(html.toByteArray(Charsets.UTF_8), "text/html"))
        s
    }

    DisposableEffect(pySession) {
        onDispose {
            bridgePort = null
            runCatching { pySession.stop() }
            runCatching { pySession.close() }
        }
    }

    fun evalInPython(js: String) {
        val port = bridgePort ?: return
        runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "eval")
                    put("id", (System.nanoTime() and 0x7FFFFFFF).toInt())
                    put("code", js)
                }
            )
        }
    }

    fun executeCode(script: String) {
        isRunning = true
        val encoded = URLEncoder.encode(script, "UTF-8").replace("+", "%20")
        evalInPython("window.mobcobRunPython && window.mobcobRunPython('$encoded')")
    }

    fun installPackage(pkg: String) {
        evalInPython("window.mobcobInstallPkg && window.mobcobInstallPkg('$pkg')")
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .then(if (embeddedInTab) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.sm, vertical = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    modifier = Modifier.weight(1f)
                ) {
                    if (!embeddedInTab) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("python_lab_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                        }
                    } else {
                        Spacer(modifier = Modifier.size(6.dp))
                    }
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.section_python_lab),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = stringResource(R.string.badge_new_star),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val html = PythonRuntimeHtml.buildHostHtml(isDark)
                        pySession.load(GeckoSession.Loader().data(html.toByteArray(Charsets.UTF_8), "text/html"))
                    }
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset Python runtime")
                }
            }

            // Template selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Space.md, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                PythonRuntimeHtml.templates.forEach { tpl ->
                    FilterChip(
                        selected = selectedTemplateId == tpl.id,
                        onClick = {
                            selectedTemplateId = tpl.id
                            onCodeChange(tpl.code)
                        },
                        label = { Text(tpl.label, maxLines = 1) }
                    )
                }
            }

            // Quick package install chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Space.md),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Load:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf("numpy", "pandas", "polars", "scipy").forEach { pkg ->
                    AssistChip(
                        onClick = { installPackage(pkg) },
                        label = { Text(pkg, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Code editor
            OutlinedTextField(
                value = code,
                onValueChange = onCodeChange,
                textStyle = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                label = { Text("Python 3 (WebAssembly)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.05f)
                    .padding(horizontal = Space.md, vertical = Space.sm)
                    .testTag("python_code_editor"),
                shape = RoundedCornerShape(14.dp)
            )

            // Run toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.md, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = runtimeStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.size(Space.sm))
                Button(
                    onClick = { executeCode(code) },
                    enabled = !isRunning,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("python_run_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (isRunning) "Running…" else "Run")
                }
            }

            // Live WASM Output Console
            AndroidView(
                factory = { ctx ->
                    GeckoView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setSession(pySession)
                    }
                },
                update = { gv ->
                    if (gv.session !== pySession) {
                        runCatching { gv.releaseSession() }
                        gv.setSession(pySession)
                    }
                },
                onRelease = { gv ->
                    if (gv.session === pySession) {
                        runCatching { gv.releaseSession() }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.95f)
                    .padding(horizontal = Space.md, vertical = Space.sm)
                    .clip(RoundedCornerShape(16.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .background(MaterialTheme.colorScheme.surface)
            )
        }
    }
}
