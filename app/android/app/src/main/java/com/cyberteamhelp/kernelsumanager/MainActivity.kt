package com.cyberteamhelp.kernelsumanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

// CTH KernelSU Manager — companion/guide app ONLY.
// It never flashes anything, never writes any partition, and runs only fixed,
// read-only root checks (id / ls modules) when the user taps the button.
class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = false
            textZoom = 100
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(), "Android")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    private fun js(call: String) = runOnUiThread { web.evaluateJavascript(call, null) }
    private fun esc(s: String) = JSONObject.quote(s)

    inner class Bridge {
        @JavascriptInterface fun appVersion(): String =
            try { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0" } catch (e: Exception) { "1.0.0" }

        @JavascriptInterface fun deviceInfo(): String {
            val o = JSONObject()
            o.put("model", Build.MODEL ?: "")
            o.put("device", Build.DEVICE ?: "")
            o.put("brand", Build.BRAND ?: "")
            o.put("android", Build.VERSION.RELEASE ?: "")
            o.put("sdk", Build.VERSION.SDK_INT)
            o.put("fingerprint", Build.FINGERPRINT ?: "")
            o.put("kernel", System.getProperty("os.version") ?: "")
            o.put("abi", Build.SUPPORTED_ABIS?.firstOrNull() ?: "")
            o.put("verifiedBoot", prop("ro.boot.verifiedbootstate"))
            o.put("flashLocked", prop("ro.boot.flash.locked"))
            o.put("vbmetaState", prop("ro.boot.vbmeta.device_state"))
            o.put("ksuManagerInstalled", isInstalled("me.weishu.kernelsu"))
            o.put("magiskInstalled", isInstalled("com.topjohnwu.magisk"))
            o.put("suBinary", listOf("/system/bin/su", "/system/xbin/su", "/sbin/su")
                .any { File(it).exists() })
            return o.toString()
        }

        private fun prop(name: String): String = try {
            val p = Runtime.getRuntime().exec(arrayOf("getprop", name))
            p.inputStream.bufferedReader().readText().trim().also { p.waitFor() }
        } catch (e: Exception) { "" }

        private fun isInstalled(pkg: String): Boolean = try {
            packageManager.getPackageInfo(pkg, 0); true
        } catch (e: Exception) { false }

        // Fixed read-only root check. No arbitrary commands from JS.
        @JavascriptInterface fun checkRoot() {
            thread {
                val o = JSONObject()
                try {
                    val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id; ls -d /data/adb/ksu 2>/dev/null; ls /data/adb/ksud 2>/dev/null; /data/adb/ksud -V 2>/dev/null"))
                    val out = p.inputStream.bufferedReader().readText()
                    val err = p.errorStream.bufferedReader().readText()
                    val code = p.waitFor()
                    o.put("ok", code == 0 && out.contains("uid=0"))
                    o.put("output", out.trim())
                    o.put("error", err.trim())
                    o.put("ksuDir", out.contains("/data/adb/ksu"))
                } catch (e: Exception) {
                    o.put("ok", false); o.put("output", ""); o.put("error", e.message ?: "su failed")
                    o.put("ksuDir", false)
                }
                js("window.onRootResult && window.onRootResult(${esc(o.toString())})")
            }
        }

        // Fixed read-only module listing (KernelSU/Magisk modules folder).
        @JavascriptInterface fun listModules() {
            thread {
                val o = JSONObject()
                try {
                    val cmd = "for d in /data/adb/modules/*/; do [ -d \"\$d\" ] || continue; " +
                        "n=\$(basename \"\$d\"); t=\$(grep -m1 '^name=' \"\$d/module.prop\" 2>/dev/null | cut -d= -f2-); " +
                        "v=\$(grep -m1 '^version=' \"\$d/module.prop\" 2>/dev/null | cut -d= -f2-); " +
                        "dis=enabled; [ -f \"\$d/disable\" ] && dis=disabled; " +
                        "echo \"\$n|\$t|\$v|\$dis\"; done"
                    val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
                    val out = p.inputStream.bufferedReader().readText()
                    val code = p.waitFor()
                    o.put("ok", code == 0)
                    o.put("output", out.trim())
                } catch (e: Exception) {
                    o.put("ok", false); o.put("output", "")
                }
                js("window.onModulesResult && window.onModulesResult(${esc(o.toString())})")
            }
        }

        @JavascriptInterface fun openUrl(url: String) {
            if (!url.startsWith("https://")) return
            runOnUiThread {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                catch (e: Exception) { Toast.makeText(this@MainActivity, "Browser পাওয়া যায়নি", Toast.LENGTH_SHORT).show() }
            }
        }

        @JavascriptInterface fun copyText(text: String) {
            runOnUiThread {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("cth", text))
                Toast.makeText(this@MainActivity, "কপি হয়েছে", Toast.LENGTH_SHORT).show()
            }
        }

        @JavascriptInterface fun toast(msg: String) =
            runOnUiThread { Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() }

        // Native update check (GitHub Releases of this app's repo).
        @JavascriptInterface fun checkUpdate() {
            thread {
                val o = JSONObject()
                try {
                    val c = URL("https://api.github.com/repos/mehebubhasanshimul/cth-sunstone-kernelsu/releases/latest")
                        .openConnection() as HttpURLConnection
                    c.connectTimeout = 10000; c.readTimeout = 10000
                    c.setRequestProperty("Accept", "application/vnd.github+json")
                    val code = c.responseCode
                    if (code == 200) {
                        val body = c.inputStream.bufferedReader().readText()
                        val j = JSONObject(body)
                        o.put("status", "ok")
                        o.put("tag", j.optString("tag_name"))
                        o.put("url", j.optString("html_url"))
                    } else {
                        o.put("status", if (code == 404) "no-release" else "http-$code")
                    }
                } catch (e: Exception) {
                    o.put("status", "network-error"); o.put("error", e.message ?: "")
                }
                o.put("current", appVersion())
                js("window.onUpdateResult && window.onUpdateResult(${esc(o.toString())})")
            }
        }
    }
}
