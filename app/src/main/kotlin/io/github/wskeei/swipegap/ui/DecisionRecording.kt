package io.github.wskeei.swipegap.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.DecisionRecorder
import io.github.wskeei.swipegap.appScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun DecisionRecording() {
    val context = LocalContext.current.applicationContext
    val active by DecisionRecorder.active.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = DecisionRecorder.finish()
        appScope.launch(Dispatchers.IO) {
            val message = try {
                val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException()
                stream.bufferedWriter().use { it.write(text) }
                R.string.decision_saved
            } catch (_: IOException) {
                R.string.decision_failed
            } catch (_: SecurityException) {
                R.string.decision_failed
            }
            withContext(Dispatchers.Main) { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
        }
    }
    if (active) {
        Text(stringResource(R.string.decision_notice))
        TextButton(onClick = { picker.launch("swipegap-decisions.txt") }) {
            Text(stringResource(R.string.decision_export))
        }
        TextButton(onClick = { DecisionRecorder.finish() }) {
            Text(stringResource(R.string.decision_discard))
        }
    } else {
        TextButton(onClick = { DecisionRecorder.start() }) {
            Text(stringResource(R.string.decision_start))
        }
    }
}
