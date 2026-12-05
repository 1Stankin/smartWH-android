package com.onestankin.smartWH

import android.app.Application
import com.onestankin.smartWH.di.AppContainer

class SmartWarehouseApplication : Application() {
    val container by lazy { AppContainer() }
}
