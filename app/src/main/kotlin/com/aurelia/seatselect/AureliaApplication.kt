package com.aurelia.seatselect

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Hilt's root: generates the app-wide (singleton) component from every @InstallIn module. */
@HiltAndroidApp
class AureliaApplication : Application()
