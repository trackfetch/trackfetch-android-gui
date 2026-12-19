package com.trackfetch.android

import com.chaquo.python.android.PyApplication

/**
 * Starts the embedded Python runtime once per process, then builds the app
 * container that owns the engine, settings, history and the download controller.
 */
class TrackFetchApplication : PyApplication() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.bootstrap()
    }
}
