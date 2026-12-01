package com.venky.connectx

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.ContactsContract
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject

val FIELDS = listOf("name", "college", "course", "phone", "email", "linkedin", "github", "portfolio")
val LABELS = mapOf(
    "name" to "Name", "college" to "College", "course" to "Course", "phone" to "Phone",
    "email" to "Email", "linkedin" to "LinkedIn", "github" to "GitHub", "portfolio" to "Portfolio"
)

data class Profile(
    val name: String = "", val college: String = "", val course: String = "",
    val phone: String = "", val email: String = "", val linkedin: String = "",
    val github: String = "", val portfolio: String = "", val savedAt: Long = 0L
) {
    fun get(key: String): String = when (key) {
        "name" -> name; "college" -> college; "course" -> course; "phone" -> phone
        "email" -> email; "linkedin" -> linkedin; "github" -> github; else -> portfolio
    }

    fun with(key: String, v: String): Profile = when (key) {
        "name" -> copy(name = v); "college" -> copy(college = v); "course" -> copy(course = v)
        "phone" -> copy(phone = v); "email" -> copy(email = v); "linkedin" -> copy(linkedin = v)
        "github" -> copy(github = v); else -> copy(portfolio = v)
    }

    /** Only the chosen, non-blank fields are serialized. */
    fun toJson(fields: Set<String> = FIELDS.toSet()): JSONObject = JSONObject().apply {
        FIELDS.filter { it in fields && get(it).isNotBlank() }.forEach { put(it, get(it)) }
        put("savedAt", savedAt)
    }

    fun toVCard(includePhone: Boolean): String = buildString {
        appendLine("BEGIN:VCARD"); appendLine("VERSION:3.0")
        appendLine("FN:$name")
        if (college.isNotBlank()) appendLine("ORG:$college")
        if (course.isNotBlank()) appendLine("TITLE:$course")
        if (includePhone && phone.isNotBlank()) appendLine("TEL:$phone")
        if (email.isNotBlank()) appendLine("EMAIL:$email")
        if (portfolio.isNotBlank()) appendLine("URL:$portfolio")
        if (linkedin.isNotBlank()) appendLine("X-LINKEDIN:$linkedin")
        if (github.isNotBlank()) appendLine("X-GITHUB:$github")
        append("END:VCARD")
    }

    companion object {
        fun fromJson(o: JSONObject): Profile = Profile(
            o.optString("name"), o.optString("college"), o.optString("course"), o.optString("phone"),
            o.optString("email"), o.optString("linkedin"), o.optString("github"),
            o.optString("portfolio"), o.optLong("savedAt")
        )

        fun fromVCard(text: String): Profile? {
            if (!text.startsWith("BEGIN:VCARD")) return null
            var p = Profile()
            text.lines().forEach { line ->
                val i = line.indexOf(':'); if (i < 0) return@forEach
                val key = line.substring(0, i).substringBefore(';').uppercase()
                val v = line.substring(i + 1).trim()
                p = when (key) {
                    "FN" -> p.copy(name = v); "ORG" -> p.copy(college = v); "TITLE" -> p.copy(course = v)
                    "TEL" -> p.copy(phone = v); "EMAIL" -> p.copy(email = v); "URL" -> p.copy(portfolio = v)
                    "X-LINKEDIN" -> p.copy(linkedin = v); "X-GITHUB" -> p.copy(github = v); else -> p
                }
            }
            return if (p.name.isBlank()) null else p
        }
    }
}

/** Simple on-device storage (no cloud, no internet). */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("connectx", Context.MODE_PRIVATE)

    fun loadProfile(): Profile =
        sp.getString("profile", null)?.let { runCatching { Profile.fromJson(JSONObject(it)) }.getOrNull() } ?: Profile()

    fun saveProfile(p: Profile) = sp.edit().putString("profile", p.toJson().toString()).apply()

    fun loadConnections(): List<Profile> {
        val arr = runCatching { JSONArray(sp.getString("connections", "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).map { Profile.fromJson(arr.getJSONObject(it)) }.sortedByDescending { it.savedAt }
    }

    private fun saveConnections(list: List<Profile>) {
        val arr = JSONArray(); list.forEach { arr.put(it.toJson()) }
        sp.edit().putString("connections", arr.toString()).apply()
    }

    fun addConnection(p: Profile) = saveConnections(loadConnections() + p)
    fun deleteConnection(savedAt: Long) = saveConnections(loadConnections().filter { it.savedAt != savedAt })
}

fun qrBitmap(text: String, size: Int = 720): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val px = IntArray(size * size) { if (m[it % size, it / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
}

/** Opens the system "add contact" screen, so the user confirms the save. No permission needed. */
fun saveToPhoneContacts(ctx: Context, p: Profile) {
    val notes = listOf("LinkedIn" to p.linkedin, "GitHub" to p.github, "Portfolio" to p.portfolio)
        .filter { it.second.isNotBlank() }.joinToString("\n") { "${it.first}: ${it.second}" }
    val i = Intent(Intent.ACTION_INSERT).apply {
        type = ContactsContract.Contacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.NAME, p.name)
        putExtra(ContactsContract.Intents.Insert.PHONE, p.phone)
        putExtra(ContactsContract.Intents.Insert.EMAIL, p.email)
        putExtra(ContactsContract.Intents.Insert.COMPANY, p.college)
        putExtra(ContactsContract.Intents.Insert.JOB_TITLE, p.course)
        putExtra(ContactsContract.Intents.Insert.NOTES, notes)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ctx.startActivity(i)
}
