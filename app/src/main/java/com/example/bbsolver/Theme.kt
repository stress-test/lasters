package com.example.bbsolver

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Màu nhấn của giao diện (người dùng chọn trong Cài đặt). */
object Theme {
    val PALETTES: List<Pair<Int, Int>> = listOf(
        0xFF7C5CFF.toInt() to 0xFF6CD4FF.toInt(),   // tím · lam
        0xFFFF7A2F.toInt() to 0xFFFFC857.toInt(),   // cam · vàng
        0xFF22D3A6.toInt() to 0xFF5BE3FF.toInt(),   // ngọc · lam
        0xFFFF4F9A.toInt() to 0xFFFF9A5C.toInt(),   // hồng · cam
        0xFF3B8CFF.toInt() to 0xFF9B7BFF.toInt(),   // xanh dương · tím
        0xFF4CC93A.toInt() to 0xFF2ED6A0.toInt())   // lục · ngọc
    var idx = 0
    var liquidGlass = true
    val accent: Int get() = PALETTES[idx].first
    val accent2: Int get() = PALETTES[idx].second
    fun load(c: Context) { val p = c.getSharedPreferences("ui", 0); idx = p.getInt("accent", 0).coerceIn(0, PALETTES.size - 1); liquidGlass = p.getBoolean("liquid_glass", true) }
    fun setLiquidGlass(c: Context, v: Boolean) { c.getSharedPreferences("ui", 0).edit().putBoolean("liquid_glass", v).apply(); liquidGlass = v }
    fun set(c: Context, i: Int) { c.getSharedPreferences("ui", 0).edit().putInt("accent", i).apply(); idx = i }
    fun animated(c: Context) = c.getSharedPreferences("ui", 0).getBoolean("anim", true)
    fun setAnimated(c: Context, v: Boolean) { c.getSharedPreferences("ui", 0).edit().putBoolean("anim", v).apply() }
}

/** Thống kê lưu trên máy (không bị xóa khi đặt lại cài đặt). */
object Stats {
    class Session(val t: Long, val mode: Int, val turns: Int, val lines: Int, val ms: Long, val reason: String)
    class Totals(val hints: Int, val turns: Int, val lines: Int, val ms: Long, val sessions: Int)

    private fun p(c: Context) = c.getSharedPreferences("stats", 0)

    fun addHint(c: Context) { val s = p(c); s.edit().putInt("hints", s.getInt("hints", 0) + 1).apply() }

    fun addSession(c: Context, s: Session) {
        val sp = p(c)
        val arr = JSONArray(sp.getString("hist", "[]"))
        val out = JSONArray()
        out.put(JSONObject().put("t", s.t).put("m", s.mode).put("n", s.turns).put("l", s.lines).put("d", s.ms).put("r", s.reason))
        for (i in 0 until minOf(arr.length(), 29)) out.put(arr.get(i))
        sp.edit().putString("hist", out.toString())
            .putInt("turns", sp.getInt("turns", 0) + s.turns).putInt("lines", sp.getInt("lines", 0) + s.lines)
            .putLong("ms", sp.getLong("ms", 0L) + s.ms).putInt("sessions", sp.getInt("sessions", 0) + 1).apply()
    }

    fun sessions(c: Context): List<Session> {
        val arr = JSONArray(p(c).getString("hist", "[]"))
        return (0 until arr.length()).map { val o = arr.getJSONObject(it); Session(o.getLong("t"), o.getInt("m"), o.getInt("n"), o.getInt("l"), o.getLong("d"), o.getString("r")) }
    }

    fun totals(c: Context): Totals { val s = p(c); return Totals(s.getInt("hints", 0), s.getInt("turns", 0), s.getInt("lines", 0), s.getLong("ms", 0L), s.getInt("sessions", 0)) }
    fun clear(c: Context) { p(c).edit().clear().apply() }
}
