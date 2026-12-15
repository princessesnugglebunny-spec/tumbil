package com.tumbil.app

import android.app.Application

/** Owns the single [AppContainer] for the process. */
class TumbilApplication : Application() {

    /** Lazily built dependency container. */
    val container: AppContainer by lazy { AppContainer(this) }
}
