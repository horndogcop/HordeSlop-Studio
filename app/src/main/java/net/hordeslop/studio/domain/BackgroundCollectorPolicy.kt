package net.hordeslop.studio.domain

object BackgroundCollectorPolicy {
    const val POLL_INTERVAL_MS: Long = 30_000L

    fun resolveStartupEnabled(
        autoMode: BackgroundCollectorAutoMode,
        lastEnabled: Boolean,
    ): Boolean = autoMode.resolveInitialEnabled(lastEnabled)

    fun filterNewlyDiscoveredOutsideItems(
        fetchedItems: List<LiveRemoteGeneration>,
        existingJobIds: Set<String>,
    ): List<LiveRemoteGeneration> = fetchedItems.filter { item ->
        !item.isTrackedLocally &&
            item.requestId.isNotBlank() &&
            item.requestId !in existingJobIds
    }

    fun formatNotificationStatus(
        authMode: AuthMode,
        totalRemote: Int,
        adoptedCount: Int,
        errorMessage: String? = null,
    ): String = when {
        authMode != AuthMode.USER_KEY ->
            "Personal API key required for outside-client checks"
        !errorMessage.isNullOrBlank() ->
            "Polling error ($errorMessage) · retrying in 30s"
        adoptedCount > 0 ->
            "Collected $adoptedCount outside request(s) · polling every 30s"
        totalRemote > 0 ->
            "Tracking $totalRemote active outside request(s) · every 30s"
        else ->
            "Watching for outside-client requests every 30s"
    }
}
