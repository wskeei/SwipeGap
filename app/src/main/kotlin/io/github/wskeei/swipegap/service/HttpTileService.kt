package io.github.wskeei.swipegap.service
import io.github.wskeei.swipegap.R

class HttpTileService : BaseTileService() {
    override val activeFlow = HttpService.isRunning

    init {
        onTileClicked {
            if (HttpService.isRunning.value) {
                HttpService.stop()
            } else {
                showDialog(
                    android.app.AlertDialog.Builder(this)
                        .setTitle(R.string.i18n_pages_http_service)
                        .setMessage(R.string.http_consent)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok) { _, _ -> HttpService.start() }
                        .create()
                )
            }
        }
    }
}