package com.saklaz.kadran.telefon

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
    }
}
