package com.vikrammaurya.xvideos

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class XVideosPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(XVideosProvider())
    }
}
