package com.example.domain.model

enum class ConnectorStatus(val label: String) {
    NOT_CONFIGURED("Not Configured • Phase 2"),
}

data class IntegrationConnector(
    val id: String,
    val name: String,
    val capability: String,
    val status: ConnectorStatus = ConnectorStatus.NOT_CONFIGURED,
)
