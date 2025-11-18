package com.multiagent.notification

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class MCPToolCallRequest(
    val jsonrpc: String = "2.0",
    val id: Int,
    val method: String,
    val params: MCPToolCallParams
)

@Serializable
data class MCPToolCallParams(
    val name: String,
    val arguments: Map<String, JsonElement>
)

@Serializable
data class MCPTool(
    val name: String,
    val description: String,
    val inputSchema: Map<String, JsonElement>
)

object MCPTools {
    fun list(): List<MCPTool> {
        return listOf(
            MCPTool(
                name = "send_email",
                description = "Send an email notification",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("to", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Recipient email address"))
                        })
                        put("subject", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Email subject"))
                        })
                        put("body", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Email body"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("to"))
                        add(JsonPrimitive("subject"))
                        add(JsonPrimitive("body"))
                    }
                )
            ),
            MCPTool(
                name = "send_slack",
                description = "Send a Slack message",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("channel", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Slack channel"))
                        })
                        put("message", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Message content"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("channel"))
                        add(JsonPrimitive("message"))
                    }
                )
            ),
            MCPTool(
                name = "send_sms",
                description = "Send an SMS notification",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("to", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("Phone number"))
                        })
                        put("message", buildJsonObject {
                            put("type", JsonPrimitive("string"))
                            put("description", JsonPrimitive("SMS message"))
                        })
                    },
                    "required" to buildJsonArray {
                        add(JsonPrimitive("to"))
                        add(JsonPrimitive("message"))
                    }
                )
            ),
            MCPTool(
                name = "get_history",
                description = "Get notification history",
                inputSchema = mapOf(
                    "type" to JsonPrimitive("object"),
                    "properties" to buildJsonObject {
                        put("limit", buildJsonObject {
                            put("type", JsonPrimitive("integer"))
                            put("description", JsonPrimitive("Number of notifications to retrieve"))
                        })
                    }
                )
            )
        )
    }

    fun call(toolName: String, arguments: Map<String, JsonElement>): Map<String, Any> {
        return when (toolName) {
            "send_email" -> handleSendEmail(arguments)
            "send_slack" -> handleSendSlack(arguments)
            "send_sms" -> handleSendSMS(arguments)
            "get_history" -> handleGetHistory(arguments)
            else -> throw IllegalArgumentException("Unknown tool: $toolName")
        }
    }

    private fun handleSendEmail(args: Map<String, JsonElement>): Map<String, Any> {
        val to = args["to"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing to")
        val subject = args["subject"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing subject")
        val body = args["body"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing body")

        val notification = NotificationService.sendEmail(to, subject, body)

        return mapOf(
            "success" to true,
            "notification" to mapOf(
                "id" to notification.id,
                "type" to notification.type,
                "recipient" to notification.recipient,
                "subject" to notification.subject,
                "timestamp" to notification.timestamp,
                "status" to notification.status
            )
        )
    }

    private fun handleSendSlack(args: Map<String, JsonElement>): Map<String, Any> {
        val channel = args["channel"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing channel")
        val message = args["message"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing message")

        val notification = NotificationService.sendSlack(channel, message)

        return mapOf(
            "success" to true,
            "notification" to mapOf(
                "id" to notification.id,
                "type" to notification.type,
                "recipient" to notification.recipient,
                "timestamp" to notification.timestamp,
                "status" to notification.status
            )
        )
    }

    private fun handleSendSMS(args: Map<String, JsonElement>): Map<String, Any> {
        val to = args["to"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing to")
        val message = args["message"]?.jsonPrimitive?.content ?: throw IllegalArgumentException("Missing message")

        val notification = NotificationService.sendSMS(to, message)

        return mapOf(
            "success" to true,
            "notification" to mapOf(
                "id" to notification.id,
                "type" to notification.type,
                "recipient" to notification.recipient,
                "timestamp" to notification.timestamp,
                "status" to notification.status
            )
        )
    }

    private fun handleGetHistory(args: Map<String, JsonElement>): Map<String, Any> {
        val limit = args["limit"]?.jsonPrimitive?.intOrNull ?: 10

        val history = NotificationService.getHistory(limit)

        return mapOf(
            "success" to true,
            "notifications" to history.map { n ->
                mapOf(
                    "id" to n.id,
                    "type" to n.type,
                    "recipient" to n.recipient,
                    "subject" to n.subject,
                    "message" to n.message,
                    "timestamp" to n.timestamp,
                    "status" to n.status
                )
            },
            "count" to history.size
        )
    }
}
