package com.saklaz.kadran.telefon

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val vm: KadranViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF6EA8F5), secondary = Color(0xFF6EA8F5))) {
                Surface {
                    val durum by vm.durum.collectAsStateWithLifecycle()
                    val ctx = LocalContext.current
                    LaunchedEffect(durum.uyari) {
                        durum.uyari?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show(); vm.uyariKapat() }
                    }
                    val acik = durum.acik
                    if (acik != null) DuzenleyiciEkrani(vm, durum, acik) else ListeEkrani(vm, durum)
                }
            }
        }
        if (savedInstanceState == null) disaridanGelen(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        disaridanGelen(intent)
    }

    /** Saklaz asistanından gelen hazır tasarım: kaydedilir, düzenleyicide açılır, istendiyse saate gönderilir. */
    private fun disaridanGelen(i: Intent?) {
        if (i?.action != DISARIDAN_TASARIM) return
        // Dışarıdan gelen ekler bozuk olabilir; okunamazsa sessizce yok sayılır.
        val (json, gonder) = runCatching {
            i.getStringExtra("tasarim_json") to i.getBooleanExtra("saate_gonder", false)
        }.getOrNull() ?: return
        i.removeExtra("tasarim_json")
        if (json == null || json.length > 200_000) return
        vm.disaridanAl(json, gonder)
    }

    companion object {
        const val DISARIDAN_TASARIM = "com.saklaz.kadran.TASARIM_AL"
    }
}
