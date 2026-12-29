package com.lxzrvi.crescendo.core.cri.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import com.lxzrvi.crescendo.data.Options
import java.nio.ByteBuffer

/** Mono and left / right balance, applied to the samples themselves. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class CRIStereo : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) inputAudioFormat
        else AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val out = replaceOutputBuffer(inputBuffer.remaining())
        val mono = Options.flag("mono")
        val balance = Options.float("balance")
        val left = if (balance > 0f) 1f - balance else 1f
        val right = if (balance < 0f) 1f + balance else 1f
        while (inputBuffer.remaining() >= 4) {
            var l = inputBuffer.short.toFloat()
            var r = inputBuffer.short.toFloat()
            if (mono) { l = (l + r) / 2f; r = l }
            out.putShort((l * left).toInt().toShort())
            out.putShort((r * right).toInt().toShort())
        }
        out.flip()
    }
}
