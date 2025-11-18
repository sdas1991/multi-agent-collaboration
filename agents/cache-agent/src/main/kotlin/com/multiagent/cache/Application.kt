package com.multiagent.cache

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
import java.util.concurrent.ConcurrentHashMap

private val logger = LoggerFactory.getLogger("CacheAgent")

// Simple in-memory cache with TTL support
object Cache {
    data class CacheEntry(val value: String, val expiresAt: Long?)

    private val store = ConcurrentHashMap<String, CacheEntry>()

    fun get(key: String): String? {
        val entry = store[key] ?: return null

        // Check if expired
        if (entry.expiresAt != null && entry.expiresAt < System.currentTimeMillis()) {
            store.remove(key)
            return null
        }

        return entry.value
    }

    fun set(key: String, value: String, ttl: Int? = null) {
        val expiresAt = ttl?.let { System.currentTimeMillis() + (it * 1000) }
        store[key] = CacheEntry(value, expiresAt)
    }

    fun delete(key: String): Boolean {
        return store.remove(key) != null
    }

    fun exists(key: String): Boolean {
        val entry = store[key] ?: return false

        // Check if expired
        if (entry.expiresAt != null && entry.expiresAt < System.currentTimeMillis()) {
            store.remove(key)
            return false
        }

        return true
    }

    fun clear() {
        store.clear()
    }

    fun keys(): List<String> {
        // Remove expired keys and return active ones
        val currentTime = System.currentTimeMillis()
        store.entries.removeIf { it.value.expiresAt != null && it.value.expiresAt < currentTime }
        return store.keys.toList()
    }

    fun size(): Int {
        val currentTime = System.currentTimeMillis()
        store.entries.removeIf { it.value.expiresAt != null && it.value.expiresAt < currentTime }
        return store.size
    }
}

fun main() {
    embeddedServer(Netty, port = 8002, host = "0.0.0.0") {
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
                "service" to "cache-agent",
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
