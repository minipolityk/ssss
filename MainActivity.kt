package pl.antek.asystent

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.webkit.*
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors
import org.json.JSONObject
import org.json.JSONArray

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var modelReady = false
    private var modelName = "Model lokalny"
    private val pickCode = 41

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (4 or 1024 or 4096 or 512) // immersive sticky
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowContentAccess = true
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(), "NativeAI")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    inner class Bridge {
        @JavascriptInterface fun getStatus(): String =
            JSONObject().put("ready", modelReady).put("model", modelName).toString()

        @JavascriptInterface fun pickModel() {
            runOnUiThread {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/octet-stream", "application/x-gguf"))
                }
                startActivityForResult(i, pickCode)
            }
        }

        @JavascriptInterface fun generate(requestId: String, payloadJson: String) {
            if (!modelReady) { callback(requestId, JSONObject().put("error", "Najpierw wczytaj model GGUF.")); return }
            worker.execute {
                try {
                    val payload = JSONObject(payloadJson)
                    val messages = payload.optJSONArray("messages") ?: JSONArray()
                    val prompt = buildString {
                        for (i in 0 until messages.length()) {
                            val m = messages.optJSONObject(i) ?: continue
                            append("<|im_start|>").append(m.optString("role")).append("\n")
                            append(m.optString("content")).append("<|im_end|>\n")
                        }
                        append("<|im_start|>assistant\n")
                    }
                    val result = NativeEngine.generate(prompt, payload.optInt("max_tokens", 900))
                    if (result.startsWith("ERROR:")) callback(requestId, JSONObject().put("error", result.removePrefix("ERROR:").trim()))
                    else callback(requestId, JSONObject().put("text", result).put("model", modelName))
                } catch (e: Exception) { callback(requestId, JSONObject().put("error", e.message ?: "Błąd modelu")) }
            }
        }

        @JavascriptInterface fun cancel() { try { NativeEngine.cancel() } catch (_: Exception) {} }
    }

    private fun callback(id: String, result: JSONObject) {
        runOnUiThread { web.evaluateJavascript("window.onNativeAIResult(${JSONObject.quote(id)}, ${JSONObject.quote(result.toString())})", null) }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickCode || resultCode != Activity.RESULT_OK) return
        val uri: Uri = data?.data ?: return
        Toast.makeText(this, "Kopiuję i ładuję model…", Toast.LENGTH_SHORT).show()
        worker.execute {
            try {
                val target = File(filesDir, "model.gguf")
                contentResolver.openInputStream(uri)!!.use { input -> target.outputStream().use { input.copyTo(it) } }
                val ok = NativeEngine.loadModel(target.absolutePath)
                modelReady = ok
                modelName = if (ok) target.name else "Błąd ładowania"
                val status = JSONObject().put("ready", ok).put("model", modelName)
                    .put("error", if (ok) "" else "Nie udało się załadować modelu. Sprawdź zgodność pliku GGUF.")
                runOnUiThread {
                    web.evaluateJavascript("window.onNativeModelStatus(${JSONObject.quote(status.toString())});", null)
                    Toast.makeText(this, if (ok) "Model gotowy" else "Nie udało się załadować modelu", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Błąd: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
