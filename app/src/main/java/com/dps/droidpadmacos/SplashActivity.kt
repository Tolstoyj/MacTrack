package com.dps.droidpadmacos

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

/** Retains the launcher component used by existing home-screen shortcuts. */
class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}
