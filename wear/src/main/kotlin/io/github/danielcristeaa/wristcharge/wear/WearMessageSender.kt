package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import com.google.android.gms.wearable.Wearable
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

object WearMessageSender {

    /**
     * Sends an alert payload to all currently connected nodes and returns how many succeeded.
     */
    suspend fun sendAlert(
        context: Context,
        path: String,
        currentPercent: Int,
        triggeredThreshold: Int,
    ): Int {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        if (nodes.isEmpty()) return 0

        val payload = AlertProtocol.encodePayload(
            currentPercent = currentPercent,
            triggeredThreshold = triggeredThreshold,
        )
        val messageClient = Wearable.getMessageClient(context)
        var sentCount = 0

        for (node in nodes) {
            try {
                messageClient.sendMessage(node.id, path, payload).await()
                sentCount++
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best-effort per node; caller checks sentCount.
            }
        }
        return sentCount
    }
}
