package app.privatecycle.data

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDate

/** JSON (de)serialization, shared by local storage and backups. */
object Codec {
    private const val VERSION = 1
    private const val APP_ID = "app.privatecycle"

    fun encode(entries: Collection<DayEntry>): String {
        val array = JSONArray()
        entries.sortedBy { it.date }.forEach { e ->
            array.put(
                JSONObject()
                    .put("date", e.date.toString())
                    .put("flow", e.flow.name)
                    .put("symptoms", JSONArray(e.symptoms.sorted()))
                    .put("moods", JSONArray(e.moods.sorted()))
                    .put("note", e.note)
            )
        }
        return JSONObject()
            .put("app", APP_ID)
            .put("version", VERSION)
            .put("entries", array)
            .toString()
    }

    fun decode(json: String): List<DayEntry> {
        val root = JSONObject(json)
        val array = root.getJSONArray("entries")
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            DayEntry(
                date = LocalDate.parse(o.getString("date")),
                flow = runCatching { FlowLevel.valueOf(o.optString("flow")) }.getOrDefault(FlowLevel.NONE),
                symptoms = o.optJSONArray("symptoms").toStringSet(),
                moods = o.optJSONArray("moods").toStringSet(),
                note = o.optString("note", ""),
            )
        }.filterNot { it.isEmpty }
    }

    private fun JSONArray?.toStringSet(): Set<String> =
        if (this == null) emptySet() else (0 until length()).map { getString(it) }.toSet()
}

/**
 * Stores everything in one file inside the app's private storage
 * (/data/data/app.privatecycle/files). Other apps cannot read it, and Android's
 * file-based encryption protects it at rest while the phone is locked.
 * AtomicFile ensures a crash mid-write can never leave a half-written file.
 */
class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "cycle_data.json"))

    fun load(): List<DayEntry> = try {
        Codec.decode(file.readFully().toString(Charsets.UTF_8))
    } catch (e: FileNotFoundException) {
        emptyList()
    }

    fun save(entries: Collection<DayEntry>) {
        val out = file.startWrite()
        try {
            out.write(Codec.encode(entries).toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }
}
