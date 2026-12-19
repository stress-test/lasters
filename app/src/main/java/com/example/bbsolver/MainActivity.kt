package com.example.bbsolver

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var aurora: AuroraView
    private lateinit var holder: FrameLayout
    private lateinit var tabs: Segmented
    private lateinit var tabLp: FrameLayout.LayoutParams
    private var cur = 0
    private var insetTop = 0
    private var insetBottom = 0
    private val cfgP get() = getSharedPreferences("cfg", 0)
    private fun isRunning() = cfgP.getBoolean("running", false)
    private fun a11yOn() = GestureService.instance != null
    private fun mode() = cfgP.getFloat("mode", 0f).toInt().coerceIn(0, 2)
    private val dim = Gl.white(150)
    private val okC = 0xFF34D399.toInt()
    private val badC = 0xFFFFB4B4.toInt()

    @Suppress("DEPRECATION")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Cfg.migrate(this); Theme.load(this)
        window.statusBarColor = 0xFF0B1220.toInt(); window.navigationBarColor = 0xFF0B1220.toInt()
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        else window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        aurora = AuroraView(this).apply { animated = false }
        holder = FrameLayout(this)
        tabs = Segmented(this, listOf("⌂\nTổng quan", "▤\nLịch sử", "⚙\nCài đặt"), 0, true) { showTab(it) }
        tabLp = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dpi(22), 0, dpi(22), dpi(16)) }
        root = FrameLayout(this).apply {
            addView(aurora, FrameLayout.LayoutParams(-1, -1))
            addView(holder, FrameLayout.LayoutParams(-1, -1))
            addView(tabs, tabLp)
            setOnApplyWindowInsetsListener { _, ins -> insetTop = ins.systemWindowInsetTop; insetBottom = ins.systemWindowInsetBottom; applyInsets(); ins }
        }
        setContentView(root)
        showTab(0, false)
    }

    override fun onResume() { super.onResume(); showTab(cur, false) }

    private fun applyInsets() {
        tabLp.bottomMargin = dpi(16) + insetBottom; tabs.layoutParams = tabLp
        (holder.getChildAt(0) as? ScrollView)?.let { applyPad(it) }
    }

    private fun applyPad(p: ScrollView) { p.setPadding(dpi(20), insetTop + dpi(18), dpi(20), insetBottom + dpi(128)); p.clipToPadding = false }

    private fun showTab(i: Int, animate: Boolean = true) {
        cur = i
        val page = when (i) { 0 -> homePage(); 1 -> statsPage(); else -> settingsPage() }
        holder.removeAllViews(); holder.addView(page, FrameLayout.LayoutParams(-1, -1)); applyPad(page)
        if (animate) { page.alpha = 0f; page.translationY = dp(18f); page.animate().alpha(1f).translationY(0f).setDuration(340).start() }
    }

    // ---------- khối dựng chung ----------
    private fun col(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun scroll(c: LinearLayout) = ScrollView(this).apply { isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; addView(c, FrameLayout.LayoutParams(-1, -2)) }
    private fun card(radius: Float = 24f, pad: Int = 18): LinearLayout = col().apply {
        background = if (Theme.liquidGlass) GlassDrawable(dp(radius), base = 0xA91A2940.toInt()) else GradientDrawable().apply { setColor(0xFF151F32.toInt()); cornerRadius = dp(radius); setStroke(dpi(1), 0xFF26364D.toInt()) }
        elevation = if (Theme.liquidGlass) dp(8f) else dp(3f)
        setPadding(dpi(pad), dpi(pad), dpi(pad), dpi(pad))
    }
    private fun head(t: String): View = tv(t.uppercase(), 12f, Theme.accent2, true).apply { letterSpacing = 0.12f }
    private fun section(title: String, vararg rows: View): LinearLayout { val c = card(); c.add(head(title)); rows.forEach { c.add(it, 10) }; return c }

    private fun pair(a: View, b: View): LinearLayout = row().apply {
        addView(a, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dpi(7) })
        addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dpi(7) })
    }

    private fun tile(label: String, value: String, onClick: () -> Unit): View {
        val t = card(20f, 16)
        t.add(tv(label, 12f, dim)); t.add(tv(value, 20f, Color.WHITE, true), 6)
        t.pressable(); t.setOnClickListener { onClick() }
        return t
    }

    private fun bigTile(label: String, value: String): View {
        val t = card(20f, 18)
        t.add(tv(value, 28f, Color.WHITE, true)); t.add(tv(label, 12.5f, dim), 6)
        return t
    }

    private fun statusRow(label: String, ok: Boolean, okText: String, badText: String, onClick: (() -> Unit)?): View {
        val r = row().apply { setPadding(0, dpi(4), 0, dpi(4)) }
        val dot = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (ok) okC else 0xFFFF6B6B.toInt()) } }
        r.addView(dot, LinearLayout.LayoutParams(dpi(10), dpi(10)).apply { rightMargin = dpi(12) })
        r.addView(tv(label, 15f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(tv(if (ok) okText else badText, 12.5f, if (ok) okC else badC, true))
        if (onClick != null && !ok) r.setOnClickListener { onClick() }
        return r
    }

    private fun step(n: Int, s: String): View = row().apply {
        val badge = tv("$n", 13f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = if (Theme.liquidGlass) GlassDrawable(-1f, tint = Theme.accent, base = 0xB92B3D5B.toInt()) else GradientDrawable().apply { setColor(Theme.accent); shape = GradientDrawable.OVAL } }
        addView(badge, LinearLayout.LayoutParams(dpi(28), dpi(28)).apply { rightMargin = dpi(12) })
        addView(tv(s, 14f, Gl.white(215)), LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun toggleRow(label: String, desc: String, on: Boolean, onChange: (Boolean) -> Unit): View {
        val r = row()
        val t = col(); t.add(tv(label, 15f, Color.WHITE)); if (desc.isNotEmpty()) t.add(tv(desc, 12f, Gl.white(135)), 2)
        r.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dpi(12) })
        r.addView(GlassToggle(this, on, onChange))
        return r
    }

    private fun sliderRow(label: String, key: String, min: Float, max: Float, fmt: (Float) -> String): View {
        val c = col()
        val v0 = cfgP.getFloat(key, Cfg.DEF[key]!!)
        val value = tv(fmt(v0), 14f, Theme.accent2, true)
        val h = row(); h.addView(tv(label, 15f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f)); h.addView(value)
        c.add(h)
        c.add(GlassSlider(this, min, max, v0) { x -> cfgP.edit().putFloat(key, x).apply(); value.text = fmt(x) }, 2)
        return c
    }

    private fun swatchRow(): View {
        val r = row()
        Theme.PALETTES.forEachIndexed { i, pal ->
            val d = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(pal.first, pal.second)).apply { shape = GradientDrawable.OVAL; if (i == Theme.idx) setStroke(dpi(3), Color.WHITE) }
            val v = View(this).apply { background = d; pressable(); setOnClickListener { Theme.set(this@MainActivity, i); recreate() } }
            r.addView(v, LinearLayout.LayoutParams(dpi(38), dpi(38)).apply { rightMargin = dpi(12) })
        }
        return r
    }

    // ---------- Trang chủ ----------
    private fun homePage(): ScrollView {
        val c = col()
        val brand = row()
        val mark = tv("BB", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Theme.accent, Theme.accent2)).apply { cornerRadius = dp(13f) }
        }
        brand.addView(mark, LinearLayout.LayoutParams(dpi(42), dpi(42)).apply { rightMargin = dpi(12) })
        val brandText = col()
        brandText.add(tv("BLOCK BLAST", 11f, Theme.accent2, true).apply { letterSpacing = 0.16f })
        brandText.add(tv("SOLVER", 25f, Color.WHITE, true), 2)
        brand.addView(brandText)
        c.add(brand)
        c.add(tv("Trợ lý chiến thuật thông minh", 14f, dim), 8)
        c.add(tv("TRỢ LÝ CHIẾN THUẬT · BLOCK BLAST", 11f, Theme.accent2, true), 6)
        c.add(tv("Phân tích bàn chơi và tìm nước đi tối ưu", 14f, dim), 3)

        val hero = card(28f, 20).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF202B49.toInt(), 0xFF17243A.toInt(), 0xFF151F32.toInt())).apply {
                cornerRadius = dp(28f); setStroke(dpi(1), 0xFF39496A.toInt())
            }
        }
        val power = PowerButton(this).apply { running = isRunning(); setOnClickListener { toggle() } }
        hero.add(power, 0, -2, -2)
        hero.add(tv(if (isRunning()) "ĐANG HOẠT ĐỘNG" else "SẴN SÀNG KHỞI ĐỘNG", 12f, if (isRunning()) okC else Theme.accent2, true).apply { gravity = Gravity.CENTER; letterSpacing = 0.10f }, 8)
        hero.add(tv(if (isRunning()) "Mở game rồi bấm ▶ GIẢI trên thanh nổi" else "Chạm nút nguồn để bắt đầu quét màn hình", 13f, dim).apply { gravity = Gravity.CENTER }, 4)
        val caps = listOf("Chỉ hiện gợi ý nước đi, bạn tự kéo.", "Tự kéo 3 mảnh của một lượt rồi dừng.", "Tự chơi liên tục đến khi bạn dừng hoặc hết nước.")
        val cap = tv(caps[mode()], 12.5f, Gl.white(140)).apply { gravity = Gravity.CENTER }
        val seg = Segmented(this, listOf("💡 Gợi ý", "① 1 lượt", "∞ Liên tục"), mode()) { i -> cfgP.edit().putFloat("mode", i.toFloat()).apply(); cap.text = caps[i] }
        hero.add(seg, 18); hero.add(cap, 8)
        c.add(hero, 20)

        val st = card(22f, 18)
        st.add(head("Trạng thái"))
        st.add(statusRow("Hiển thị trên ứng dụng khác", Settings.canDrawOverlays(this), "Đã bật", "Chạm để bật") { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }, 8)
        st.add(statusRow("Dịch vụ Tự chơi (Trợ năng)", a11yOn(), "Đã bật", "Chạm để bật") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, 4)
        st.add(statusRow("Quét màn hình", isRunning(), "Đang chạy", "Chưa chạy", null), 4)
        c.add(st, 16)

        val speed = cfgP.getFloat("speed", Cfg.DEF["speed"]!!)
        c.add(pair(
            tile("AI suy nghĩ", "%.0f giây".format(cfgP.getFloat("think", Cfg.DEF["think"]!!))) { tabs.select(2, true) },
            tile("Tốc độ kéo", if (speed < 0.34f) "Nhanh" else if (speed < 0.67f) "Vừa" else "Chậm") { tabs.select(2, true) }), 16)
        c.add(pair(
            tile("Kiểm tra", if (cfgP.getFloat("confirm", 1f) >= 0.5f) "Bật" else "Tắt") { tabs.select(2, true) },
            tile("Dò bảng", if (cfgP.getFloat("auto", 1f) >= 0.5f) "Tự động" else "Thủ công") { tabs.select(2, true) }), 14)

        val g = card(22f, 18)
        g.add(head("Bắt đầu nhanh"))
        listOf("Chạm nút nguồn, cho phép quay màn hình.", "Mở Block Blast, bấm ▶ GIẢI trên thanh nổi.",
            "Kiểm tra khung xanh lá và khối màu trùng với game, sửa nếu lệch, rồi bấm GIẢI.",
            "AI tính xong sẽ hiện đủ 3 nước đi. Muốn app tự kéo: chọn chế độ ① hoặc ∞.").forEachIndexed { i, s -> g.add(step(i + 1, s), if (i == 0) 12 else 10) }
        c.add(g, 16)
        c.add(section("Tiện ích", glassButton("Hướng dẫn sử dụng", true) { showGuide() }, glassButton("Chia sẻ báo cáo thống kê") { shareStats() }), 16)
        return scroll(c)
    }

    // ---------- Thống kê ----------
    private fun statsPage(): ScrollView {
        val c = col(); val t = Stats.totals(this)
        c.add(tv("Thống kê", 30f, Color.WHITE, true)); c.add(tv("Kết quả các lần giải và tự chơi", 14f, dim), 4)
        val mins = t.ms / 60000
        c.add(pair(bigTile("Lần giải", "${t.hints}"), bigTile("Lượt tự chơi", "${t.turns}")), 20)
        c.add(pair(bigTile("Đường đã xóa", "${t.lines}"), bigTile("Thời gian chơi", if (mins >= 60) "${mins / 60}g ${mins % 60}p" else "$mins phút")), 14)
        c.add(head("PLAY HISTORY"), 28)
        val ss = Stats.sessions(this)
        if (ss.isEmpty()) {
            val e = card()
            e.add(tv("Chưa có phiên tự chơi nào", 15f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
            e.add(tv("Chọn chế độ ① hoặc ∞ ở Trang chủ để bắt đầu.", 13f, dim).apply { gravity = Gravity.CENTER }, 6)
            c.add(e, 10)
        } else ss.forEach { c.add(sessionCard(it), 10) }
        c.add(glassButton("Chia sẻ báo cáo", true) { shareStats() }, 12)
        if (t.sessions > 0 || t.hints > 0) c.add(glassButton("Xóa thống kê") { AlertDialog.Builder(this).setTitle("Xóa dữ liệu thống kê?").setMessage("Thao tác này không thể hoàn tác.").setNegativeButton("Hủy", null).setPositiveButton("Xóa") { _, _ -> Stats.clear(this); showTab(1, false) }.show() }, 12)
        return scroll(c)
    }

    private fun sessionCard(s: Stats.Session): View {
        val k = card(24f, 16)
        val top = row()
        top.addView(tv(SimpleDateFormat("dd/MM · HH:mm", Locale.getDefault()).format(Date(s.t)), 14f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(tv("${if (s.mode == 2) "∞" else "①"} · ${s.turns} lượt · ${s.lines} đường", 13f, Theme.accent2, true))
        k.add(top)
        val sec = s.ms / 1000
        k.add(tv("${s.reason} · %d:%02d".format(sec / 60, sec % 60), 12.5f, dim), 6)
        return k
    }

    // ---------- Cài đặt ----------
    private fun settingsPage(): ScrollView {
        val c = col()
        c.add(tv("Cài đặt", 30f, Color.WHITE, true)); c.add(tv("Tùy chỉnh nhận diện, AI và tự chơi", 14f, dim), 4)
        c.add(section("Giao diện",
            toggleRow("Liquid Glass", "Kính trong mờ, viền phản chiếu và highlight kiểu iOS", Theme.liquidGlass) { Theme.setLiquidGlass(this, it); recreate() },
            swatchRow(),
            toggleRow("Nền chuyển động", "Hiệu ứng nền chuyển động nhẹ", Theme.animated(this)) { Theme.setAnimated(this, it); aurora.animated = it }), 20)
        c.add(section("Nhận diện",
            toggleRow("Tự dò vị trí bảng", "Tắt nếu bạn đã căn chỉnh tay (nút ⌖)", cfgP.getFloat("auto", 1f) >= 0.5f) { cfgP.edit().putFloat("auto", if (it) 1f else 0f).apply() },
            toggleRow("Kiểm tra trước khi giải", "Hiện nhận diện ngay trên game để bạn xác nhận", cfgP.getFloat("confirm", 1f) >= 0.5f) { cfgP.edit().putFloat("confirm", if (it) 1f else 0f).apply() },
            sliderRow("Độ nhạy nhận khối", "bias", -0.2f, 0.2f) { "%+.2f".format(it) },
            sliderRow("Tỉ lệ ô khay / ô bảng", "ts", 0.4f, 0.95f) { "%.2f".format(it) }), 16)
        c.add(section("AI giải",
            sliderRow("Thời gian suy nghĩ", "think", 1f, 8f) { "%.1f giây".format(it) },
            tv("Càng lâu, AI càng nhìn xa và chọn nước an toàn hơn.", 12.5f, Gl.white(130)),
            toggleRow("Giữ chuỗi (combo streak)", "Ưu tiên cách đặt mà nước nào cũng xóa được đường", cfgP.getFloat("streak", 1f) >= 0.5f) { cfgP.edit().putFloat("streak", if (it) 1f else 0f).apply() },
            sliderRow("Số nước được phép không xóa", "gapMax", 0f, 3f) { if (it < 1f) "0 · mỗi nước phải xóa" else "${it.toInt()} nước" },
            tv("Luật chuỗi khác nhau giữa các bản game: có bản đứt chuỗi sau 1 nước không xóa, có bản cho tối đa 3 nước. Chỉnh theo game của bạn.", 12.5f, Gl.white(130))), 16)
        val offR = cfgP.getFloat("offR", 0f); val offC = cfgP.getFloat("offC", 0f)
        c.add(section("Tự động chơi",
            tv(if (a11yOn()) "Dịch vụ Trợ năng đang bật ✓" else "Cần bật dịch vụ Trợ năng “BB Solver – tự chơi”", 13.5f, if (a11yOn()) okC else badC, true),
            glassButton("Mở cài đặt Trợ năng") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            sliderRow("Tốc độ kéo", "speed", 0f, 1f) { if (it < 0.34f) "Nhanh" else if (it < 0.67f) "Vừa" else "Chậm" },
            sliderRow("Số lượt tối đa", "maxTurns", 0f, 100f) { if (it < 0.5f) "Không giới hạn" else "%.0f lượt".format(it) },
            toggleRow("Lắc ngẫu nhiên", "Thêm độ lệch nhỏ cho giống người", cfgP.getFloat("jitter", 1f) >= 0.5f) { cfgP.edit().putFloat("jitter", if (it) 1f else 0f).apply() },
            tv("Độ lệch kéo đã học: hàng %+.1f · cột %+.1f".format(offR, offC), 12.5f, dim),
            glassButton("Đặt lại độ lệch kéo") { cfgP.edit().remove("offR").remove("offC").apply(); showTab(2, false) }), 16)
        c.add(section("Dữ liệu",
            glassButton("Đặt lại toàn bộ cài đặt") { AlertDialog.Builder(this).setTitle("Khôi phục mặc định?").setMessage("Các tùy chỉnh nhận diện và AI sẽ trở về ban đầu.").setNegativeButton("Hủy", null).setPositiveButton("Khôi phục") { _, _ -> Cfg.reset(this); recreate() }.show() },
            glassButton("Xóa thống kê") { Stats.clear(this); Toast.makeText(this, "Đã xóa thống kê", Toast.LENGTH_SHORT).show() }), 16)
        c.add(section("Giới thiệu",
            tv("Block Blast Solver · 3.0", 15f, Color.WHITE, true),
            tv("Giải bằng beam search kết hợp AI mô phỏng nhiều lượt. Tự chơi qua dịch vụ Trợ năng; có thể vi phạm điều khoản của game, hãy cân nhắc khi dùng với tài khoản quan trọng.", 12.5f, dim)), 16)
        return scroll(c)
    }

    private fun showGuide() {
        AlertDialog.Builder(this).setTitle("Bắt đầu trong 4 bước")
            .setMessage("1. Bật quyền Hiển thị trên ứng dụng khác.\n\n2. Chạm nút khởi động và cấp quyền ghi màn hình.\n\n3. Mở Block Blast, nhấn nút GIẢI trên thanh công cụ nổi.\n\n4. Kiểm tra khung nhận diện. Nếu chưa chính xác, chỉnh lại ô/mảnh rồi mới xác nhận.\n\nChế độ Gợi ý chỉ đưa ra nước đi; chế độ 1 lượt hoặc Liên tục có thể tự kéo bằng Trợ năng.")
            .setPositiveButton("Đã hiểu", null)
            .setNeutralButton("Mở cài đặt quyền") { _, _ -> startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
            .show()
    }

    private fun shareStats() {
        val t = Stats.totals(this)
        val mins = t.ms / 60000
        val report = "BLOCK BLAST SOLVER · BÁO CÁO\n" + "Số lần giải: ${t.hints}\nLượt tự chơi: ${t.turns}\nĐường đã xóa: ${t.lines}\n" + "Thời gian: ${if (mins >= 60) "${mins / 60} giờ ${mins % 60} phút" else "$mins phút"}\nSố phiên: ${t.sessions}\n\nĐược tạo từ Block Blast Solver."
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "Báo cáo Block Blast Solver"); putExtra(Intent.EXTRA_TEXT, report) }
        startActivity(Intent.createChooser(send, "Chia sẻ báo cáo"))
    }
    // ---------- Dịch vụ quét ----------
    private fun toggle() {
        if (isRunning()) {
            stopService(Intent(this, CaptureService::class.java)); cfgP.edit().putBoolean("running", false).apply(); showTab(cur, false); return
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Toast.makeText(this, "Bật quyền rồi quay lại chạm nút nguồn", Toast.LENGTH_LONG).show(); return
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        startActivityForResult((getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).createScreenCaptureIntent(), 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 1 && res == RESULT_OK && data != null) {
            startForegroundService(Intent(this, CaptureService::class.java).putExtra("code", res).putExtra("data", data))
            moveTaskToBack(true)
        }
    }
}
