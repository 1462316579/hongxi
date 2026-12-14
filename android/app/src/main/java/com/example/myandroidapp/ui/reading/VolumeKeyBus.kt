package com.example.myandroidapp.ui.reading

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object VolumeKeyBus {
    private val _events = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    @Volatile
    var enabled: Boolean = false

    fun emit(keyCode: Int) {
        _events.tryEmit(keyCode)
    }
}
