package com.vikrammaurya.tube8

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class Tube8Plugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(Tube8Provider())
    }
}
