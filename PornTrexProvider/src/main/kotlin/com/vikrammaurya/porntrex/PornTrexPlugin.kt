package com.vikrammaurya.porntrex

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class PornTrexPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(PornTrexProvider())
    }
}
