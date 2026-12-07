package com.example.derstakip

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper

object SoundEffects {
    private val handler = Handler(Looper.getMainLooper())

    fun play(context: Context, event: String) {
        val prefs = context.getSharedPreferences("study", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("sound_enabled", true)) return
        if (!prefs.getBoolean("sound_$event", true)) return
        playTone(
            prefs.getInt("sound_volume", 65),
            prefs.getInt("tone_$event", 0),
            event
        )
    }

    fun preview(context: Context, event: String) {
        val prefs = context.getSharedPreferences("study", Context.MODE_PRIVATE)
        playTone(
            prefs.getInt("sound_volume", 65),
            prefs.getInt("tone_$event", 0),
            event
        )
    }

    private fun playTone(volume: Int, style: Int, event: String) {
        if (volume <= 0) return
        val generator = try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, volume.coerceIn(0, 100))
        } catch (_: RuntimeException) {
            return
        }

        val baseTone = when (event) {
            "warning" -> ToneGenerator.TONE_PROP_NACK
            "work_start" -> ToneGenerator.TONE_PROP_PROMPT
            "break_start" -> ToneGenerator.TONE_PROP_ACK
            "break_end" -> ToneGenerator.TONE_PROP_BEEP
            "goal_done" -> ToneGenerator.TONE_PROP_ACK
            "tracking_stopped" -> ToneGenerator.TONE_PROP_NACK
            else -> ToneGenerator.TONE_PROP_BEEP
        }

        when (style.coerceIn(0, 2)) {
            0 -> {
                generator.startTone(baseTone, 130)
                handler.postDelayed({ generator.startTone(baseTone, 130) }, 210)
                handler.postDelayed({ generator.release() }, 500)
            }
            1 -> {
                generator.startTone(ToneGenerator.TONE_PROP_BEEP, 100)
                handler.postDelayed({ generator.startTone(ToneGenerator.TONE_PROP_ACK, 180) }, 140)
                handler.postDelayed({ generator.release() }, 430)
            }
            else -> {
                generator.startTone(baseTone, 240)
                handler.postDelayed({ generator.release() }, 360)
            }
        }
    }
}
