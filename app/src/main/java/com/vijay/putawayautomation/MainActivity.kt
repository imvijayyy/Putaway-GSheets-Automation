package com.vijay.putawayautomation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var sheetUrl: EditText
    private lateinit var delayMs: EditText
    private lateinit var status: TextView
    private var steps: List<PutawayStep> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 24, 24, 24) }
        root.addView(TextView(this).apply { text = "Putaway GSheets Automation"; textSize = 23f })
        root.addView(TextView(this).apply { text = "Google Sheets tab: Row by Row • Column A • starts at A1 (no header)"; textSize = 14f })
        sheetUrl = EditText(this).apply {
            setSingleLine(true); hint = "Paste Google Sheets link"
            setText("https://docs.google.com/spreadsheets/d/1Bi2nnw9UNqLg2fEgIQZF__p5dxW1oa88HaRmerxMotQ/edit?gid=1621067350#gid=1621067350")
        }
        root.addView(sheetUrl)
        root.addView(Button(this).apply { text = "1. SYNC GOOGLE SHEET"; setOnClickListener { syncSheet() } })
        delayMs = EditText(this).apply { hint = "Delay after each Enter (milliseconds)"; setText("2000"); inputType = 2 }
        root.addView(delayMs)
        root.addView(Button(this).apply { text = "2. ENABLE ACCESSIBILITY"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        root.addView(Button(this).apply {
            text = "3. START PUTAWAY AUTOMATION"
            setOnClickListener {
                if (steps.isEmpty()) { status.text = "Sync the Google Sheet first."; return@setOnClickListener }
                val delay = delayMs.text.toString().toLongOrNull()?.coerceIn(1000L, 10000L) ?: 2000L
                PutawayAccessibilityService.begin(steps, delay)
                status.text = "Automation queued: ${steps.count { it.kind == StepKind.ENTER }} entries and ${steps.count { it.kind == StepKind.CLOSE }} Close Putaway actions. Switch to Unicommerce."
            }
        })
        root.addView(Button(this).apply { text = "PAUSE / RESUME"; setOnClickListener { PutawayAccessibilityService.togglePause(); status.text = "Pause/resume requested." } })
        root.addView(Button(this).apply { text = "STOP"; setOnClickListener { PutawayAccessibilityService.stopRun(); status.text = "Automation stopped." } })
        status = TextView(this).apply { text = "Not synced yet."; textSize = 16f }
        root.addView(status)
        root.addView(TextView(this).apply {
            text = "Workflow: PT code → bin → each barcode URL → same bin again → tap CLOSE PUTAWAY → next PT. Test with one PT first. Keep Unicommerce open and logged in."
            textSize = 13f
        })
        root.addView(TextView(this).apply {
            text = "Safety: the service stops if it cannot find the expected input field or Close Putaway control. It cannot guarantee server-side scan acceptance from a text-entry action alone; verify the first PT manually before running a full batch."
            textSize = 12f
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun syncSheet() {
        val raw = sheetUrl.text.toString().trim()
        val id = Regex("/spreadsheets/d/([A-Za-z0-9_-]+)").find(raw)?.groupValues?.get(1)
        val gid = Regex("[?&#]gid=([0-9]+)").find(raw)?.groupValues?.get(1) ?: "0"
        if (id == null) { status.text = "Invalid Google Sheets URL."; return }
        status.text = "Connecting to Google Sheets…"
        thread {
            try {
                val connection = URL("https://docs.google.com/spreadsheets/d/$id/export?format=csv&gid=$gid").openConnection() as HttpURLConnection
                connection.connectTimeout = 15000; connection.readTimeout = 20000
                connection.setRequestProperty("User-Agent", "PutawayGSheetsAutomation/1.0")
                val code = connection.responseCode
                if (code != 200) throw Exception("HTTP $code. Confirm Anyone with the link – Viewer and correct tab.")
                val csv = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { it.readText() }
                connection.disconnect()
                val columnA = parseCsvFirstColumn(csv).map { it.trim().removePrefix("\uFEFF") }
                val parsed = PutawayParser.parse(columnA)
                runOnUiThread {
                    steps = parsed
                    val ptCount = parsed.count { it.kind == StepKind.ENTER && it.value.matches(Regex("(?i)^PT\\w+$")) }
                    val barcodeCount = parsed.count { it.kind == StepKind.ENTER && it.value.contains(".in/", true) || it.value.startsWith("http", true) }
                    status.text = "Sheet synced. PT tasks: $ptCount • Barcode URLs: $barcodeCount • Total actions: ${parsed.size}. Starts at A1; no header skipped."
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Sync/format error: ${e.message}" }
            }
        }
    }

    private fun parseCsvFirstColumn(csv: String): List<String> {
        val result = mutableListOf<String>(); val field = StringBuilder(); var quoted = false; var firstColumn = true; var firstValue = ""; var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            when {
                ch == '"' && quoted && i + 1 < csv.length && csv[i + 1] == '"' -> { field.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> { if (firstColumn) firstValue = field.toString(); firstColumn = false; field.setLength(0) }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (firstColumn) firstValue = field.toString()
                    result.add(firstValue); field.setLength(0); firstValue = ""; firstColumn = true
                    if (ch == '\r' && i + 1 < csv.length && csv[i + 1] == '\n') i++
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || firstValue.isNotEmpty()) result.add(if (firstColumn) field.toString() else firstValue)
        return result
    }
}
