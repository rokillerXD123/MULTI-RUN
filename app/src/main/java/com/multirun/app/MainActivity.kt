package com.multirun.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.*
import top.niunaijun.blackbox.BlackBoxCore
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private data class Item(val label: String, val pkg: String, val slot: Int, val icon: Drawable?)

    private val io = Executors.newFixedThreadPool(2)
    private val items = ArrayList<Item>()
    private lateinit var adapter: ArrayAdapter<Item>
    private var showClones = false
    private val pickApk = 77

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 48, 24, 24) }
        val title = TextView(this).apply { text = "Multi Run"; textSize = 26f }
        val bar = LinearLayout(this)
        fun btn(t: String, f: () -> Unit) = Button(this).apply {
            text = t; setOnClickListener { f() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        bar.addView(btn("Phone apps") { showClones = false; refresh() })
        bar.addView(btn("My clones") { showClones = true; refresh() })
        bar.addView(btn("Add APK") {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("*/*"), pickApk)
        })
        val list = ListView(this)
        adapter = object : ArrayAdapter<Item>(this, 0, items) {
            override fun getView(i: Int, v: View?, p: ViewGroup): View {
                val it = items[i]
                return TextView(context).apply {
                    text = if (showClones) "${it.label}  (clone ${it.slot + 1})" else it.label
                    textSize = 16f; setPadding(16, 24, 16, 24); compoundDrawablePadding = 24
                    it.icon?.let { d -> d.setBounds(0, 0, 96, 96); setCompoundDrawables(d, null, null, null) }
                }
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ ->
            val it = items[pos]
            if (showClones) launch(it) else chooseSlot(it.pkg, null)
        }
        root.addView(title); root.addView(bar); root.addView(list)
        setContentView(root)
        refresh()
    }

    private fun refresh() {
        items.clear()
        if (showClones) {
            for (slot in 0..2) try {
                BlackBoxCore.get().getInstalledApplications(0, slot).forEach { items.add(it.toItem(slot)) }
            } catch (_: Exception) {}
        } else {
            packageManager.getInstalledApplications(0)
                .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
                .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase() }
                .forEach { items.add(it.toItem(0)) }
        }
        adapter.notifyDataSetChanged()
    }

    private fun ApplicationInfo.toItem(slot: Int): Item {
        val label = try { loadLabel(packageManager).toString() } catch (_: Exception) { packageName }
        val icon = try { loadIcon(packageManager) } catch (_: Exception) { null }
        return Item(label, packageName, slot, icon)
    }

    private fun chooseSlot(pkg: String, apk: File?) {
        AlertDialog.Builder(this).setTitle("Clone into slot")
            .setItems(arrayOf("Slot 1", "Slot 2", "Slot 3")) { _, slot ->
                Toast.makeText(this, "Cloning...", Toast.LENGTH_SHORT).show()
                io.execute {
                    val ok = try {
                        val r = if (apk != null) BlackBoxCore.get().installPackageAsUser(apk, slot)
                                else BlackBoxCore.get().installPackageAsUser(pkg, slot)
                        r?.toString()?.contains("success", true) != false
                    } catch (e: Exception) { e.printStackTrace(); false }
                    runOnUiThread {
                        Toast.makeText(this, if (ok) "Cloned. Open it from My clones" else "Clone failed (not supported)", Toast.LENGTH_LONG).show()
                        if (showClones) refresh()
                    }
                }
            }.show()
    }

    private fun launch(it: Item) {
        try { BlackBoxCore.get().launchApk(it.pkg, it.slot) }
        catch (e: Exception) { Toast.makeText(this, "Cannot launch: ${e.message}", Toast.LENGTH_LONG).show() }
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data ?: return
        if (req != pickApk || res != RESULT_OK) return
        io.execute {
            try {
                val f = File(cacheDir, "import_${System.currentTimeMillis()}.apk")
                contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                val info = packageManager.getPackageArchiveInfo(f.path, 0)
                runOnUiThread { chooseSlot(info?.packageName ?: "", f) }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Could not read APK", Toast.LENGTH_LONG).show() }
            }
        }
    }
}
