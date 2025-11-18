package com.multiagent.notification

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.plugins.contentnegotiation.*
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val logger = LoggerFactory.getLogger("NotificationAgent")

// Simple notification tracker (in production, this would send real notifications)
object NotificationService {
    data class Notification(
        val id: String,
        val type: String,
        val recipient: String,
        val subject: String,
        val message: String,
        val timestamp: String,
        val status: String
    )

    private val notifications = mutableListOf<Notification>()
    private var idCounter = 1

    fun sendEmail(to: String, subject: String, body: String): Notification {
        val notification = Notification(
            id = "email-${idCounter++}",
            type = "email",
            recipient = to,
            subject = subject,
            message = body,
            timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
            status = "sent"
        )

        notifications.add(notification)
        logger.info("Email sent to $to: $subject")

        return notification
    }

    fun sendSlack(channel: String, message: String): Notification {
        val notification = Notification(
            id = "slack-${idCounter++}",
            type = "slack",
            recipient = channel,
            subject = "",
            message = message,
            timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
            status = "sent"
        )

        notifications.add(notification)
        logger.info("Slack message sent to $channel")

        return notification
    }

    fun sendSMS(to: String, message: String): Notification {
        val notification = Notification(
            id = "sms-${idCounter++}",
            type = "sms",
            recipient = to,
            subject = "",
            message = message,
            timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
            status = "sent"
        )

        notifications.add(notification)
        logger.info("SMS sent to $to")

        return notification
    }

    fun getHistory(limit: Int = 10): List<Notification> {
        return notifications.takeLast(limit).reversed()
    }

    fun getByType(type: String): List<Notification> {
        return notifications.filter { it.type == type }
    }
}

fun main() {
    embeddedServer(Netty, port = 8003, host = "0.0.0.0") {
        configureRouting()
    }.start(wait = true)
}

fun Application.configureRouting() {
    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            isLenient = true
            ignoreUnknownKeys = true
        })
    }

    routing {
        get("/") {
            call.respond(mapOf(
                "service" to "notification-agent",
                "version" to "1.0.0",
                "status" to "running"
            ))
        }

        get("/health") {
            call.respond(mapOf("status" to "healthy"))
        }

        // MCP endpoints
        post("/mcp/tools/list") {
            val tools = MCPTools.list()
            call.respond(mapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "result" to mapOf("tools" to tools)
            ))
        }

        post("/mcp/tools/call") {
            try {
                val request = call.receive<MCPToolCallRequest>()
                logger.info("Tool call: ${request.params.name}")

                val result = MCPTools.call(request.params.name, request.params.arguments)

                call.respond(mapOf(
                    "jsonrpc" to "2.0",
                    "id" to request.id,
                    "result" to result
                ))
            } catch (e: Exception) {
                logger.error("Tool call failed", e)
                call.respond(
                    HttpStatusCode.InternalServerError,
                    mapOf(
                        "jsonrpc" to "2.0",
                        "id" to 1,
                        "error" to mapOf(
                            "code" to -32603,
                            "message" to e.message
                        )
                    )
                )
            }
        }
    }
}
