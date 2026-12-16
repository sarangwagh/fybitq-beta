package com.fybitq.beta

import android.app.Application

class FybitQApp : Application() {

    private val defaultContainer: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppContainer(this)
    }

    val container: AppContainer
        get() = overrideContainer ?: defaultContainer

    override fun onCreate() {
        super.onCreate()
        if (overrideContainer == null) {
            defaultContainer
        }
    }

    companion object {
        @Volatile
        private var overrideContainer: AppContainer? = null

        internal fun setContainerForTest(container: AppContainer) {
            overrideContainer = container
        }

        internal fun resetContainerForTest() {
            overrideContainer = null
        }
    }
}
