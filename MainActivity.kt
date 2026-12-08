package in.hindiautocoder.godot

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class MainActivity : ComponentActivity() {
    private var projectUri by mutableStateOf<Uri?>(null)
    private var selectedFile by mutableStateOf<Uri?>(null)
    private var projectLabel by mutableStateOf("कोई Godot प्रोजेक्ट नहीं चुना")
    private var fileLabel by mutableStateOf("अभी कोई .gd फाइल नहीं चुनी")
    private val pickProject = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            projectUri = uri
            projectLabel = DocumentFile.fromTreeUri(this, uri)?.name ?: "Godot प्रोजेक्ट चुना"
            selectedFile = null
            fileLabel = "अब .gd फाइल चुनो"
        }
    }
    private val pickScript = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && uri.toString().endsWith(".gd", true)) {
            selectedFile = uri
            fileLabel = DocumentFile.fromSingleUri(this, uri)?.name ?: "GDScript चुनी"
        } else if (uri != null) {
            fileLabel = "कृपया .gd फाइल चुनो"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppScreen(
            projectLabel, fileLabel,
            onProject = { pickProject.launch(null) },
            onScript = { pickScript.launch(arrayOf("text/*", "application/octet-stream")) },
            onRead = { selectedFile?.let { readUri(it) } ?: "" },
            onWrite = { content -> selectedFile?.let { writeWithBackup(it, content) } ?: "पहले .gd फाइल चुनो" }
        ) }
    }

    private fun readUri(uri: Uri): String = try {
        contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
    } catch (e: Exception) { "फाइल पढ़ने में समस्या: ${e.message}" }

    private fun writeWithBackup(uri: Uri, newText: String): String {
        return try {
            val old = readUri(uri)
            val doc = DocumentFile.fromSingleUri(this, uri) ?: return "चुनी हुई फाइल उपलब्ध नहीं है"
            val parentUri = doc.uri
            // SAF providers do not reliably expose sibling creation from a single-document URI.
            // Safer behavior: require a new target file instead of silently overwriting.
            if (old.isNotBlank()) return "सुरक्षा रोक: मौजूदा फाइल पर सीधे overwrite नहीं किया। पहले File Manager में उसकी कॉपी बनाओ या खाली नई .gd फाइल चुनो।"
            contentResolver.openOutputStream(parentUri, "wt")?.bufferedWriter()?.use { it.write(newText) }
                ?: return "फाइल में लिखने की अनुमति नहीं मिली"
            "नई स्क्रिप्ट चुनी हुई .gd फाइल में सेव हो गई।"
        } catch (e: Exception) { "सेव नहीं हुआ: ${e.message}" }
    }
}

@Composable
private fun AppScreen(
    projectLabel: String, fileLabel: String,
    onProject: () -> Unit, onScript: () -> Unit,
    onRead: () -> String, onWrite: (String) -> String
) {
    var apiKey by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("पहले प्रोजेक्ट और Gemini API key सेट करो।") }
    var pending by remember { mutableStateOf(false) }
    var approved by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    MaterialTheme {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Hindi Godot Auto Coder", style = MaterialTheme.typography.headlineSmall)
            Text("हिंदी में बताओ। AI कोड बनाएगा। तुम्हारी मंजूरी के बिना फाइल नहीं बदलेगी।")
            Button(onClick = onProject, modifier = Modifier.fillMaxWidth()) { Text("1. Godot प्रोजेक्ट फोल्डर चुनो") }
            Text(projectLabel)
            Button(onClick = onScript, modifier = Modifier.fillMaxWidth()) { Text("2. जिस .gd फाइल में लिखना है, उसे चुनो") }
            Text(fileLabel)
            OutlinedTextField(apiKey, { apiKey = it }, label = { Text("Gemini API key") }, modifier = Modifier.fillMaxWidth())
            Text("API key Google AI Studio से बनती है। इसे किसी के साथ साझा मत करना।")
            OutlinedTextField(prompt, { prompt = it }, label = { Text("हिंदी में बताओ कौन-सी स्क्रिप्ट चाहिए") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Button(
                enabled = apiKey.isNotBlank() && prompt.isNotBlank() && !pending,
                onClick = {
                    pending = true; approved = false; status = "AI स्क्रिप्ट बना रहा है…"
                    scope.launch {
                        try { code = withContext(Dispatchers.IO) { generateGdscript(apiKey.trim(), prompt) }; status = "कोड तैयार है। जाँचो; फिर मंजूरी दो।" }
                        catch (e: Exception) { status = "कोड नहीं बन पाया: ${e.message}" }
                        pending = false
                    }
                }, modifier = Modifier.fillMaxWidth()
            ) { Text(if (pending) "बन रहा है…" else "3. AI से स्क्रिप्ट बनवाओ") }
            Text(status)
            if (code.isNotBlank()) {
                OutlinedTextField(code, { code = it }, label = { Text("तैयार GDScript — सेव करने से पहले जाँचो") }, modifier = Modifier.fillMaxWidth(), minLines = 8)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { approved = true; status = "तुमने इस कोड को मंजूरी दी है। अब सेव दबाओ।" }) { Text("मैं मंजूरी देता हूँ") }
                    OutlinedButton(onClick = { approved = false; code = ""; status = "कोड रद्द कर दिया। कोई फाइल नहीं बदली।" }) { Text("रद्द करो") }
                }
                Button(enabled = approved, onClick = { status = onWrite(code); approved = false }, modifier = Modifier.fillMaxWidth()) { Text("4. मंजूर कोड सेव करो") }
            }
            Text("सुरक्षा: यह MVP केवल चुनी हुई .gd फाइल में लिखने की कोशिश करता है। मौजूदा गैर-खाली फाइल overwrite नहीं होगी। Scene/Node में script attach करना अभी शामिल नहीं है।")
        }
    }
}

private fun generateGdscript(apiKey: String, prompt: String): String {
    val instruction = """
तुम Godot 4 के विशेषज्ञ GDScript प्रोग्रामर हो। उपयोगकर्ता हिंदी में निर्देश देता है।
केवल पूरा, वैध GDScript कोड लौटाओ। Markdown fences, व्याख्या या अतिरिक्त पाठ मत दो।
Godot 4 syntax इस्तेमाल करो। आवश्यकता अस्पष्ट हो तो सुरक्षित सरल मान्यताएँ लो।
उपयोगकर्ता का अनुरोध: $prompt
""".trimIndent()
    val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", instruction)))))
        .put("generationConfig", JSONObject().put("temperature", 0.2).put("maxOutputTokens", 4096))
    val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey").openConnection() as HttpURLConnection)
    conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 60000
    conn.setRequestProperty("Content-Type", "application/json"); conn.doOutput = true
    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
    val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
    val response = stream.bufferedReader().use { it.readText() }
    if (conn.responseCode !in 200..299) throw IllegalStateException("Gemini API त्रुटि ${conn.responseCode}: $response")
    val text = JSONObject(response).getJSONArray("candidates").getJSONObject(0)
        .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
    return text.removePrefix("```gdscript").removePrefix("```").removeSuffix("```").trim()
}
