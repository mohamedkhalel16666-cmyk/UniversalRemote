package com.universalremote.global.core.ir

import android.content.Context
import android.hardware.ConsumerIrManager

sealed interface IrTransmitResult {
    data object Success : IrTransmitResult
    data object NoIrHardware : IrTransmitResult
    data class UnsupportedFrequency(val requestedHz: Int) : IrTransmitResult
    data class Failure(val reason: String, val cause: Throwable? = null) : IrTransmitResult
}

interface IrTransmitter {
    fun hasIrEmitter(): Boolean
    fun getSupportedFrequencyRanges(): List<IntRange>
    fun transmit(signal: IrSignal): IrTransmitResult
}

class AndroidConsumerIrTransmitter(context: Context) : IrTransmitter {
    private val irManager: ConsumerIrManager? =
        context.applicationContext.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    override fun hasIrEmitter(): Boolean = irManager?.hasIrEmitter() == true

    override fun getSupportedFrequencyRanges(): List<IntRange> {
        val manager = irManager ?: return emptyList()
        if (!manager.hasIrEmitter()) return emptyList()
        return runCatching {
            manager.carrierFrequencies?.map { it.minFrequency..it.maxFrequency }.orEmpty()
        }.getOrDefault(emptyList())
    }

    override fun transmit(signal: IrSignal): IrTransmitResult {
        val manager = irManager ?: return IrTransmitResult.NoIrHardware
        if (!manager.hasIrEmitter()) return IrTransmitResult.NoIrHardware

        val ranges = getSupportedFrequencyRanges()
        if (ranges.isNotEmpty() && ranges.none { signal.carrierFrequencyHz in it }) {
            return IrTransmitResult.UnsupportedFrequency(signal.carrierFrequencyHz)
        }

        return try {
            manager.transmit(signal.carrierFrequencyHz, signal.patternMicros)
            IrTransmitResult.Success
        } catch (e: SecurityException) {
            IrTransmitResult.Failure("Missing TRANSMIT_IR permission", e)
        } catch (e: Exception) {
            IrTransmitResult.Failure(e.message ?: "Unknown IR transmission error", e)
        }
    }
}
