package app.aloyplan.ui.session

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

/** One short buzz when the rest is over. Does nothing on a phone without a vibrator. */
fun vibrateOnce(context: Context) {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
}
