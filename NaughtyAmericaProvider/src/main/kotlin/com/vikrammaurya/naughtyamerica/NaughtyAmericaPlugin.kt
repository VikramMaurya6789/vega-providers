package com.vikrammaurya.naughtyamerica

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class NaughtyAmericaPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(NaughtyAmericaProvider())
    }
}
